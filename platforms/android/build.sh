#!/bin/sh
# Builds Rapidkoi for Android.
#
#   ./build.sh debug     the debug APK, installed on a connected phone if there is one
#   ./build.sh release   the signed bundle for Google Play
#
# A release is signed with the upload key in ~/.rapidkoi-keys (upload.jks,
# its password in upload.password; RAPIDKOI_KEYS names another folder). Its
# password is read from the file and never printed. Each release gets a
# version code from the time, minutes since 2026-01-01 UTC, so every build's
# is higher than the last and Play never refuses it as already used.
set -eu
cd "$(dirname "$0")"

# The NDK lughac builds the core bridge with: lugha's pinned r29, where its
# tests/ndk.sh puts it, unless ANDROID_NDK_HOME says otherwise.
if [ -z "${ANDROID_NDK_HOME:-}" ] && [ -d "$HOME/Android/ndk/android-ndk-r29" ]; then
    export ANDROID_NDK_HOME="$HOME/Android/ndk/android-ndk-r29"
fi

# The Android SDK: where Android Studio installs it, unless ANDROID_HOME
# or local.properties says otherwise.
if [ -z "${ANDROID_HOME:-}" ] && [ ! -f local.properties ] && [ -d "$HOME/Android/Sdk" ]; then
    export ANDROID_HOME="$HOME/Android/Sdk"
fi

case "${1:-}" in
debug)
    ./gradlew --no-daemon assembleDebug
    apk=app/build/outputs/apk/debug/app-debug.apk
    if command -v adb >/dev/null 2>&1 && adb get-state >/dev/null 2>&1; then
        adb install -r "$apk"
    else
        echo "No phone connected: the APK is $apk"
    fi
    ;;
release)
    keys=${RAPIDKOI_KEYS:-$HOME/.rapidkoi-keys}
    if [ ! -f "$keys/upload.jks" ] || [ ! -f "$keys/upload.password" ]; then
        echo "build.sh: no upload key in $keys (upload.jks and upload.password)" >&2
        exit 1
    fi
    export RAPIDKOI_KEYSTORE="$keys/upload.jks"
    export RAPIDKOI_KEY_ALIAS=upload
    RAPIDKOI_KEYSTORE_PASSWORD=$(cat "$keys/upload.password")
    export RAPIDKOI_KEYSTORE_PASSWORD
    export RAPIDKOI_KEY_PASSWORD="$RAPIDKOI_KEYSTORE_PASSWORD"
    code=$(( ($(date -u +%s) - $(date -u -d 2026-01-01 +%s)) / 60 ))
    export RAPIDKOI_VERSION_CODE="$code"
    ./gradlew --no-daemon bundleRelease
    echo "Signed bundle, version code $code: $(pwd)/app/build/outputs/bundle/release/app-release.aab"
    ;;
*)
    echo "use: ./build.sh debug | release" >&2
    exit 2
    ;;
esac
