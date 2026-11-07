#!/bin/sh
# Builds Rapidkoi's Settings (guest/rust/settings) and packs it, unsigned, into
# assets/apps/settings.rkb. It declares built-in permissions, which only a
# bundle compiled into ./main may hold. Run from the repository's root, after
# `lughac build -O 2 src/main.la -o main`, then rebuild ./main, which embeds the
# bundle. The .rkb is committed, so building ./main never needs cargo.
# Rapidkoi's version, from lugha.toml, is shown in About and is the bundle's
# version. The icon is guest/rust/settings/icon.svg, since Rapidkoi refuses an
# app without one.
set -eu
version=$(sed -n 's/^version = "\(.*\)"/\1/p' lugha.toml | head -n 1)
a=guest/rust/settings/assets
RAPIDKOI_VERSION="$version" cargo build --manifest-path guest/rust/Cargo.toml --release --target wasm32-unknown-unknown -p settings
./main pack guest/rust/target/wasm32-unknown-unknown/release/settings.wasm \
    --name "Settings" --version "$version" --icon guest/rust/settings/icon.svg --color primary=#71717a \
    --asset brush.svg=$a/brush.svg --asset startup.svg=$a/startup.svg --asset user.svg=$a/user.svg \
    --asset shield.svg=$a/shield.svg --asset info.svg=$a/info.svg \
    --asset search.svg=$a/search.svg \
    --permission change_settings --permission read_you --permission read_publishers --permission manage_identity \
    --control address=settings \
    --control settings=app_settings.permissions --control settings=app_settings.recent \
    -o assets/apps/settings.rkb --force
