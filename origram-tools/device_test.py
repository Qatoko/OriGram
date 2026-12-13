#!/usr/bin/env python3
"""Use the Windows ADB server from WSL to test OriGram on an Infinix X6873."""

import argparse
import ipaddress
import json
import os
from pathlib import Path
import re
import shlex
import shutil
import subprocess
import sys
import tempfile
import uuid
from xml.etree import ElementTree

from device_metrics import display_info, frame_stats, launch_summary, memory_stats, startup_times


ROOT = Path(__file__).resolve().parents[1]
STATE = Path.home() / ".local/state/origram-device"
PACKAGE = "org.origram.messenger"
MODEL = "Infinix X6873"
APP_SOURCES = (
    "ORIGRAM_VERSION", "build.gradle", "settings.gradle", "gradle.properties",
    "gradle", "gradlew", "buildSrc", "TMessagesProj", "TMessagesProj_AppStandalone",
    "TMessagesProj_Modules", ".gitmodules",
)
SCREEN_COMMANDS = {
    "install", "start", "stop", "restart", "startup", "screenshot", "record", "ui",
    "tap", "swipe", "long-press", "back", "back-key",
}


class Unavailable(RuntimeError):
    pass


def run(*arguments, timeout=15, binary=False):
    result = subprocess.run(arguments, stdout=subprocess.PIPE, stderr=subprocess.PIPE, timeout=timeout)
    if result.returncode:
        detail = (result.stderr or result.stdout).decode("utf-8", errors="replace").strip().splitlines()
        raise RuntimeError(detail[-1][:300] if detail else f"{Path(arguments[0]).name}: {result.returncode}")
    return result.stdout if binary else result.stdout.decode("utf-8", errors="replace").replace("\r\n", "\n")


def wsl_path(path, windows=False):
    return run("wslpath", "-a", "-w" if windows else "-u", str(path)).strip()


def input_path(value):
    return Path(wsl_path(value) if re.match(r"^(?:[A-Za-z]:|\\\\)", value) else value).resolve()


def windows_adb():
    override = os.environ.get("ORIGRAM_WINDOWS_ADB")
    if override:
        executable = input_path(override)
    elif found := shutil.which("adb.exe"):
        executable = Path(found)
    else:
        powershell = "/mnt/c/Windows/System32/WindowsPowerShell/v1.0/powershell.exe"
        script = """
            [Console]::OutputEncoding = [System.Text.Encoding]::UTF8
            $adb = Get-Command adb.exe -ErrorAction SilentlyContinue
            if ($adb) { $adb.Source; exit }
            $roots = @("$env:LOCALAPPDATA\\Android\\Sdk", $env:ANDROID_HOME, $env:ANDROID_SDK_ROOT)
            foreach ($root in $roots) {
                if ($root) {
                    $candidate = Join-Path $root 'platform-tools\\adb.exe'
                    if (Test-Path -LiteralPath $candidate) { $candidate; exit }
                }
            }
        """
        path = run(powershell, "-NoProfile", "-NonInteractive", "-Command", script).strip()
        if not path:
            raise RuntimeError("Укажи путь к Windows adb.exe в ORIGRAM_WINDOWS_ADB.")
        executable = input_path(path)
    if executable.name.lower() != "adb.exe" or not executable.is_file():
        raise RuntimeError("Требуется доступный из WSL Windows adb.exe.")
    return str(executable)


def adb_devices(output):
    devices = {}
    for line in output.splitlines()[1:]:
        fields = line.split()
        if len(fields) >= 2 and fields[1] == "device":
            model = next((field[6:].replace("_", " ") for field in fields[2:]
                          if field.startswith("model:")), None)
            devices[fields[0]] = model
    return devices


def endpoint(value):
    host, sep, port = value.rpartition(":")
    if not sep or not port.isdecimal() or not 1 <= int(port) <= 65535:
        raise ValueError("Укажи IP и порт для подключения в формате IP:порт.")
    address = ipaddress.ip_address(host.strip("[]"))
    return f"[{address}]:{port}" if address.version == 6 else f"{address}:{port}"


def mdns_endpoints(output, hardware):
    candidates = set()
    for line in output.splitlines():
        fields = line.split()
        if len(fields) != 3 or fields[1].rstrip(".") != "_adb-tls-connect._tcp":
            continue
        if hardware and not fields[0].lower().startswith(f"adb-{hardware.lower()}-"):
            continue
        try:
            candidates.add(endpoint(fields[2]))
        except ValueError:
            continue
    return sorted(candidates)


class Device:
    def __init__(self, adb, serial):
        self.adb = adb
        self.serial = serial

    def command(self, *args, **kwargs):
        return run(self.adb, "-s", self.serial, *args, **kwargs)

    def shell(self, *args, **kwargs):
        return self.command("shell", shlex.join(map(str, args)), **kwargs)

    def foreground(self):
        windows = self.shell("dumpsys", "window", "windows")
        focus = re.search(r"(?m)^\s*mCurrentFocus=([^\n]*)", windows)
        if not focus or not re.search(rf"(?<![\w.]){re.escape(PACKAGE)}/", focus[1]):
            raise RuntimeError("Активное окно OriGram не подтверждено. Действие остановлено.")

    def launch(self, component):
        return startup_times(self.shell("am", "start", "-W", "-n", component, timeout=45))


def find_device(adb, requested):
    identity = STATE / "device.json"
    hardware = json.loads(identity.read_text())["hardware"] if identity.is_file() else None
    devices = adb_devices(run(adb, "devices", "-l"))
    chosen = endpoint(requested) if requested else None
    active = [serial for serial, model in devices.items() if model == MODEL]
    if not chosen and not hardware and len(active) > 1:
        raise Unavailable("В Windows ADB видно несколько Infinix X6873. Укажи IP и порт нужного телефона.")
    matches = [chosen] if chosen in devices else active if not chosen else []
    for serial in matches:
        device = Device(adb, serial)
        if verify_device(device, hardware, identity):
            return device
    if not chosen:
        # Service records are already collected by the Windows server. Do not retry
        # or probe a list of unrelated wireless endpoints.
        candidates = mdns_endpoints(run(adb, "mdns", "services"), hardware)
        if len(candidates) != 1:
            raise Unavailable("Телефон недоступен. Если он в сети, нужен IP и порт подключения из беспроводной отладки.")
        chosen = candidates[0]
    if chosen not in devices:
        try:
            run(adb, "connect", chosen, timeout=8)
        except (RuntimeError, subprocess.TimeoutExpired) as error:
            raise Unavailable("Windows ADB не смог подключиться к телефону за одну попытку.") from error
    if chosen in adb_devices(run(adb, "devices", "-l")):
        device = Device(adb, chosen)
        if verify_device(device, hardware, identity):
            return device
    raise Unavailable("Телефон недоступен или Windows ADB не подтвердил его идентичность.")


def verify_device(device, hardware, identity):
    try:
        model = device.shell("getprop", "ro.product.model").strip()
        if model != MODEL:
            return False
        serial = device.shell("getprop", "ro.serialno").strip()
        if not serial:
            serial = device.shell("getprop", "ro.boot.serialno").strip()
    except (RuntimeError, subprocess.TimeoutExpired):
        return False
    if hardware and serial != hardware:
        return False
    if not hardware and re.fullmatch(r"[A-Za-z0-9._-]+", serial):
        identity.parent.mkdir(parents=True, exist_ok=True)
        with tempfile.NamedTemporaryFile(mode="w", dir=identity.parent, delete=False) as file:
            json.dump({"hardware": serial}, file)
        Path(file.name).replace(identity)
    return True


def ffmpeg():
    if executable := os.environ.get("ORIGRAM_FFMPEG") or shutil.which("ffmpeg"):
        return executable
    python = STATE / "tools/bin/python"
    if python.is_file():
        return run(str(python), "-c", "import imageio_ffmpeg; print(imageio_ffmpeg.get_ffmpeg_exe())").strip()
    raise RuntimeError("FFmpeg не найден. Установи его в WSL или используй локальное окружение из AGENTS.md.")


def artifact_dir():
    directory = STATE / "runs"
    directory.mkdir(parents=True, exist_ok=True)
    return Path(tempfile.mkdtemp(prefix="run-", dir=directory))


def artifact(directory, filename, data):
    path = directory / filename
    if isinstance(data, bytes):
        path.write_bytes(data)
    else:
        path.write_text(data, encoding="utf-8")
    return str(path)


def git(*args):
    return run("git", "-C", str(ROOT), *args)


def apk_info(value):
    chosen = input_path(value) if value else (
        ROOT / "TMessagesProj_AppStandalone/build/intermediates/apk/afat/debug/app.apk")
    if not chosen.is_file():
        raise RuntimeError(f"Готовый APK не найден: {chosen}")
    sdk = Path(os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
               or Path.home() / "android-sdk")
    candidates = sorted(sdk.glob("build-tools/*/aapt2"), key=lambda path: tuple(
        map(int, re.findall(r"\d+", path.parent.name))))
    if not candidates:
        raise RuntimeError("Не найден Android SDK aapt2 для проверки APK.")
    tool = str(candidates[-1])
    badging = run(tool, "dump", "badging", str(chosen), timeout=30)
    if not re.search(rf"(?m)^package: name='{re.escape(PACKAGE)}'", badging):
        raise RuntimeError("APK имеет другой идентификатор пакета.")
    manifest = run(tool, "dump", "xmltree", "--file", "AndroidManifest.xml", str(chosen), timeout=30)
    metadata = {}
    for field in ("COMMIT", "VERSION", "TIME"):
        match = re.search(rf'\bname\([^)\n]+\)="org\.origram\.BUILD_{field}"[^\n]*\n'
                          r'\s*A: [^\n]*\bvalue\([^)\n]+\)="([^"\n]+)"', manifest)
        if match:
            metadata[field] = match[1][1:]
    commit = metadata.get("COMMIT", "")
    if (not re.fullmatch(r"[0-9a-f]{7,40}", commit)
            or not re.fullmatch(r"[1-9]\d*", metadata.get("TIME", ""))
            or not re.fullmatch(r"\d+\.\d+\.\d+", metadata.get("VERSION", ""))):
        raise RuntimeError("Требуется финальный APK OriGram с метаданными реального коммита и времени.")
    if not value:
        if metadata.get("VERSION") != (ROOT / "ORIGRAM_VERSION").read_text().strip():
            raise RuntimeError("Штатный APK устарел относительно ORIGRAM_VERSION.")
        try:
            git("diff", "--quiet", commit, "--", *APP_SOURCES)
        except RuntimeError as error:
            raise RuntimeError("Штатный APK не соответствует текущим исходникам. Нужен свежий финальный APK.") from error
    return {"path": str(chosen), "commit": commit, "version": metadata.get("VERSION")}


def launcher(device):
    result = device.shell("cmd", "package", "resolve-activity", "--brief", "-a", "android.intent.action.MAIN",
                          "-c", "android.intent.category.LAUNCHER", "-p", PACKAGE)
    component = next((line.strip() for line in reversed(result.splitlines())
                      if re.fullmatch(re.escape(PACKAGE) + r"/[\w.$]+", line.strip())), None)
    if not component:
        raise RuntimeError("На телефоне не найдено запускаемое Activity OriGram.")
    return component


def screen_capture(device, args):
    device.foreground()
    directory = artifact_dir()
    if args.command == "screenshot":
        image = device.command("exec-out", "screencap", "-p", binary=True)
        device.foreground()
        if not image.startswith(b"\x89PNG\r\n\x1a\n"):
            raise RuntimeError("ADB не вернул PNG.")
        return {"image": artifact(directory, "screen.png", image)}
    if args.command == "ui":
        remote = f"/data/local/tmp/origram-test-{uuid.uuid4().hex}.xml"
        try:
            device.shell("uiautomator", "dump", "--compressed", remote, timeout=25)
            data = device.command("exec-out", "cat", remote, binary=True)
            device.foreground()
            packages = {node.get("package") for node in ElementTree.fromstring(data).iter("node")}
            if packages - {PACKAGE, "", None} or PACKAGE not in packages:
                raise RuntimeError("Дерево содержит окна за пределами OriGram.")
            return {"ui": artifact(directory, "ui.xml", data)}
        finally:
            remove_capture(device, remote)
    remote = f"/data/local/tmp/origram-test-{uuid.uuid4().hex}.mp4"
    try:
        device.shell("screenrecord", "--time-limit", args.seconds, remote, timeout=args.seconds + 20)
        device.foreground()
        output = directory / "screen.mp4"
        try:
            device.command("pull", remote, wsl_path(output, windows=True), timeout=60)
            if not output.is_file() or output.stat().st_size == 0:
                raise RuntimeError("ADB не вернул запись экрана.")
        except BaseException:
            output.unlink(missing_ok=True)
            raise
        return {"video": str(output), "seconds_requested": args.seconds}
    finally:
        remove_capture(device, remote)


def remove_capture(device, remote):
    try:
        device.shell("rm", "-f", remote)
    except (OSError, RuntimeError, subprocess.TimeoutExpired):
        print(f"Не удалось убрать временный файл проверки на телефоне: {remote}", file=sys.stderr)


def extract_frames(args):
    source = input_path(args.video)
    if not source.is_file():
        raise RuntimeError("Видеофайл не найден.")
    if len(args.at) > 12:
        raise ValueError("За один запуск укажи не более 12 нужных кадров.")
    executable = ffmpeg()
    directory = artifact_dir()
    frames = []
    for index, timestamp in enumerate(args.at, 1):
        output = directory / f"frame-{index:02}.png"
        run(executable, "-nostdin", "-hide_banner", "-loglevel", "error", "-ss", str(timestamp),
            "-i", str(source), "-frames:v", "1", "-threads", "1", str(output), timeout=45)
        if not output.is_file():
            raise RuntimeError(f"В записи нет кадра на {timestamp:g} с.")
        frames.append({"at_seconds": timestamp, "image": str(output)})
    return {"frames": frames}


def diagnostics(device, args):
    command = args.command
    if command == "frames-reset":
        device.shell("dumpsys", "gfxinfo", PACKAGE, "reset")
        return {"reset": PACKAGE}
    directory = artifact_dir()
    if command == "memory":
        raw = device.shell("dumpsys", "meminfo", "-s", PACKAGE, timeout=25)
        return {"artifact": artifact(directory, "meminfo.txt", raw), **memory_stats(raw)}
    if command == "frame-stats":
        raw = device.shell("dumpsys", "gfxinfo", PACKAGE, "framestats", timeout=25)
        return {"artifact": artifact(directory, "gfxinfo.txt", raw),
                "display": display_info(device.shell("dumpsys", "display")), **frame_stats(raw)}
    packages = device.shell("cmd", "package", "list", "packages", "-U", PACKAGE)
    uid = re.search(rf"(?m)^package:{re.escape(PACKAGE)}\s+uid:(\d+)$", packages)
    if not uid:
        raise RuntimeError("UID OriGram не найден. Общий logcat не запрашивался.")
    logs = device.shell("logcat", "-d", "-b", "main", "-b", "crash", f"--uid={uid[1]}",
                        "-t", args.lines, "-v", "threadtime", "*:W", timeout=25)
    exits = device.shell("dumpsys", "activity", "exit-info", PACKAGE)
    highlights = [line[:240] for line in logs.splitlines()
                  if re.search(r"FATAL EXCEPTION|Fatal signal|ANR in|Caused by:|AndroidRuntime", line, re.I)]
    reasons = re.findall(r"\breason=\d+\s*\(([^)\n]+)\)", exits)
    return {"log": artifact(directory, "logcat.txt", logs),
            "exit_info": artifact(directory, "exit-info.txt", exits),
            "crash_lines": highlights[:8], "recent_exit_reasons": reasons[:8]}


def gesture(device, args):
    device.foreground()
    command = args.command
    if command == "tap":
        device.shell("input", "touchscreen", "tap", args.x, args.y)
    elif command == "back-key":
        device.shell("input", "keyevent", "KEYCODE_BACK")
    else:
        if command == "long-press":
            points = (args.x, args.y, args.x, args.y)
        elif command == "back":
            points = (args.x, args.y, args.end_x, args.y)
        else:
            points = (args.x, args.y, args.end_x, args.end_y)
        device.shell("input", "touchscreen", "swipe", *points, args.ms)
    return {"sent": command}


def use_device(device, args, apk):
    command = args.command
    if command == "probe":
        return {"device": MODEL, "endpoint": device.serial}
    if command == "info":
        return {"device": MODEL, "endpoint": device.serial,
                "android": device.shell("getprop", "ro.build.version.release").strip(),
                "wm_size": device.shell("wm", "size").strip(),
                **display_info(device.shell("dumpsys", "display"))}
    if command == "install":
        result = device.command("install", "-r", wsl_path(apk["path"], windows=True), timeout=180)
        if not re.search(r"(?m)^Success\s*$", result):
            raise RuntimeError("ADB не подтвердил установку.")
        return {"installed": apk}
    if command == "stop":
        device.shell("am", "force-stop", PACKAGE)
        return {"stopped": PACKAGE}
    if command in {"start", "restart", "startup"}:
        component = launcher(device)
        samples = []
        for _ in range(getattr(args, "iterations", 1)):
            if command != "start":
                device.shell("am", "force-stop", PACKAGE)
            samples.append(device.launch(component))
        return launch_summary(samples)
    if command in {"screenshot", "record", "ui"}:
        return screen_capture(device, args)
    if command in {"tap", "swipe", "long-press", "back", "back-key"}:
        return gesture(device, args)
    return diagnostics(device, args)


def bounded(low, high, value_type=int):
    def parse(value):
        number = value_type(value)
        if not low <= number <= high:
            raise argparse.ArgumentTypeError(f"Допустимый диапазон {low}–{high}.")
        return number
    return parse


def arguments():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--endpoint", help="явный адрес IP:порт для Windows ADB")
    parser.add_argument("--allow-screen", action="store_true", help="экран и действия согласованы на этот тест")
    commands = parser.add_subparsers(dest="command", required=True)
    for name in ("host", "probe", "info", "start", "stop", "restart", "screenshot", "ui",
                 "memory", "frame-stats", "frames-reset", "back-key"):
        commands.add_parser(name)
    for name in ("apk-info", "install"):
        commands.add_parser(name).add_argument("apk", nargs="?")
    commands.add_parser("startup").add_argument("--iterations", type=bounded(1, 10), default=3)
    commands.add_parser("record").add_argument("--seconds", type=bounded(1, 120), default=8)
    commands.add_parser("logs").add_argument("--lines", type=bounded(20, 2000), default=300)
    frames = commands.add_parser("frames")
    frames.add_argument("video")
    frames.add_argument("--at", type=bounded(0, 3600, float), nargs="+", required=True)
    for name in ("tap", "swipe", "long-press", "back"):
        touch = commands.add_parser(name)
        touch.add_argument("x", type=bounded(0, 10000))
        touch.add_argument("y", type=bounded(0, 10000))
        if name in {"swipe", "back"}:
            touch.add_argument("end_x", type=bounded(0, 10000))
        if name == "swipe":
            touch.add_argument("end_y", type=bounded(0, 10000))
        if name != "tap":
            touch.add_argument("--ms", type=bounded(50, 5000), default=650 if name == "long-press" else 350)
    return parser.parse_args()


def main():
    os.umask(0o077)
    try:
        args = arguments()
        if args.command in SCREEN_COMMANDS and not args.allow_screen:
            raise RuntimeError("Сначала согласуй использование экрана для теста, затем укажи --allow-screen.")
        if args.command == "frames":
            result = extract_frames(args)
        elif args.command == "apk-info":
            result = apk_info(args.apk)
        else:
            adb = windows_adb()
            if args.command == "host":
                result = {"adb": adb, "version": run(adb, "version").splitlines()[0],
                          "windows_state_path": wsl_path(STATE, windows=True)}
                try:
                    result["ffmpeg"] = ffmpeg()
                except RuntimeError:
                    result["ffmpeg"] = None
            else:
                apk = apk_info(args.apk) if args.command == "install" else None
                result = use_device(find_device(adb, args.endpoint), args, apk)
        print(json.dumps(result, indent=2, ensure_ascii=False))
    except Unavailable as error:
        print(str(error), file=sys.stderr)
        return 3
    except (OSError, RuntimeError, ValueError, ElementTree.ParseError, subprocess.TimeoutExpired) as error:
        print(str(error), file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
