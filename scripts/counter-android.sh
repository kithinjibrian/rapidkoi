#!/bin/sh
# Builds the counter app for Rapidkoi for Android (PRP-082) and packs it,
# unsigned, into platforms/android/app/src/main/assets/apps/counter.rkb,
# which the APK carries and the Counter pin opens. The counter is
# rapidkoi-rust's example at the tag Rapidkoi pins: cloned from
# ../rapidkoi-rust into ~/.cache/rapidkoi (that repository is only read)
# and built there. Run from the repository's root, after
# `lughac build packages/tools/src/main.la -o rapidkoi-tools`. The .rkb is
# committed, so building the APK never needs cargo for it. Needs Rust with
# wasm32-unknown-unknown.
set -eu

tag=v0.5.0-pre.10
src=${RAPIDKOI_CACHE:-$HOME/.cache/rapidkoi}/rapidkoi-rust-$tag
if [ ! -d "$src/.git" ]; then
    mkdir -p "$(dirname "$src")"
    git -c advice.detachedHead=false clone --quiet --depth 1 --branch "$tag" "file://$(cd ../rapidkoi-rust && pwd)" "$src"
fi

cargo build --quiet --manifest-path "$src/Cargo.toml" --release \
    --target wasm32-unknown-unknown -p counter
mkdir -p platforms/android/app/src/main/assets/apps
./rapidkoi-tools pack "$src/target/wasm32-unknown-unknown/release/counter.wasm" \
    --name Counter --version 0.3.0 --description "Counts, and says hello" \
    --icon "$src/examples/counter/icon.png" --widget count=Count \
    -o platforms/android/app/src/main/assets/apps/counter.rkb --force
