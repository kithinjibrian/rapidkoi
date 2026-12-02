#!/bin/sh
# Builds wasmtime's C library for Rapidkoi for Android, once (PRP-082):
# wasmtime at the tag below, its C API built with cargo and the NDK r29 for
# both of the app's ABIs, stripped, into
#   ~/.cache/rapidkoi/wasmtime-<version>/<abi>/libwasmtime.so
# where Gradle finds it. An ABI already built is skipped; delete its folder
# to build it again. Needs git, Rust with the targets
# armv7-linux-androideabi and aarch64-linux-android (rustup target add …),
# and the NDK (ANDROID_NDK_HOME, else ~/Android/ndk/android-ndk-r29).
# Nothing it makes is committed.
set -eu

version=49.0.3
# The NDK's API level: Android 10, the oldest lughac builds for.
api=29
out=${RAPIDKOI_WASMTIME:-$HOME/.cache/rapidkoi/wasmtime-$version}

ndk=${ANDROID_NDK_HOME:-$HOME/Android/ndk/android-ndk-r29}
bin=$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin
if [ ! -x "$bin/llvm-strip" ]; then
    echo "wasmtime.sh: no NDK at $ndk: set ANDROID_NDK_HOME to the NDK r29" >&2
    exit 1
fi

# wasmtime's C API runs cmake for its headers: the Android SDK's, when
# there's none on PATH.
if ! command -v cmake >/dev/null 2>&1; then
    sdk=${ANDROID_HOME:-$HOME/Android/Sdk}
    for c in "$sdk"/cmake/*/bin; do
        [ -x "$c/cmake" ] && PATH=$c:$PATH
    done
    if ! command -v cmake >/dev/null 2>&1; then
        echo "wasmtime.sh: no cmake: install it, or the Android SDK's (sdkmanager \"cmake;4.1.2\")" >&2
        exit 1
    fi
fi

src=$out/src
if [ ! -d "$src/.git" ]; then
    mkdir -p "$out"
    git clone --quiet --depth 1 --branch "v$version" --recurse-submodules --shallow-submodules \
        https://github.com/bytecodealliance/wasmtime "$src"
fi

# Each ABI: Android's name for it, Rust's target, and the NDK's clang prefix.
for row in "armeabi-v7a armv7-linux-androideabi armv7a-linux-androideabi" \
    "arm64-v8a aarch64-linux-android aarch64-linux-android"; do
    set -- $row
    abi=$1 target=$2 clang=$bin/$3$api-clang
    lib=$out/$abi/libwasmtime.so
    if [ -f "$lib" ]; then
        echo "wasmtime for $abi: already built ($lib)"
        continue
    fi
    # Cargo's linker and the cc crate's compiler for this target, by the
    # names they read (the target in capitals, or with underscores).
    upper=$(echo "$target" | tr 'a-z-' 'A-Z_')
    lower=$(echo "$target" | tr '-' '_')
    env "CARGO_TARGET_${upper}_LINKER=$clang" "CC_$lower=$clang" "AR_$lower=$bin/llvm-ar" \
        cargo build --quiet --release --manifest-path "$src/Cargo.toml" -p wasmtime-c-api --target "$target"
    mkdir -p "$out/$abi"
    "$bin/llvm-strip" -o "$lib" "$src/target/$target/release/libwasmtime.so"
    echo "wasmtime for $abi: $lib"
done
