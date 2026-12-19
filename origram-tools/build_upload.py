#!/usr/bin/env python3
"""Build and publish a private Android 16 development build; keep credentials local."""
import argparse
import asyncio
import fcntl
import json
import os
import re
import subprocess
import sys
import tempfile
import time
import zipfile
from pathlib import Path

# The legacy watcher executes this file with runpy.run_path, which does not
# put the script's parent directory on sys.path.
sys.path.insert(0, str(Path(__file__).resolve().parent))
from system_icon_apk import ALIASES, make_variant

os.umask(0o077)
ROOT = Path(__file__).resolve().parents[1]
HOME = Path.home()
BASE = HOME / '.origram'
LOG = HOME / 'origram-build.log'
APK = ROOT / 'TMessagesProj_AppStandalone/build/intermediates/apk/afat/debug/app.apk'
SDK = Path(os.environ.get('ANDROID_HOME') or HOME / 'android-sdk')
TOOLS = SDK / 'build-tools/36.0.0'
CHAT = -1004324232598
PACKAGE = 'org.origram.messenger'
SIGNING = BASE / 'signing-origram.json'
FIREBASE = ROOT / 'TMessagesProj_AppStandalone/src/afat/google-services.json'


def command(*args):
    return subprocess.check_output(args, cwd=ROOT, stderr=subprocess.STDOUT, text=True).strip()


def redact(text):
    for path, key in [(BASE / 'api.json', 'api_hash'), (SIGNING, 'password'), (BASE / 'signing.json', 'password')]:
        try:
            value = str(json.loads(path.read_text())[key])
            if value:
                text = text.replace(value, '[redacted]')
        except (OSError, ValueError, KeyError, TypeError):
            pass
    try:
        token = (BASE / 'bot_token').read_text().strip()
        if token:
            text = text.replace(token, '[redacted]')
    except OSError:
        pass
    text = re.sub(r'\b\d{5,}:[A-Za-z0-9_-]{20,}\b', '[redacted]', text)
    text = re.sub(r'(?i)\b(api[_ -]?hash|password|token|private[_ -]?key)(\s*[:=]\s*)\S+', r'\1\2[redacted]', text)
    text = re.sub(r'(?i)AIza[0-9A-Za-z_-]{30,}', '[redacted]', text)
    return text.replace(str(ROOT) + '/', '').replace(str(HOME), '~')


def diagnostics():
    try:
        lines = LOG.read_text(errors='replace').splitlines()
    except OSError:
        return ''
    # Keep Gradle's explanation, not just the task name. AAR metadata and
    # dependency errors often appear as indented paragraphs without "error:".
    blocks = []
    for i, line in enumerate(lines):
        if line.strip() == '* What went wrong:':
            block = []
            for item in lines[i + 1:]:
                if item.strip().startswith(('* Try:', '* Exception is:', '* Get more help')):
                    break
                if item.startswith('BUILD FAILED'):
                    break
                block.append(item)
            blocks.append('\n'.join(block).strip())
    pattern = re.compile(r'(?i)(\berror:|^e: |^FAILURE:|^> Task .* FAILED$|^Execution failed for task|^Could not |^Caused by:|^BUILD FAILED|^APK CHECK:|^> Compilation failed)')
    selected = list(dict.fromkeys(redact(line.strip())[:400] for line in lines if pattern.search(line)))
    details = '\n\n'.join(redact(block) for block in blocks if block)
    summary = '\n'.join(selected[:15])
    if details:
        return (details[:2800] + '\n\n' + summary[:450])[:3250]
    return summary[:3250]


async def upload_apk(client, file, filename, progress):
    """Pipeline acknowledged MTProto parts; never publish an incomplete file."""
    from telethon import errors, functions, helpers, types

    size = file.stat().st_size
    part_size = 512 * 1024
    if size <= 10 * 1024 * 1024 or os.environ.get('ORIGRAM_PARALLEL_UPLOAD') == '0':
        return await client.upload_file(str(file), file_name=filename, progress_callback=progress)
    count = (size + part_size - 1) // part_size
    file_id = helpers.generate_random_long()
    done = 0
    workers = 2
    previous_rate = None
    tuning = True

    async def send_part(index, data):
        for attempt in range(3):
            try:
                accepted = await client(functions.upload.SaveBigFilePartRequest(
                    file_id, index, count, data))
                if accepted:
                    return
            except (OSError, asyncio.TimeoutError, errors.ServerError):
                if attempt == 2:
                    raise
            if attempt < 2:
                await asyncio.sleep(0.25 * (2 ** attempt))
        raise RuntimeError('Telegram did not acknowledge APK part ' + str(index))

    try:
        with file.open('rb') as stream:
            for start in range(0, count, 24):
                end = min(start + 24, count)
                indices = iter(range(start, end))
                before = done
                started = time.monotonic()

                async def worker():
                    nonlocal done
                    # All workers share one event loop: taking an index and
                    # reading its bytes are synchronous, before the first await.
                    for index in indices:
                        data = stream.read(part_size)
                        if len(data) != min(part_size, size - index * part_size):
                            raise RuntimeError('APK changed during upload')
                        await send_part(index, data)
                        done += len(data)
                        progress(done, size)

                print(f'Upload concurrency: {workers}', flush=True)
                results = await asyncio.gather(
                    *(worker() for _ in range(min(workers, end - start))),
                    return_exceptions=True)
                # Wait for every worker before falling back to a fresh file ID.
                for result in results:
                    if isinstance(result, BaseException):
                        raise result
                rate = (done - before) / max(time.monotonic() - started, 0.001)
                if tuning and end - start == 24:
                    if previous_rate is not None and rate < previous_rate * 1.10:
                        workers = max(2, workers - 2)
                        tuning = False
                    elif workers < 8:
                        previous_rate = rate
                        workers += 2
                    else:
                        tuning = False
        if done != size or file.stat().st_size != size:
            raise RuntimeError('APK size changed during upload')
        return types.InputFileBig(file_id, count, filename)
    except errors.FloodWaitError:
        # Do not bypass Telegram's rate limit by trying a different upload.
        raise
    except Exception as error:
        print(f'Parallel upload failed ({type(error).__name__}); restarting with standard upload', flush=True)
        progress(0, size)
        return await client.upload_file(str(file), file_name=filename, progress_callback=progress)


async def publish(filename, message, file=None, edit_id=None):
    from telethon import TelegramClient
    api = json.loads((BASE / 'api.json').read_text())
    token = (BASE / 'bot_token').read_text().strip()
    client = TelegramClient(str(BASE / 'upload_bot'), api['api_id'], api['api_hash'])
    try:
        await client.start(bot_token=token)
        me = await client.get_me()
        if not me.bot or me.id != int(token.split(':')[0]):
            raise RuntimeError('Unexpected bot account')
        chat = await client.get_input_entity(CHAT)
        if edit_id is not None:
            sent = await client.edit_message(chat, edit_id, message[:1000], parse_mode=None)
        elif file is None:
            sent = await client.send_message(chat, message[:3900], parse_mode=None)
        else:
            from importlib.util import find_spec
            if find_spec('cryptg') is None:
                print('Optional upload acceleration: install cryptg in the uploader Python environment', flush=True)
            last = -10
            started = time.monotonic()
            def progress(done, total):
                nonlocal last, started
                if done == 0:
                    last = -10
                    started = time.monotonic()
                percent = int(done * 100 / total) if total else 100
                if percent >= last + 10 or percent == 100:
                    elapsed = max(time.monotonic() - started, 0.001)
                    speed = done / elapsed / 1048576
                    print(f'Uploading: {percent}% | {speed:.2f} MiB/s | {elapsed:.1f}s', flush=True)
                    last = percent
            document = await upload_apk(client, Path(file), filename, progress)
            sent = await client.send_file(chat, document, force_document=True, caption=message[:1000], parse_mode=None)
        print(f'Telegram message: {sent.id}', flush=True)
        return sent.id
    finally:
        await client.disconnect()


def signing_fingerprint():
    if not SIGNING.is_file() or not (BASE / 'signing-origram.p12').is_file():
        raise RuntimeError('Run origram-tools/create_signing_key.py first')
    digest = str(json.loads(SIGNING.read_text())['certificate_sha256']).lower()
    if not re.fullmatch(r'[0-9a-f]{64}', digest):
        raise RuntimeError('Invalid local signing certificate fingerprint')
    return digest


def verify_pvs_music(archive):
    """Fail publication if the signed APK lost or changed the local music bank."""
    for track in ('menu', 'battle', 'finale'):
        entry = 'res/raw/pvs_music_' + track + '.ogg'
        source = ROOT / 'TMessagesProj' / 'src' / 'main' / entry
        if not source.is_file():
            raise RuntimeError('PvS music source missing: ' + entry)
        expected = source.read_bytes()
        if not expected.startswith(b'OggS') or len(expected) < 10000:
            raise RuntimeError('Invalid PvS music source: ' + entry)
        try:
            actual = archive.read(entry)
        except KeyError:
            raise RuntimeError('PvS music missing in APK: ' + entry) from None
        if actual != expected:
            raise RuntimeError('PvS music differs in APK: ' + entry)
    print('PvS music: all three raw recordings verified in signed APK', flush=True)


def verify(expected_cert):
    if not APK.is_file():
        raise RuntimeError('APK not found')
    cert = command(str(TOOLS / 'apksigner'), 'verify', '--print-certs', '--min-sdk-version', '36', str(APK))
    if not re.search(r'certificate SHA-256 digest:\s*' + re.escape(expected_cert) + r'\b', cert, re.I):
        raise RuntimeError('Unexpected APK signing certificate')
    badging = command(str(TOOLS / 'aapt'), 'dump', 'badging', str(APK))
    if not re.search(r"^package: name='" + re.escape(PACKAGE) + r"'", badging, re.M):
        raise RuntimeError('Incorrect APK package')
    manifest = command(str(TOOLS / 'aapt'), 'dump', 'xmltree', str(APK), 'AndroidManifest.xml')
    if re.search(r'(?im)^.*android:testOnly.*(?:0xffffffff|=true)\s*$', manifest):
        raise RuntimeError('APK is testOnly')
    with zipfile.ZipFile(APK) as archive:
        abis = {name.split('/')[1] for name in archive.namelist() if name.startswith('lib/') and name.endswith('.so')}
        verify_pvs_music(archive)
    if abis != {'arm64-v8a'}:
        raise RuntimeError('Unexpected APK architectures: ' + ', '.join(sorted(abis)))


def save_receipt(path, receipt):
    temporary = path.with_suffix('.tmp')
    temporary.write_text(json.dumps(receipt))
    temporary.replace(path)


def main():
    BASE.mkdir(parents=True, exist_ok=True)
    with (BASE / 'build-upload.lock').open('a') as lock:
        fcntl.flock(lock, fcntl.LOCK_EX)
        return run_build()


def run_build():
    parser = argparse.ArgumentParser(description=__doc__)
    modes = parser.add_mutually_exclusive_group()
    origram_icons = [icon for icon in ALIASES if not icon.startswith('telegram-')]
    modes.add_argument('--system-icon', choices=origram_icons, action='append', help='Publish selected signed system-icon variants after the normal build')
    modes.add_argument('--all-system-icons', action='store_true', help='Publish every signed system-icon variant (large uploads)')
    modes.add_argument('--test-system-icons', action='store_true', help='Publish only Kraft and edit the existing base APK catalog')
    args = parser.parse_args()
    # Development builds publish only Sky automatically. Kraft is an
    # explicit test build; all palettes are reserved for an explicit release run.
    publish_all = args.all_system_icons
    icons = origram_icons if publish_all else (
        ['kraft'] if args.test_system_icons else list(dict.fromkeys(args.system_icon or []))
    )
    os.environ.setdefault('ANDROID_HOME', str(SDK))
    os.environ.setdefault('ANDROID_SDK_ROOT', str(SDK))
    version, commit, subject = '?', '?', ''
    stage = 'configuration'
    try:
        version = (ROOT / 'ORIGRAM_VERSION').read_text().strip()
        if not re.fullmatch(r'\d+\.\d+\.\d+', version):
            raise RuntimeError('Invalid ORIGRAM_VERSION')
        commit = command('git', 'rev-parse', '--short=12', 'HEAD')
        build_time = command('git', 'show', '-s', '--format=%ct', 'HEAD')
        receipt_dir = BASE / 'build-receipts'
        receipt_dir.mkdir(exist_ok=True)
        receipt_path = receipt_dir / (commit + '.json')
        receipt = json.loads(receipt_path.read_text()) if receipt_path.is_file() else None
        if args.test_system_icons and receipt is None:
            raise RuntimeError('Wait for the automatic base APK publication for this commit (no local publication receipt yet)')
        if receipt is not None and receipt.get('version') != version:
            raise RuntimeError('Build receipt version mismatch')
        if receipt is not None and all(icon in receipt['icons'] for icon in icons):
            if receipt['icons'] != receipt['advertised_icons']:
                catalog = 'OriGramUpdateV1 ' + build_time + ' ' + ','.join(receipt['icons'])
                asyncio.run(publish(None, receipt['caption'] + '\n' + catalog, edit_id=receipt['message_id']))
                receipt['advertised_icons'] = list(receipt['icons'])
                save_receipt(receipt_path, receipt)
            print('All requested APKs already published', flush=True)
            return 0
        subject = redact(command('git', 'log', '-1', '--format=%s'))[:240]
        expected_cert = signing_fingerprint()
        if not FIREBASE.is_file():
            raise RuntimeError('Missing local Firebase google-services.json for ' + PACKAGE)
        clients = json.loads(FIREBASE.read_text()).get('client', [])
        if not any(c.get('client_info', {}).get('android_client_info', {}).get('package_name') == PACKAGE for c in clients):
            raise RuntimeError('Register ' + PACKAGE + ' in the existing Firebase project and replace the local google-services.json')
        stage = 'compilation'
        start = time.monotonic()
        print(f'Building OriGram {version} ({commit})', flush=True)
        with LOG.open('w') as log:
            result = subprocess.run([
                './gradlew', ':TMessagesProj_AppStandalone:assembleAfatDebug',
                '-PorigramArm64', '-PorigramBuildCommit=' + commit, '-PorigramBuildTime=' + build_time, '-Pandroid.injected.build.api=36',
                '-Pandroid.injected.build.abi=arm64-v8a', '-Pandroid.injected.testOnly=false',
                '--build-cache', '--console=plain'
            ], cwd=ROOT, stdout=log, stderr=subprocess.STDOUT)
        if result.returncode:
            raise RuntimeError(f'Gradle exit code {result.returncode}')
        elapsed = round(time.monotonic() - start)
        if command('git', 'rev-parse', '--short=12', 'HEAD') != commit:
            raise RuntimeError('Repository changed during compilation; retry for the current commit')
        stage = 'APK verification'
        verify(expected_cert)
        stage = 'upload'
        caption = (f'OriGram v{version}\n'
                   f'Коммит: {commit}\n'
                   f'Изменения: {subject}\n'
                   f'Сборка: {elapsed // 60} мин {elapsed % 60} сек\n'
                   f'Размер: {APK.stat().st_size / 1048576:.1f} МиБ\n'
                   'ARM64 • Android 16 • тестовая сборка')
        filename = f'OriGram-v{version}-{commit}.apk'
        # Publish Sky immediately; additional palettes must never block
        # discovery of an otherwise valid build. Persist each upload before
        # updating the catalog, so interrupted runs can resume safely.
        if receipt is None:
            catalog = 'OriGramUpdateV1 ' + build_time + ' sky'
            message_id = asyncio.run(publish(filename, caption + '\n' + catalog, APK))
            receipt = {'version': version, 'message_id': message_id, 'caption': caption,
                       'icons': ['sky'], 'advertised_icons': ['sky']}
            save_receipt(receipt_path, receipt)
        available_icons = list(receipt['icons'])
        icons = [icon for icon in icons if icon not in available_icons]
        if icons:
            with tempfile.TemporaryDirectory(prefix='origram-icon-') as directory:
                for icon in icons:
                    stage = 'system icon packaging: ' + icon
                    variant_name = f'OriGram-v{version}-{commit}-icon-{icon}.apk'
                    variant = Path(directory) / variant_name
                    make_variant(APK, variant, icon)
                    stage = 'system icon upload: ' + icon
                    asyncio.run(publish(variant_name, caption + '\nСистемная иконка: ' + icon, variant))
                    available_icons.append(icon)
                    receipt['icons'] = list(available_icons)
                    save_receipt(receipt_path, receipt)
                    catalog = 'OriGramUpdateV1 ' + build_time + ' ' + ','.join(available_icons)
                    asyncio.run(publish(None, receipt['caption'] + '\n' + catalog, edit_id=receipt['message_id']))
                    receipt['advertised_icons'] = list(available_icons)
                    save_receipt(receipt_path, receipt)
                    variant.unlink()
        stage = 'upload'
        catalog = 'OriGramUpdateV1 ' + build_time + ' ' + ','.join(available_icons)
        if available_icons != receipt['advertised_icons']:
            asyncio.run(publish(None, receipt['caption'] + '\n' + catalog, edit_id=receipt['message_id']))
            receipt['advertised_icons'] = list(available_icons)
        save_receipt(receipt_path, receipt)
        return 0
    except Exception as error:
        detail = redact(str(error))[:1800 if stage.startswith('system icon') else 500]
        if stage == 'APK verification':
            with LOG.open('a') as log:
                log.write('\nAPK CHECK: ' + detail + '\n')
        report = (f'❌ OriGram v{version}\nКоммит: {commit}\n'
                  f'Этап: {stage}\n{subject}\n{detail}')
        if stage in ('compilation', 'APK verification'):
            snippet = diagnostics()
            if snippet:
                report += '\n\n' + snippet
        print(report, flush=True)
        print('Full local log:', LOG, flush=True)
        try:
            asyncio.run(publish(None, report))
        except Exception as notify_error:
            print('Telegram error report could not be sent: ' + type(notify_error).__name__, flush=True)
        return 1


if __name__ == '__main__':
    raise SystemExit(main())
