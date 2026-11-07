#!/bin/sh
# Builds Rapidkoi's All apps (guest/rust/allapps) and packs it, unsigned, into
# assets/apps/allapps.rkb. It declares built-in permissions, which only a bundle
# compiled into ./main may hold. Run from the repository's root, after
# `lughac build -O 2 src/main.la -o main`, then rebuild ./main, which embeds the
# bundle. The icon is guest/rust/allapps/icon.svg, since Rapidkoi refuses an app
# without one.
set -eu
cargo build --manifest-path guest/rust/Cargo.toml --release --target wasm32-unknown-unknown -p allapps
./main pack guest/rust/target/wasm32-unknown-unknown/release/allapps.wasm \
    --name "All apps" --version 0.1.0 --icon guest/rust/allapps/icon.svg --color primary=#ff7700 \
    --asset search.svg=guest/rust/allapps/assets/search.svg \
    --permission read_apps --permission open_apps --permission manage_pins \
    --control address=settings --control settings=app_settings.permissions \
    -o assets/apps/allapps.rkb --force
