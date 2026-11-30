## FEATURE: Rapidkoi as packages: a GTK-free `core`, the `shell` app, the `tools` commands, and the tests' `testkit`, in one repository

**Status:** approved 2026-11-30; built (the owner: the suite passes, ./main checked by eye). From DECISION-105 (resolved): a Lugha core under a native UI on each platform, one repo of packages.

## OBJECTIVE
Nothing changes for the person using Rapidkoi: `./main` opens and behaves exactly as now. What changes is where the code lives:

```
rapidkoi/
  packages/
    core/      guests, the contract, bundles, signing, trust, the network, storage, people: no kivuli, no GTK
    shell/     the kivuli app (./main): window, ui, boot, and the modules that drive the window
    tools/     ./rapidkoi-tools pack | keygen | publish | serve: no GTK
    testkit/   what the tests share: stand-in apps, fake capabilities, TLS fixtures
  apps/        Rapidkoi's own apps, in Rust (today's guest/rust/)
  scripts/     the built-ins' scripts, and check.sh: every package's fmt, tests and build
  docs/  PRPs/  DECISIONS.md  CHANGELOG.md  CLAUDE.md  README.md
```

`./main` is the app only. The developer commands are a second binary with no GTK, so the VM serving sites no longer needs it:

```bash
./scripts/check.sh                     # every package: fmt --check, tests, builds
./rapidkoi-tools pack app.wasm --name App … -o app.rkb
./rapidkoi-tools serve site/
```

`core` is what an Android app will build on (`platforms/android/`, its own later PRP): it never imports kivuli, so nothing GTK reaches it.

## CONTEXT
- **What moves where**, worked out from every module's imports, transitively (2026-11-30):
  - **`core`, 55 modules**, none reaching `window`, `ui`, `boot`, `shell`, `commands` or kivuli: `bundles/` (all 8), `trust/` (all 4), `guest/` (24: appasks, blobasks, cards, contract, effectkinds, events, fileasks, gradients, guest, limits, links, modules, nodes, notifyasks, pictures, placeholders, props, roles, settingsasks, sqlasks, styles, times, tree, widgetasks), `net/` (5: address, dialing, fetching, keeping, network), `data/` (9: blobmap, blobs, folders, kept, openfile, parts, remembered, states, store), `people/` (5: forgotten, identity, people, people_codec, words).
  - **`shell`, the rest of `src/`**: `main.la`, `shell.la`, `boot/`, `window/`, `ui/`, and the 27 modules that drive the window: `data/` (databases, files, notificationsfile, pinfiles, preferences, queries, recentfile, restoring, saving, sessions, widgetsfile, yourappsfile), `guest/` (appanswers, effects, home, needs, noticeanswers, running, settingsanswers, storing, widgetanswers), `net/` (checks, downloads, loads, requests), `people/` (access, account).
  - **`tools`**: `commands/` (desk, landing, pack, publish, serve), with a `main.la` of its own; it imports only `core` modules.
- **Tests**, by what they import: 40 go to `core/test` (address … words), 87 stay with `shell`, and 5 go to `tools/test` (`pack`, `publish`, `serve`, `landing`, and `kept`, which publishes real sites with the commands); `fetching`, which does too, stays in `shell` with `sites.la`'s `Lab` (as built).
- **Lugha, checked in the v18 specification:**
  - A package depends on another by path: `core = { path = "../core", version = "0.1" }` (section 6).
  - The program's manifest is the `lugha.toml` beside the main file, else the nearest one above it, stopping at the folder holding `.git`. So `packages/shell/lugha.toml` governs both `packages/shell/src/main.la` and `packages/shell/test/*.la`.
  - `include_str` and `include_bytes` reach only files inside their own package's folder. So each asset lives in the package that builds it in: the icons and built-in `.rkb`s in `shell`, the backup word list in `core`, the TLS fixtures in `testkit`.
  - A dependency's own `allow = ["ffi"]` is ignored, since milestone 295. So each package grants what its own tests need, and the program grants for itself.
- **Decisions:** DECISION-105 (resolved, this layout) and DECISION-106 (resolved, capabilities). No open decision is involved; DECISION-109 (the `-O 2` build, deferred) is unchanged by this.

## REQUIREMENTS

### Must Do
- **Move, don't rewrite.**
  - Every module and test moves unchanged, except its imports. In `shell` and `tools`, a core module is `core.guest.nodes`, and so on.
  - A core test imports `core.…` where it imported `rapidkoi.…`.
  - `shell` keeps the package name `rapidkoi`, so its tests' imports stay as they are.
- **Each package has its own `lugha.toml` and `lugha.lock`**, all at version 0.1.0:
  - `core` depends on cbor, sqlite, wasmtime and imagesize, and grants `ffi` to sqlite and wasmtime.
  - `shell` depends on `core`, kivuli and `testkit`. It grants `ffi` to kivuli and `core` (which covers sqlite and wasmtime), and lists `tools` for the tests that publish sites.
  - `tools` depends on `core` and `testkit`.
  - `testkit` depends on cbor and wasmtime.
  - Only tests import `testkit`, so no binary includes it.
- **`testkit`** holds what more than one package's tests use:
  - the WebAssembly stand-in apps (`guest_of`, `counting`, `echo`, …);
  - the CBOR helpers (`t`, `kv`, `leaf`, …) and `png`;
  - the fake capabilities (`TestFs`, `NoFs`, `NoNet`, `StillClock`, `NoEntropy`, `Y2K_MS`);
  - the TLS fixtures (moved from `test/fixtures/tls/`).

  Each package keeps a small `test/support.la` for what's its own: `store_of` in `core`, and `stand_in`, `world_in`, `settle`, `said` and `newtab_stand_in` in `shell`.
- **Assets:**
  - The icons and the built-in apps' `.rkb`s move to `packages/shell/assets/`.
  - The word list moves to `packages/core/assets/words/`.
  - The Rust built-ins move from `guest/rust/` to `apps/`. Their scripts build with `./rapidkoi-tools pack` and write into `packages/shell/assets/apps/`.
- **`./rapidkoi-tools`** is built from `packages/tools/src/main.la`. It takes the commands' capabilities (`args`, `Console`, `Fs`, `Net`, `Env`, `Entropy`), and its usage line names its four commands. `./main` loses `pack`, `keygen`, `publish` and `serve`.
- **`scripts/check.sh`** runs, in dependency order (testkit, core, tools, shell), each package's `lughac fmt --check`, `lughac test --integration` and its build. It stops at the first failure with that step's real exit status.
- **Docs:**
  - CLAUDE.md's layout, commands, protected outputs and import order.
  - The README's commands.
  - `.gitignore` for the two binaries and the per-package build outputs.
  - The CHANGELOG.

### Must NOT Do
- **Change behaviour.** No module's code changes beyond its imports. In particular, the 27 window-driving modules stay in `shell` as they are, even where a small change (such as `databases.name_for` taking a trust and a path rather than an `AppPage`) would let one move to `core`. Moving more into `core` is the Android PRP's work, when its screens need it.
- **Start Android.** No `platforms/` folder yet: it arrives with its own PRP.
- **Touch anything outside this repository.** rapidkoi-rust's README and counter example, and the VM's commands, still say `./main pack` or `./main serve`. Each is changed later, when the owner says. Pushing waits for the owner, as always.
- **Put generic code here.** The fake capabilities in `testkit` (`TestFs`, `NoNet`, `StillClock`, `NoEntropy`) could serve any Lugha program. They move as they are, and are noted in DECISIONS.md as candidates for a package of their own, proposed separately.

## DESIGN
- **How the import paths are rewritten.** A script rewrites `import X` to `import core.X` in `shell` and `tools` for exactly the 55 core module paths, and `import rapidkoi.X` to `import core.X` in the 40 core tests. Then `lughac check` and `fmt` decide whether it worked. Nothing else in the files changes, so `git diff --stat -M` shows each file as a rename with a few import lines changed.
- **Testkit imports in tests:**
  - A test that used `support` for a testkit item imports it from `testkit` (`import testkit { echo, t, kv };`).
  - A test needing both keeps its `support` import for the package's own items.
  - Tests that import `sites` and `twoapps` (all in `shell`) are unchanged.
- **Decisions made in discovery (mine, for review):**
  1. **The package names:** `core`, `rapidkoi` (for the shell, keeping its tests' imports), `tools` and `testkit`. The binaries are `main` and `rapidkoi-tools`, at the repository's root, as `./main` is now.
  2. **The 27 window-driving modules stay in `shell`**, in folders named as now (`packages/shell/src/data/saving.la` beside `core`'s `data/store.la`).
  3. **`kept`'s tests go to `tools`, and `fetching`'s to `shell`:** both publish sites with the commands, and `core` can't depend on `tools`; `fetching` also builds on `sites.la`'s `Lab`, which is the shell's (as built).
  4. **`testkit` is a package, not copied support files:** one copy of the stand-in apps and fixtures, reachable from every package's tests. It depends on cbor and wasmtime only, so it imports nothing of Rapidkoi and no package cycle arises.
  5. **`scripts/check.sh`** stands in for one suite command, because lughac has no workspace. Its order is the dependency order.
  6. **Built outputs stay at the root** (`./main`, `./rapidkoi-tools`), with `-o` from the root, so the owner's commands and the protected-files list barely change: `lughac build -O 2 packages/shell/src/main.la -o main`.

## TESTS
- [ ] Every existing test runs in its new package and passes: 958 + 1 today, the same count after.
- [ ] `packages/core` checks, tests and builds its tests with no kivuli or GTK on the machine's library path: its `lugha.toml` lists neither.
- [ ] `./rapidkoi-tools` packs, publishes and serves as `./main` did: the existing `pack`, `publish` and `serve` tests, now in `tools/test`.
- [ ] `./main pack` is no longer a command: `./main` opens the window, as with any other path.
- [ ] `scripts/check.sh` fails with the failing step's exit status: a deliberately broken formatting in a scratch copy, checked once by hand.

## ACCEPTANCE
- [ ] `scripts/check.sh` passes: each package's `lughac fmt --check`, `lughac test --integration` and build.
- [ ] `./scripts/newtab.sh`, `settings.sh` and `allapps.sh` repack the built-ins into `packages/shell/assets/apps/` through `./rapidkoi-tools`, byte-identical to today's `.rkb`s for the same sources.
- [ ] CLAUDE.md, the README and the CHANGELOG describe the layout and the new commands; DECISION-105's layout notes point here.
- [ ] For the owner, by eye: `./main` opens as before (the new tab, Settings, All apps, an app from a file and from an address); `./rapidkoi-tools serve` serves the counter example's site to it.
