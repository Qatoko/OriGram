#!/usr/bin/env python3
"""Make a signed system-icon variant of an already-built OriGram APK.

Only the application icon/roundIcon references in compiled AndroidManifest.xml
change. All launcher aliases, resources, DEX and native libraries stay intact.
The local permanent signing key is never copied into the APK or uploaded.
"""
import argparse
import copy
import json
import os
import re
import shutil
import struct
import subprocess
import tempfile
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
BASE = Path.home() / ".origram"
SDK = Path(os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT") or Path.home() / "android-sdk")
TOOLS = SDK / "build-tools/36.0.0"
PACKAGE = "org.origram.messenger"
DEFAULT_APK = ROOT / "TMessagesProj_AppStandalone/build/intermediates/apk/afat/debug/app.apk"
ALIASES = {
    "sky": "DefaultIcon",
    "kraft": "AquaIcon",
    "paper": "VintageIcon",
    "shadow": "NoxIcon",
    "retro": "PremiumIcon",
    "vintage": "TurboIcon",
    "telegram-default": "TelegramDefaultIcon",
    "telegram-aqua": "TelegramAquaIcon",
    "telegram-premium": "TelegramPremiumIcon",
    "telegram-turbo": "TelegramTurboIcon",
    "telegram-nox": "TelegramNoxIcon",
}
ANDROID_NS = "http://schemas.android.com/apk/res/android"
NO_INDEX = 0xffffffff


def u16(data, offset):
    return struct.unpack_from("<H", data, offset)[0]


def u32(data, offset):
    return struct.unpack_from("<I", data, offset)[0]


def chunks(data, start, end):
    while start < end:
        if start + 8 > end:
            raise ValueError("Truncated AXML chunk")
        kind, header, size = struct.unpack_from("<HHI", data, start)
        if header < 8 or size < header or start + size > end:
            raise ValueError("Invalid AXML chunk size")
        yield kind, start, header, size
        start += size


def string_pool(data, start, header, size):
    if header < 28:
        raise ValueError("Invalid AXML string pool")
    count, _, flags, strings_start, _ = struct.unpack_from("<IIIII", data, start + 8)
    if header + count * 4 > size or strings_start > size:
        raise ValueError("Invalid AXML string offsets")
    end = start + size

    def length(pos, utf8):
        if utf8:
            value = data[pos]
            return (((value & 127) << 8) | data[pos + 1], pos + 2) if value & 128 else (value, pos + 1)
        value = u16(data, pos)
        return (((value & 32767) << 16) | u16(data, pos + 2), pos + 4) if value & 32768 else (value, pos + 2)

    strings = []
    for i in range(count):
        pos = start + strings_start + u32(data, start + header + 4 * i)
        if pos >= end:
            raise ValueError("Invalid AXML string offset")
        n, pos = length(pos, bool(flags & 0x100))
        if flags & 0x100:
            n, pos = length(pos, True)
            encoding = "utf-8"
        else:
            n *= 2
            encoding = "utf-16le"
        if pos + n > end:
            raise ValueError("Truncated AXML string")
        strings.append(data[pos:pos+n].decode(encoding))
    return strings


def manifest_icons(data):
    """Return offsets of application icon attributes and alias attributes."""
    if len(data) < 8 or u16(data, 0) != 3 or u32(data, 4) != len(data):
        raise ValueError("Not a complete binary Android manifest")
    strings = None
    depth = 0
    application_depth = None
    application = None
    aliases = {}

    def string(index):
        if index == NO_INDEX:
            return None
        if strings is None or index >= len(strings):
            raise ValueError("Invalid AXML string index")
        return strings[index]

    for kind, pos, header, size in chunks(data, u16(data, 2), len(data)):
        if kind == 1:
            strings = string_pool(data, pos, header, size)
        elif kind == 0x0102:
            ext = pos + header
            if ext + 20 > pos + size:
                raise ValueError("Truncated XML element")
            name = string(u32(data, ext + 4))
            attr_start, attr_size, count = struct.unpack_from("<HHH", data, ext + 8)
            first = ext + attr_start
            if attr_start < 20 or attr_size < 20 or first + count * attr_size > pos + size:
                raise ValueError("Invalid XML attributes")
            attrs = {}
            for i in range(count):
                off = first + i * attr_size
                if string(u32(data, off)) == ANDROID_NS:
                    attrs[string(u32(data, off + 4))] = off
            if name == "application" and depth == 1:
                if application is not None:
                    raise ValueError("Multiple application elements")
                application = attrs
                application_depth = depth
            elif name == "activity-alias" and application_depth is not None and depth == application_depth + 1:
                off = attrs.get("name")
                if off is not None:
                    if data[off + 15] != 3:
                        raise ValueError("Non-string alias name")
                    alias = string(u32(data, off + 16))
                    if alias in aliases:
                        raise ValueError("Duplicate launcher alias")
                    aliases[alias] = attrs
            depth += 1
        elif kind == 0x0103:
            depth -= 1
            if depth == application_depth:
                application_depth = None

    if depth or application is None:
        raise ValueError("Malformed Android manifest")
    return application, aliases


def patch_manifest(data, icon):
    application, aliases = manifest_icons(data)
    alias = aliases.get("org.telegram.messenger." + ALIASES[icon])
    if alias is None:
        raise ValueError("Selected launcher alias absent in compiled APK: " + icon)
    patched = bytearray(data)
    for attr in ("icon", "roundIcon"):
        dest, source = application.get(attr), alias.get(attr)
        if dest is None or source is None:
            raise ValueError("Missing compiled icon attribute: " + attr)
        if data[dest + 15] != 1 or data[source + 15] != 1:
            raise ValueError("Expected compiled resource references")
        # Copy the raw string index and Res_value, not the namespace/name.
        patched[dest + 8:dest + 20] = data[source + 8:source + 20]
    return bytes(patched)


def command(*args, env=None):
    try:
        return subprocess.check_output([str(x) for x in args], stderr=subprocess.STDOUT, text=True, env=env)
    except subprocess.CalledProcessError as error:
        detail = (error.output or "").strip()
        if env and env.get("ORIGRAM_APK_SIGN_PASSWORD"):
            detail = detail.replace(env["ORIGRAM_APK_SIGN_PASSWORD"], "[redacted]")
        raise RuntimeError(f"{Path(args[0]).name} {args[1]} exited {error.returncode}: {detail[:1800]}") from None


def certificate(apk):
    result = command(TOOLS / "apksigner", "verify", "--print-certs", "--min-sdk-version", "36", apk)
    digests = re.findall(r"certificate SHA-256 digest:\s*([0-9a-f]{64})\b", result, re.I)
    if len(digests) != 1:
        raise RuntimeError("Expected exactly one APK signer")
    return digests[0].lower()


def package_version(apk):
    result = command(TOOLS / "aapt", "dump", "badging", apk)
    match = re.search(r"^package: name='([^']+)' versionCode='([^']+)' versionName='([^']*)'", result, re.M)
    if not match or match[1] != PACKAGE:
        raise RuntimeError("Unexpected APK package")
    return match.groups()


def old_signature(name):
    upper = name.upper()
    if not upper.startswith("META-INF/"):
        return False
    leaf = upper[len("META-INF/"):]
    return "/" not in leaf and (leaf == "MANIFEST.MF" or leaf.startswith("SIG-")
                                or leaf.endswith((".SF", ".RSA", ".DSA", ".EC")))


def make_variant(base_apk, output, icon):
    base_apk, output = Path(base_apk).resolve(), Path(output).resolve()
    if icon not in ALIASES or base_apk == output:
        raise ValueError("Invalid variant or output path")
    signing = json.loads((BASE / "signing-origram.json").read_text())
    expected_cert = signing["certificate_sha256"].lower()
    if not re.fullmatch(r"[0-9a-f]{64}", expected_cert) or certificate(base_apk) != expected_cert:
        raise RuntimeError("Base APK is not signed with the permanent OriGram certificate")
    expected_package = package_version(base_apk)
    output.parent.mkdir(parents=True, exist_ok=True)
    env = dict(os.environ, ORIGRAM_APK_SIGN_PASSWORD=signing["password"])
    with tempfile.TemporaryDirectory(prefix=".origram-icon-", dir=output.parent) as tmp:
        tmp = Path(tmp)
        unsigned, aligned, signed = tmp / "unsigned.apk", tmp / "aligned.apk", tmp / "signed.apk"
        with zipfile.ZipFile(base_apk) as src, zipfile.ZipFile(unsigned, "w") as dst:
            if len(src.namelist()) != len(set(src.namelist())):
                raise RuntimeError("Duplicate APK entries")
            manifest = patch_manifest(src.read("AndroidManifest.xml"), icon)
            for info in src.infolist():
                if old_signature(info.filename):
                    continue
                new = copy.copy(info)
                if info.filename == "AndroidManifest.xml":
                    dst.writestr(new, manifest)
                else:
                    with src.open(info) as inp, dst.open(new, "w") as out:
                        shutil.copyfileobj(inp, out, length=1024 * 1024)
        command(TOOLS / "zipalign", "-P", "16", "-f", "4", unsigned, aligned)
        command(TOOLS / "apksigner", "sign", "--ks", BASE / "signing-origram.p12",
                "--ks-type", "PKCS12", "--ks-key-alias", "origram",
                "--ks-pass", "env:ORIGRAM_APK_SIGN_PASSWORD",
                "--key-pass", "env:ORIGRAM_APK_SIGN_PASSWORD",
                "--v4-signing-enabled", "false", "--out", signed, aligned, env=env)
        command(TOOLS / "zipalign", "-c", "-P", "16", "4", signed)
        if certificate(signed) != expected_cert or package_version(signed) != expected_package:
            raise RuntimeError("Variant signature, package or version differs from base APK")
        with zipfile.ZipFile(signed) as result:
            if result.read("AndroidManifest.xml") != manifest:
                raise RuntimeError("Final APK contains the wrong manifest")
        os.replace(signed, output)
    return output


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--icon", choices=ALIASES, required=True)
    parser.add_argument("--input", type=Path, default=DEFAULT_APK)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    print(make_variant(args.input, args.output, args.icon))


if __name__ == "__main__":
    main()
