#!/bin/sh
# Builds OpenSSL for Rapidkoi for Android, once (PRP-083): Lugha's own
# recipe (its tests/openssl.sh: a pinned release, checked against its
# SHA-256, for Android 10 with the NDK) for both of the app's ABIs, into
#   ~/.cache/rapidkoi/openssl-<version>/<abi>/
# where Gradle finds it and lughac links it statically into the bridge. An
# ABI already built is skipped; delete its folder to build it again. Needs
# Lugha's repository (LUGHA_DIR, else ../lugha beside this one), curl, perl,
# make and the NDK (ANDROID_NDK_HOME, else ~/Android/ndk/android-ndk-r29).
# Nothing it makes is committed.
set -eu

version=3.5.4
out=${RAPIDKOI_OPENSSL:-$HOME/.cache/rapidkoi/openssl-$version}
here=$(cd "$(dirname "$0")" && pwd)
lugha=${LUGHA_DIR:-$here/../../../lugha}
recipe=$lugha/tests/openssl.sh
if [ ! -f "$recipe" ]; then
    echo "openssl.sh: no $recipe: set LUGHA_DIR to Lugha's repository" >&2
    exit 1
fi
if ! grep -q "^VERSION=$version\$" "$recipe"; then
    echo "openssl.sh: $recipe doesn't build OpenSSL $version" >&2
    exit 1
fi
export ANDROID_NDK_HOME=${ANDROID_NDK_HOME:-$HOME/Android/ndk/android-ndk-r29}

for pair in armeabi-v7a:armv7-linux-androideabi arm64-v8a:aarch64-linux-android; do
    abi=${pair%%:*}
    target=${pair#*:}
    if [ -f "$out/$abi/lib/libssl.a" ]; then
        echo "openssl.sh: $abi is built"
        continue
    fi
    # The recipe wants an empty folder: a half-built one goes first.
    rm -rf "$out/$abi"
    sh "$recipe" "$target" "$out/$abi"
    echo "openssl.sh: built $abi"
done
