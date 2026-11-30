#!/bin/sh
# Builds Rapidkoi's Settings (apps/settings) and packs it, unsigned, into
# packages/shell/assets/apps/settings.rkb. It declares built-in permissions, which only a
# bundle compiled into ./main may hold. Run from the repository's root, after
# `lughac build packages/tools/src/main.la -o rapidkoi-tools`, then rebuild
# ./main, which embeds the bundle. The .rkb is committed, so building ./main never needs cargo.
# Rapidkoi's version, from packages/shell/lugha.toml, is shown in About and is the bundle's
# version. The icon is apps/settings/icon.svg, since Rapidkoi refuses an
# app without one.
set -eu
version=$(sed -n 's/^version = "\(.*\)"/\1/p' packages/shell/lugha.toml | head -n 1)
a=apps/settings/assets
RAPIDKOI_VERSION="$version" cargo build --manifest-path apps/Cargo.toml --release --target wasm32-unknown-unknown -p settings
./rapidkoi-tools pack apps/target/wasm32-unknown-unknown/release/settings.wasm \
    --name "Settings" --version "$version" --icon apps/settings/icon.svg --color primary=#71717a \
    --asset brush.svg=$a/brush.svg --asset startup.svg=$a/startup.svg --asset user.svg=$a/user.svg \
    --asset shield.svg=$a/shield.svg --asset info.svg=$a/info.svg \
    --asset search.svg=$a/search.svg \
    --permission change_settings --permission read_you --permission read_publishers --permission manage_identity \
    --control address=settings \
    --control settings=app_settings.permissions --control settings=app_settings.recent \
    -o packages/shell/assets/apps/settings.rkb --force
