# OriGram

OriGram is an unofficial Telegram client for Android, focused on user experience and functionality. It is based on the [Telegram Android source code](https://github.com/TelegramMessenger/Telegram-Android) and was previously developed under the name SlopGram.

The project is currently in development. It is not affiliated with Telegram. The Android application ID is `org.origram.messenger`. Builds before 0.1.20 used `org.slopgram.messenger` and are separate installations.

## Before installing and signing in

> [!IMPORTANT]
> Keep your existing Telegram app signed in until you have successfully signed in to OriGram. Telegram restricts SMS and phone-call verification for unofficial clients in some cases. A login code may arrive in the Telegram service chat in an existing session instead.
>
> If you have no active session and cannot receive a code in OriGram, sign in using the official Telegram app first, then try OriGram again. Once signed in to OriGram, you can uninstall the official app. Keep access to your account recovery methods.
>
> [Telegram authorization documentation](https://core.telegram.org/api/auth) · [Official Telegram for Android](https://telegram.org/android)

> [!IMPORTANT]
> **Перед установкой и входом:** не удаляйте официальный Telegram и не выходите из аккаунта до успешного входа в OriGram. Telegram может ограничивать получение кодов по SMS и звонку для сторонних клиентов. Код может прийти в служебный чат Telegram в другом приложении, где вы уже авторизованы. Если активной сессии нет и код не приходит, сначала войдите в официальный Telegram, затем в OriGram. После успешного входа официальный клиент можно удалить. [Подробнее](https://core.telegram.org/api/auth).

### Network availability / Доступность сети

OriGram uses the same Telegram servers and protocol as the official client. If access to Telegram is blocked, throttled or otherwise disrupted, OriGram may also be unavailable or slow. Installing OriGram does not automatically bypass network restrictions.

OriGram использует те же серверы и протокол Telegram, что и официальный клиент. При блокировках, замедлении или перебоях в работе Telegram OriGram также может не работать или работать медленно. Установка OriGram сама по себе не обходит сетевые ограничения.

## Development

The project uses the existing Android SDK/NDK and Gradle setup. The development build is published by `origram-tools/build_upload.py`; the previous entry point remains available for existing build watchers. Version information is in `ORIGRAM_VERSION`. API credentials and signing files stay local in `~/.origram/` and must not be committed. The build log is written to `~/origram-build.log`. Run `python3 origram-tools/create_signing_key.py` once on the build machine to create the permanent OriGram PKCS#12 key (alias `origram`) and local certificate fingerprint. Keep `~/.origram/signing-origram.p12` and `~/.origram/signing-origram.json` private. The old signing files are not modified. Register the new package in the existing Firebase project and save its `google-services.json` to the ignored path `TMessagesProj_AppStandalone/src/afat/google-services.json` before building. The uploader checks the package and the locally pinned certificate before upload.

### Local build performance

The default Gradle heap is 6 GiB with at most 12 workers, parallel execution and build caching. These defaults are tuned for the current 10 GiB WSL development builder; override them locally for other machines. Native C/C++ compilation uses ccache when it is installed on the host. On Ubuntu, install it with `sudo apt install ccache`, then optionally set a cache size with `ccache --max-size=10G` and inspect hits with `ccache --show-stats`. The first cached build may be slower; subsequent recompilations can reuse cached objects. Set the CMake option `ORIGRAM_USE_CCACHE=OFF` to disable automatic detection. No cache is required to build the project.

## Upstream documentation

## Creating your Telegram Application

We welcome all developers to use our API and source code to create applications on our platform.
There are several things we require from **all developers** for the moment.

1. [**Obtain your own api_id**](https://core.telegram.org/api/obtaining_api_id) for your application.
2. Please **do not** use the name Telegram for your app — or make sure your users understand that it is unofficial.
3. Kindly **do not** use our standard logo (white paper plane in a blue circle) as your app's logo.
3. Please study our [**security guidelines**](https://core.telegram.org/mtproto/security_guidelines) and take good care of your users' data and privacy.
4. Please remember to publish **your** code too in order to comply with the licences.

### API, Protocol documentation

Telegram API manuals: https://core.telegram.org/api

MTproto protocol manuals: https://core.telegram.org/mtproto

### Compilation Guide

**Note**: In order to support [reproducible builds](https://core.telegram.org/reproducible-builds), this repo contains dummy release.keystore,  google-services.json and filled variables inside BuildVars.java. Before publishing your own APKs please make sure to replace all these files with your own.

You will require Android Studio 2025.1.4, Android NDK 27.2.12479018 and Android SDK 37 (compile SDK; target SDK 36), and JDK 21. Configure Gradle to run with JDK 21 (for example via JAVA_HOME on the local build machine).

1. Clone the Telegram source code with its submodules:
   ```bash
   git clone --recursive --shallow-submodules https://github.com/DrKLO/Telegram.git Telegram
   ```
   In case you forgot the `--recursive` flag, change to the `Telegram` directory and run:
   ```bash
   git submodule init && git submodule update --init --recursive --depth=1
   ```
2. Copy your release.keystore into TMessagesProj/config
3. Fill out RELEASE_KEY_PASSWORD, RELEASE_KEY_ALIAS, RELEASE_STORE_PASSWORD in gradle.properties to access your  release.keystore
4.  Go to https://console.firebase.google.com/, create two android apps with application IDs org.telegram.messenger and org.telegram.messenger.beta, turn on firebase messaging and download google-services.json, which should be copied to the same folder as TMessagesProj.
5. Open the project in the Studio (note that it should be opened, NOT imported).
6. Fill out values in TMessagesProj/src/main/java/org/telegram/messenger/BuildVars.java – there’s a link for each of the variables showing where and which data to obtain.
7. You are ready to compile Telegram.

### Localization

We moved all translations to https://translations.telegram.org/en/android/. Please use it.
