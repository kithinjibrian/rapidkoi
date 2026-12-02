#!/bin/sh
# Checks every package, in the order they depend on each other: testkit,
# core, tools, then the shell, then Android's bridge into core. For each, `lughac fmt --check`, every test
# (integration ones too), and its build: tools' and the shell's binaries
# land at the repository's root as ./rapidkoi-tools and ./main. Stops at the
# first step that fails, with that step's own exit status.
#
# Run from the repository's root. `--no-build` skips the two builds, which
# are the slow part.
set -u
build=1
[ "${1:-}" = "--no-build" ] && build=0

step() {
    echo "== $*"
    "$@"
    status=$?
    if [ "$status" -ne 0 ]; then
        echo "check.sh: failed ($status): $*" >&2
        exit "$status"
    fi
}

for p in testkit core tools shell; do
    step lughac fmt --check "packages/$p"
done
step lughac check packages/testkit/src/lib.la
for p in core tools shell; do
    step lughac test --integration "packages/$p/test/"
done
step lughac fmt --check platforms/android/bridge
step lughac test --integration platforms/android/bridge/test/
if [ "$build" -eq 1 ]; then
    step lughac build packages/tools/src/main.la -o rapidkoi-tools
    step lughac build -O 2 packages/shell/src/main.la -o main
fi
echo "check.sh: all passed"
