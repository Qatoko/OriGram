#!/usr/bin/env python3
"""Compare APK download sizes; optionally build both OriGram variants locally.

No upload, installation, or modification of build configuration.
"""
import argparse
from collections import defaultdict
import fcntl
import os
from pathlib import Path
import re
import subprocess
import zipfile

ROOT = Path(__file__).resolve().parents[1]
BASE = Path.home() / ".origram"
APK_ROOT = ROOT / "TMessagesProj_AppStandalone/build/intermediates/apk/afat"
MIB = 1024 ** 2
GROUPS = ("DEX", "Native libraries", "Resources", "Assets", "Resource table",
          "Manifest", "META-INF", "Other", "ZIP/signing overhead")


def group(name):
    if re.fullmatch(r"classes\d*\.dex", name):
        return "DEX"
    if name.startswith("lib/"):
        return "Native libraries"
    if name.startswith("res/"):
        return "Resources"
    if name.startswith("assets/"):
        return "Assets"
    if name == "resources.arsc":
        return "Resource table"
    if name == "AndroidManifest.xml":
        return "Manifest"
    if name.startswith("META-INF/"):
        return "META-INF"
    return "Other"


def inspect(path):
    sizes = defaultdict(int)
    raw = defaultdict(int)
    entries = defaultdict(int)
    abis = set()
    with zipfile.ZipFile(path) as apk:
        for info in apk.infolist():
            if info.is_dir():
                continue
            category = group(info.filename)
            sizes[category] += info.compress_size
            raw[category] += info.file_size
            entries[info.filename] += info.compress_size
            if category == "Native libraries" and info.filename.count("/") >= 2:
                abis.add(info.filename.split("/")[1])
    total = path.stat().st_size
    sizes["ZIP/signing overhead"] = total - sum(sizes.values())
    if not abis:
        raise ValueError(f"{path}: no native ABI found; expected a complete APK")
    return total, sizes, raw, entries, abis


def git(*args):
    return subprocess.check_output(["git", *args], cwd=ROOT, text=True).strip()


def build():
    BASE.mkdir(parents=True, exist_ok=True)
    env = os.environ.copy()
    env.setdefault("ANDROID_HOME", str(Path.home() / "android-sdk"))
    env.setdefault("ANDROID_SDK_ROOT", env["ANDROID_HOME"])
    with (BASE / "build-upload.lock").open("a") as lock:
        fcntl.flock(lock, fcntl.LOCK_EX)
        commit = git("rev-parse", "HEAD")
        build_time = git("show", "-s", "--format=%ct", "HEAD")
        if git("status", "--porcelain", "--untracked-files=no"):
            raise RuntimeError("Tracked working tree changes: commit or stash before comparing")
        args = [
            "./gradlew",
            ":TMessagesProj_AppStandalone:assembleAfatDebug",
            ":TMessagesProj_AppStandalone:assembleAfatStandalone",
            "-PorigramArm64",
            "-PorigramBuildCommit=" + commit[:12],
            "-PorigramBuildTime=" + build_time,
            "-PorigramBuildChanges=" + git("log", "-1", "--format=%s")[:240],
            "-Pandroid.injected.build.api=36",
            "-Pandroid.injected.build.abi=arm64-v8a",
            "-Pandroid.injected.testOnly=false",
            "--build-cache", "--console=plain",
        ]
        print("Building both variants from " + commit[:12], flush=True)
        subprocess.run(args, cwd=ROOT, env=env, check=True)
        if git("rev-parse", "HEAD") != commit or git("status", "--porcelain", "--untracked-files=no"):
            raise RuntimeError("Source changed during comparison; rerun")
        paths = [APK_ROOT / variant / "app.apk" for variant in ("debug", "standalone")]
        for path in paths:
            if inspect(path)[4] != {"arm64-v8a"}:
                raise RuntimeError(f"Unexpected ABI in {path}")
        # Analyze while holding the same lock as the publisher.
        return [(p, inspect(p)) for p in paths]


def report(records, top):
    labels = [str(i + 1) for i in range(len(records))]
    for label, (path, data) in zip(labels, records):
        print(f"{label}: {path} | {data[0] / MIB:.2f} MiB ({data[0]} bytes) | ABI: {', '.join(sorted(data[4]))}")
    if len({tuple(sorted(data[4])) for _, data in records}) > 1:
        print("WARNING: ABI sets differ; total sizes are not directly comparable.")
    print("\nCompressed download size (MiB):")
    print(f"{'Category':24}" + "".join(f"{label:>12}" for label in labels))
    for category in GROUPS:
        print(f"{category:24}" + "".join(f"{data[1][category] / MIB:12.2f}" for _, data in records))
    print(f"{'TOTAL':24}" + "".join(f"{data[0] / MIB:12.2f}" for _, data in records))
    print("\nUncompressed payload (MiB; not installed size):")
    for category in GROUPS[:-1]:
        print(f"{category:24}" + "".join(f"{data[2][category] / MIB:12.2f}" for _, data in records))
    if len(records) > 1:
        baseline = records[0][1]
        for label, (_, data) in zip(labels[1:], records[1:]):
            delta = baseline[0] - data[0]
            print(f"\nAPK 1 minus APK {label}: {delta / MIB:+.2f} MiB ({delta / baseline[0]:+.1%})")
            names = baseline[3].keys() | data[3].keys()
            diffs = [(name, baseline[3][name] - data[3][name]) for name in names]
            print("Largest entry differences (positive = APK 1 larger; renamed resources may appear twice):")
            for name, difference in sorted(diffs, key=lambda item: (-abs(item[1]), item[0]))[:top]:
                if difference:
                    print(f"{difference / MIB:+9.2f} MiB  {name}")
    for label, (_, data) in zip(labels, records):
        print(f"\nLargest entries in APK {label} (compressed):")
        for name, size in sorted(data[3].items(), key=lambda item: (-item[1], item[0]))[:top]:
            print(f"{size / MIB:9.2f} MiB  {name}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--build", action="store_true", help="Build arm64 Debug and Standalone locally")
    parser.add_argument("--top", type=int, default=20)
    parser.add_argument("apks", nargs="*", type=Path, help="Existing APKs; with --build, optional comparison APKs")
    args = parser.parse_args()
    if not args.build and not args.apks:
        parser.error("Provide APK paths or --build")
    if args.top < 0:
        parser.error("--top must be nonnegative")
    extra = [(p, inspect(p)) for p in args.apks]
    records = (build() if args.build else []) + extra
    report(records, args.top)


if __name__ == "__main__":
    main()
