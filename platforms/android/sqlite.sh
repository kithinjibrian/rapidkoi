#!/bin/sh
# Builds SQLite for Rapidkoi for Android, once (PRP-084, DECISION-115):
# the version lugha-sqlite is checked against, its amalgamation from
# sqlite.org checked against the SHA3-256 its release log gives, compiled
# with the NDK r29 for both of the app's ABIs into
#   ~/.cache/rapidkoi/sqlite-<version>/<abi>/{include/sqlite3.h,lib/libsqlite3.a}
# where Gradle finds it and lughac links it statically into the bridge. An
# ABI already built is skipped; delete its folder to build it again. Needs
# curl, unzip, openssl (for SHA3-256) and the NDK (ANDROID_NDK_HOME, else
# ~/Android/ndk/android-ndk-r29). Nothing it makes is committed.
set -eu

version=3.46.1
# sqlite.org's name for it, and the SHA3-256 of sqlite3.c from
# https://www.sqlite.org/releaselog/3_46_1.html.
zip=sqlite-amalgamation-3460100
url=https://www.sqlite.org/2024/$zip.zip
sha3=186a1baa476b6d546de155160ca6d30ff7b7e6ee375f0bb6445e1a3d180a7dad
# The NDK's API level: Android 10, the oldest lughac builds for.
api=29
out=${RAPIDKOI_SQLITE:-$HOME/.cache/rapidkoi/sqlite-$version}

ndk=${ANDROID_NDK_HOME:-$HOME/Android/ndk/android-ndk-r29}
bin=$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin
if [ ! -x "$bin/llvm-ar" ]; then
    echo "sqlite.sh: no NDK at $ndk: set ANDROID_NDK_HOME to the NDK r29" >&2
    exit 1
fi

src=$out/src/$zip
if [ ! -f "$src/sqlite3.c" ]; then
    rm -rf "$out/src"
    mkdir -p "$out/src"
    curl -fsSL --proto '=https' -o "$out/src/$zip.zip" "$url"
    unzip -q "$out/src/$zip.zip" -d "$out/src"
fi
# Checked every run, before anything is compiled from it.
got=$(openssl dgst -sha3-256 -r "$src/sqlite3.c" | cut -d' ' -f1)
if [ "$got" != "$sha3" ]; then
    echo "sqlite.sh: $src/sqlite3.c isn't SQLite $version (SHA3-256 $got): delete $out/src and run again" >&2
    exit 1
fi

# What apps may use on the desktop, whose SQLite has these; no extension
# may be loaded, which the guard refuses anyway.
options="-DSQLITE_THREADSAFE=1 -DSQLITE_ENABLE_FTS3 -DSQLITE_ENABLE_FTS3_PARENTHESIS
    -DSQLITE_ENABLE_FTS4 -DSQLITE_ENABLE_FTS5 -DSQLITE_ENABLE_RTREE
    -DSQLITE_ENABLE_MATH_FUNCTIONS -DSQLITE_SOUNDEX -DSQLITE_SECURE_DELETE
    -DSQLITE_OMIT_LOAD_EXTENSION"

# Each ABI: Android's name for it, and the NDK's clang prefix.
for row in "armeabi-v7a armv7a-linux-androideabi" "arm64-v8a aarch64-linux-android"; do
    set -- $row
    abi=$1 clang=$bin/$2$api-clang
    lib=$out/$abi/lib/libsqlite3.a
    if [ -f "$lib" ]; then
        echo "sqlite.sh: $abi is built ($lib)"
        continue
    fi
    rm -rf "$out/$abi"
    mkdir -p "$out/$abi/include" "$out/$abi/lib"
    # shellcheck disable=SC2086 # the options are words
    "$clang" -O2 -fPIC $options -c "$src/sqlite3.c" -o "$out/$abi/sqlite3.o"
    "$bin/llvm-ar" rcs "$lib" "$out/$abi/sqlite3.o"
    rm "$out/$abi/sqlite3.o"
    cp "$src/sqlite3.h" "$out/$abi/include/"
    echo "sqlite.sh: built $abi"
done
