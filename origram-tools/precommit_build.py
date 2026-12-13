#!/usr/bin/env python3
"""Build Git's proposed OriGram tree locally, without running the uploader."""

import argparse
import fcntl
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import time


ROOT = Path(__file__).resolve().parents[1]
LOCAL_FILES = (
    "local.properties",
    "TMessagesProj_AppStandalone/src/afat/google-services.json",
)
# These upstream JavaScript conformance suites are unused by the Android build
# and intentionally absent from the standard local submodule checkout.
OPTIONAL_SUBMODULES = {
    "TMessagesProj/jni/twidget/nova-safe/tests/test262",
    "TMessagesProj/jni/twidget/widget-sandbox/packages/ios/Sources/CQuickJS/quickjs/test262",
}


def git(*args, cwd=ROOT, env=None):
    return subprocess.check_output(["git", *args], cwd=cwd, env=env)


def submodules(entries):
    for entry in entries.split(b"\0"):
        if entry.startswith(b"160000 "):
            metadata, path = entry.split(b"\t", 1)
            _, kind_or_oid, oid_or_stage = metadata.split()
            oid = oid_or_stage if kind_or_oid == b"commit" else kind_or_oid
            yield Path(os.fsdecode(path)), oid.decode()


def materialize(tree, relative, git_dir, state, env):
    destination = state / "source" / relative
    destination.mkdir(parents=True, exist_ok=True)
    index_name = hashlib.sha256(os.fsencode(relative)).hexdigest()
    index = state / index_name
    checkout_env = dict(env, GIT_INDEX_FILE=str(index))

    def checkout_git(*args):
        return git(f"--git-dir={git_dir}", f"--work-tree={destination}", *args,
                   cwd=destination, env=checkout_env)

    modules = dict(submodules(checkout_git("ls-tree", "-rz", tree)))
    if index.exists():
        old_modules = dict(submodules(checkout_git("ls-files", "--stage", "-z")))
        for path in old_modules.keys() - modules.keys():
            obsolete = destination / path
            if obsolete.is_dir() and not obsolete.is_symlink():
                shutil.rmtree(obsolete)
    checkout_git("read-tree", "--reset", "-u", tree)

    for path, commit in modules.items():
        module = relative / path
        original = ROOT / module
        if not (original / ".git").exists():
            if module.as_posix() in OPTIONAL_SUBMODULES:
                continue
            raise RuntimeError(f"Инициализируйте подмодуль {module} для staged-коммита {commit[:12]}.")
        module_git_dir = Path(os.fsdecode(git("rev-parse", "--absolute-git-dir",
                                              cwd=original, env=env).strip()))
        materialize(commit, module, module_git_dir, state, env)


def documentation_only(tree):
    if subprocess.run(["git", "rev-parse", "--verify", "HEAD"], cwd=ROOT,
                      stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL).returncode:
        return False
    paths = git("diff-tree", "-r", "--no-commit-id", "--name-only", "--no-renames",
                "-z", "HEAD", tree).split(b"\0")[:-1]
    return all(
        path in {b"AGENTS.md", b"README.md", b"ROADMAP.md"}
        or (path.startswith(b"docs/") and path.endswith(b".md"))
        for path in paths
    )


def local_inputs():
    files = [ROOT / path for path in LOCAL_FILES]
    files.extend(Path.home() / ".origram" / name for name in
                 ("api.json", "signing-origram.json", "signing-origram.p12"))
    gradle_home = Path(os.environ.get("GRADLE_USER_HOME") or Path.home() / ".gradle")
    files.append(gradle_home / "gradle.properties")
    files.extend(gradle_home.glob("init.gradle*"))
    files.extend(sorted((gradle_home / "init.d").glob("*")))
    return {path: hashlib.sha256(path.read_bytes()).hexdigest() if path.is_file() else None
            for path in files}


def report_errors(log):
    pattern = re.compile(r"\berror:|^e: |^\* What went wrong:|^Execution failed for task|"
                         r"^Caused by:|^> ", re.IGNORECASE)
    secrets = []
    for name, key in (("api.json", "api_hash"), ("signing-origram.json", "password")):
        try:
            value = json.loads((Path.home() / ".origram" / name).read_text()).get(key)
            if value:
                secrets.append(str(value))
        except (OSError, ValueError):
            pass
    with log.open(errors="replace") as stream:
        shown = 0
        for line in stream:
            if pattern.search(line):
                for secret in secrets:
                    line = line.replace(secret, "[redacted]")
                print(line.rstrip(), file=sys.stderr)
                shown += 1
                if shown == 18:
                    break


def build(state, force):
    tree = git("write-tree").decode().strip()
    if not force and documentation_only(tree):
        print("OriGram: изменена только документация или индекс пуст относительно HEAD.")
        return 0

    # Git sets GIT_INDEX_FILE for partial/pathspec commits. Only the commands
    # reading the proposed tree above and below should inherit that index.
    git_vars = set(git("rev-parse", "--local-env-vars").decode().splitlines())
    env = {key: value for key, value in os.environ.items() if key not in git_vars}
    git_exec_path = os.fsdecode(git("--exec-path").strip())
    if "PATH" in env:
        # Git prepends its private executable directory when it invokes a hook.
        env["PATH"] = os.pathsep.join(path for path in env["PATH"].split(os.pathsep)
                                     if path != git_exec_path)
    env.setdefault("ANDROID_HOME", str(Path.home() / "android-sdk"))
    env.setdefault("ANDROID_SDK_ROOT", env["ANDROID_HOME"])
    inputs = local_inputs()
    signature = hashlib.sha256(repr((
        tree, Path(__file__).read_bytes(), inputs,
        sorted((key, value) for key, value in env.items()
               if key.startswith(("ANDROID_", "GRADLE_", "JAVA_", "JDK_", "ORG_GRADLE_PROJECT_",
                                  "CCACHE_", "CC", "CXX"))
               or key in {"PATH", "JAVA_HOME", "_JAVA_OPTIONS"}),
    )).encode()).hexdigest()
    receipt = state / "success"
    if not force and receipt.exists():
        previous_signature, duration = receipt.read_text().split()
        if previous_signature == signature:
            print(f"OriGram: staged-дерево {tree[:12]} уже собрано за {duration} с.")
            return 0
    receipt.unlink(missing_ok=True)

    git_dir = Path(os.fsdecode(git("rev-parse", "--absolute-git-dir").strip()))
    materialize(tree, Path("."), git_dir, state, env)
    source = state / "source"
    for relative in LOCAL_FILES:
        if git("ls-tree", tree, "--", relative):
            continue
        target = source / relative
        original = ROOT / relative
        if original.is_file():
            target.parent.mkdir(parents=True, exist_ok=True)
            if not target.is_file() or original.read_bytes() != target.read_bytes():
                target.unlink(missing_ok=True)
                shutil.copyfile(original, target)
        else:
            target.unlink(missing_ok=True)

    log = state / "gradle.log"
    print(f"OriGram: сборка ARM64 AfatDebug для {tree[:12]}. Лог {log}", flush=True)
    started = time.monotonic()
    # Keep these flags in sync with origram-tools/build_upload.py. The
    # preliminary APK uses stable metadata independent of HEAD and wall time.
    with log.open("w") as stream:
        completed = subprocess.run([
            "./gradlew", ":TMessagesProj_AppStandalone:assembleAfatDebug",
            "-PorigramArm64", "-PorigramBuildCommit=precommit", "-PorigramBuildTime=0",
            "-Pandroid.injected.build.api=36", "-Pandroid.injected.build.abi=arm64-v8a",
            "-Pandroid.injected.testOnly=false", "--daemon", "--build-cache", "--console=plain",
        ], cwd=source, env=env, stdout=stream, stderr=subprocess.STDOUT)
    duration = f"{time.monotonic() - started:.1f}"
    if completed.returncode:
        print(f"OriGram: Gradle завершился с кодом {completed.returncode} за {duration} с.",
              file=sys.stderr)
        report_errors(log)
        return 1
    if git("write-tree").decode().strip() != tree or local_inputs() != inputs:
        raise RuntimeError("Индекс или локальная конфигурация изменились во время сборки. Повторите проверку.")
    temporary_receipt = receipt.with_suffix(".tmp")
    temporary_receipt.write_text(f"{signature} {duration}\n")
    temporary_receipt.replace(receipt)
    print(f"OriGram: ARM64 AfatDebug собрана за {duration} с.")
    return 0


def install_hook():
    path = ROOT / Path(os.fsdecode(git("rev-parse", "--git-path", "hooks/pre-commit").strip()))
    common_dir = ROOT / Path(os.fsdecode(git("rev-parse", "--git-common-dir").strip()))
    if not any(path.parent.resolve().is_relative_to(parent.resolve()) for parent in (ROOT, common_dir)):
        raise RuntimeError(f"Каталог хуков вне репозитория сохранён. Подключите проверку локально через {path}.")
    hook = (
        '#!/bin/sh\n'
        'set -eu\n'
        'root=$(git rev-parse --show-toplevel)\n'
        'exec python3 "$root/origram-tools/precommit_build.py"\n'
    )
    path.parent.mkdir(parents=True, exist_ok=True)
    try:
        with path.open("x") as stream:
            stream.write(hook)
    except FileExistsError:
        if path.is_symlink() or not path.is_file() or path.read_text() != hook:
            raise RuntimeError(f"Существующий хук сохранён. Проверьте и подключите скрипт вручную через {path}.")
    path.chmod(path.stat().st_mode | 0o100)
    print(f"OriGram: pre-commit установлен в {path}.")
    return 0


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--install", action="store_true", help="install the local Git hook")
    mode.add_argument("--force", action="store_true", help="build even with no code changes or a cache hit")
    args = parser.parse_args()
    try:
        if args.install:
            return install_hook()
        os.umask(0o077)
        state = ROOT / "build" / "origram-precommit"
        state.mkdir(parents=True, exist_ok=True)
        with (state / "lock").open("a") as lock:
            fcntl.flock(lock, fcntl.LOCK_EX)
            return build(state, args.force)
    except (OSError, ValueError, RuntimeError, subprocess.CalledProcessError) as error:
        print(f"OriGram: {error}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
