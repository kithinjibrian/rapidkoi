#!/bin/sh
# Builds Rapidkoi's All apps (apps/allapps) and packs it, unsigned, into
# packages/shell/assets/apps/allapps.rkb. It declares built-in permissions, which only a bundle
# compiled into ./main may hold. Run from the repository's root, after
# `lughac build packages/tools/src/main.la -o rapidkoi-tools`, then rebuild
# ./main, which embeds the bundle. The icon is apps/allapps/icon.svg, since Rapidkoi refuses an app
# without one.
set -eu
cargo build --manifest-path apps/Cargo.toml --release --target wasm32-unknown-unknown -p allapps
./rapidkoi-tools pack apps/target/wasm32-unknown-unknown/release/allapps.wasm \
    --name "All apps" --version 0.1.0 --icon apps/allapps/icon.svg --color primary=#ff7700 \
    --asset search.svg=apps/allapps/assets/search.svg \
    --permission read_apps --permission open_apps --permission manage_pins \
    --control address=settings --control settings=app_settings.permissions \
    -o packages/shell/assets/apps/allapps.rkb --force
