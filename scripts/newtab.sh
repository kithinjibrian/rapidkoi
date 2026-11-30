#!/bin/sh
# Builds Rapidkoi's new tab (apps/newtab) and packs it, unsigned, into
# packages/shell/assets/apps/newtab.rkb. It declares built-in permissions and controls of
# Rapidkoi's own frame, which only a bundle compiled into ./main may hold.
# Run from the repository's root, after
# `lughac build packages/tools/src/main.la -o rapidkoi-tools`, then rebuild
# ./main, which embeds the bundle. The .rkb is committed, so
# building ./main never needs cargo. Pictures in apps/newtab/assets/ are
# packed under their names; the icon is apps/newtab/icon.svg, since
# Rapidkoi refuses an app without one.
set -eu
cargo build --manifest-path apps/Cargo.toml --release --target wasm32-unknown-unknown -p newtab
a=apps/newtab/assets
./rapidkoi-tools pack apps/target/wasm32-unknown-unknown/release/newtab.wasm \
    --name "New tab" --version 0.1.0 --icon apps/newtab/icon.svg --color primary=#ff7700 \
    --asset wordmark.svg=$a/wordmark.svg --asset x.svg=$a/x.svg \
    --permission read_left_off --permission open_apps --permission restore_session \
    --permission read_notifications --permission show_widgets \
    --control address=settings --control address=share \
    --control settings=app_settings.permissions \
    -o packages/shell/assets/apps/newtab.rkb --force
