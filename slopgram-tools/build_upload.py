#!/usr/bin/env python3
"""Build and publish a private Android 16 development build; keep credentials local."""
import asyncio
import json
import os
import re
import subprocess
import time
import zipfile
from pathlib import Path

os.umask(0o077)
ROOT = Path(__file__).resolve().parents[1]
HOME = Path.home()
BASE = HOME / '.slopgram'
LOG = HOME / 'slopgram-build.log'
APK = ROOT / 'TMessagesProj_AppStandalone/build/intermediates/apk/afat/debug/app.apk'
SDK = Path(os.environ.get('ANDROID_HOME') or HOME / 'android-sdk')
TOOLS = SDK / 'build-tools/36.0.0'
CHAT = -1004324232598
EXPECTED_CERT = 'a567aa681d813a4d13a2771252aa75980acac064cbbba0f85f9490c58c6ca8b1'


def command(*args):
    return subprocess.check_output(args, cwd=ROOT, stderr=subprocess.STDOUT, text=True).strip()


def redact(text):
    for path, key in [(BASE / 'api.json', 'api_hash'), (BASE / 'signing.json', 'password')]:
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
    pattern = re.compile(r'(?i)(\berror:|^e: |^FAILURE:|^> Task .* FAILED$|^Execution failed for task|^Could not |^Caused by:|^BUILD FAILED|^APK CHECK:|^> Compilation failed)')
    selected = list(dict.fromkeys(redact(line.strip())[:400] for line in lines if pattern.search(line)))
    return '\n'.join(selected[:15])[:2300]


async def publish(filename, message, file=None):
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
        if file is None:
            sent = await client.send_message(chat, message[:3900], parse_mode=None)
        else:
            last = -10
            def progress(done, total):
                nonlocal last
                percent = int(done * 100 / total) if total else 100
                if percent >= last + 10 or percent == 100:
                    print(f'Uploading: {percent}%', flush=True)
                    last = percent
            document = await client.upload_file(str(file), file_name=filename, progress_callback=progress)
            sent = await client.send_file(chat, document, force_document=True, caption=message[:1000], parse_mode=None)
        print(f'Telegram message: {sent.id}', flush=True)
    finally:
        await client.disconnect()


def verify():
    if not APK.is_file():
        raise RuntimeError('APK not found')
    cert = command(str(TOOLS / 'apksigner'), 'verify', '--print-certs', '--min-sdk-version', '36', str(APK))
    if not re.search(r'certificate SHA-256 digest:\s*' + EXPECTED_CERT + r'\b', cert, re.I):
        raise RuntimeError('Unexpected APK signing certificate')
    badging = command(str(TOOLS / 'aapt'), 'dump', 'badging', str(APK))
    if not re.search(r"^package: name='org\.slopgram\.messenger'", badging, re.M):
        raise RuntimeError('Incorrect APK package')
    manifest = command(str(TOOLS / 'aapt'), 'dump', 'xmltree', str(APK), 'AndroidManifest.xml')
    if re.search(r'(?im)^.*android:testOnly.*(?:0xffffffff|=true)\s*$', manifest):
        raise RuntimeError('APK is testOnly')
    with zipfile.ZipFile(APK) as archive:
        abis = {name.split('/')[1] for name in archive.namelist() if name.startswith('lib/') and name.endswith('.so')}
    if abis != {'arm64-v8a'}:
        raise RuntimeError('Unexpected APK architectures: ' + ', '.join(sorted(abis)))


def main():
    os.environ.setdefault('ANDROID_HOME', str(SDK))
    os.environ.setdefault('ANDROID_SDK_ROOT', str(SDK))
    version, commit, subject = '?', '?', ''
    stage = 'configuration'
    try:
        version = (ROOT / 'SLOPGRAM_VERSION').read_text().strip()
        if not re.fullmatch(r'\d+\.\d+\.\d+', version):
            raise RuntimeError('Invalid SLOPGRAM_VERSION')
        commit = command('git', 'rev-parse', '--short=12', 'HEAD')
        subject = redact(command('git', 'log', '-1', '--format=%s'))[:240]
        stage = 'compilation'
        start = time.monotonic()
        print(f'Building SlopGram {version} ({commit})', flush=True)
        with LOG.open('w') as log:
            result = subprocess.run([
                './gradlew', ':TMessagesProj_AppStandalone:assembleAfatDebug',
                '-PslopgramArm64', '-Pandroid.injected.build.api=36',
                '-Pandroid.injected.build.abi=arm64-v8a', '-Pandroid.injected.testOnly=false',
                '--build-cache', '--max-workers=2', '--console=plain'
            ], cwd=ROOT, stdout=log, stderr=subprocess.STDOUT)
        if result.returncode:
            raise RuntimeError(f'Gradle exit code {result.returncode}')
        elapsed = round(time.monotonic() - start)
        stage = 'APK verification'
        verify()
        stage = 'upload'
        caption = (f'SlopGram Android v{version}\n'
                   f'Коммит: {commit}\n'
                   f'Изменения: {subject}\n'
                   f'Сборка: {elapsed // 60} мин {elapsed % 60} сек\n'
                   f'Размер: {APK.stat().st_size / 1048576:.1f} МиБ\n'
                   'ARM64 • Android 16 • тестовая сборка')
        filename = f'SlopGram-Android-v{version}-{commit}.apk'
        asyncio.run(publish(filename, caption, APK))
        return 0
    except Exception as error:
        detail = redact(str(error))[:500]
        if stage == 'APK verification':
            with LOG.open('a') as log:
                log.write('\nAPK CHECK: ' + detail + '\n')
        report = (f'❌ SlopGram Android v{version}\nКоммит: {commit}\n'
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
