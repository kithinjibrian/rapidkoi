# CLAUDE.md — rapidkoi

rapidkoi is the Rapidkoi shell: a native desktop app, written in Lugha with kivuli (Elm architecture over GTK 4), that runs sandboxed WebAssembly apps and renders the screens they describe. The vision is `docs/source/stakeholder/vision-2026-10-17.md` (core decision 4): don't re-litigate it.

The project also grows Lugha's ecosystem (core decision 9): generic pieces become their own packages, and gaps in Lugha's tools are fixed upstream.

Where things are recorded: **DECISIONS.md** (every decision and its why: core decisions, then open, deferred and resolved), **PRPs/** (a spec per feature), **CHANGELOG.md**, and git's log. Commit messages say what changed and why.

---

## HOW WE WORK

- **Discuss before building.** Research rather than guess, and cite what you checked.
- **A feature needs an approved PRP** in `PRPs/prp-{NNN}-{feature_name}.md` (next unused number, from `PRPs/TEMPLATE.md`). Without one: no code; run a discovery (`PRPs/DISCOVERY.md`), one question at a time, each with a recommended answer, then write the PRP and wait for approval. Small fixes and chores skip the PRP when the owner says so.
- **One PRP at a time.** If the scope grows mid-way: stop, say what you found, and get approval before going on.
- **Work on a branch per PRP or chore**, from `main`. Merge into `main` only when the owner asks, after the full suite passes.
- **Never make an architectural choice silently.** Check DECISIONS.md first: `open` blocks the work (ask the owner); `resolved` is followed, not re-litigated; a new question is added as `open`, and you stop.
- **Missing or broken lughac, kivuli, lugha-wasmtime, lugha-cbor, lugha-sqlite or rapidkoi-rust features are never worked around.** Record it in DECISIONS.md (a request in `docs/specs/` when it helps), report it, and stop. It's fixed in that repository under its own rules, never from here.
- **Generic code doesn't go in rapidkoi.** Anything another Lugha program could use unchanged belongs in its own package: propose one.
- **No copy in screens beyond what the owner asked for.**
- **Files stay at or under 500 lines**, tests included. At the limit, propose a split and wait for approval.

## TESTING

- **Test first.** For every new function, a failing `@test` first, then the least code that passes it. Every function used outside its module gets a happy-path test and one per error it can return.
- Tests live in each package's `test/`, flat, named for the module (`packages/shell/src/ui/layout.la` → `packages/shell/test/layout.la`, DECISION-033). No test code in any `src/`.
- `update` and `view` are pure: test them without a display, through `kivuli.testing` (press buttons, type into inputs, read texts).
- Anything that opens a GTK window is `@test(integration)` taking `env: Env` and starts with `if !has_display(env) { skip("no display"); }`.
- A test touches only what it's given (Lugha v18): a fresh `dir: Dir`, a `Clock` stopped at 2000-01-01, seeded `Entropy`, a loopback `Net`. The shell's `test/support.la` builds the window's `World` from them (`world_in`), or `stand_in()` for the window alone; `testkit`'s `TestFs` keeps every path inside the test's folder. A test needing real time (a server sleeping past a timeout) is `@test(integration)`, saying why.
- The tests never need Rust: stand-in apps are WebAssembly text in `packages/testkit` (`counting()` for a real-looking one), with the CBOR builders, fake capabilities and TLS fixtures every package's tests share. Each package's `test/support.la` holds only what's built on its own types.
- **Run the headless tests yourself** while working (the files covering the change), and the full suite before saying a task is done. The owner checks anything visual: never claim something looks or works on screen because it compiled.
- A task is done when `./scripts/check.sh` passes: every package's `lughac fmt --check`, `lughac test --integration` (skips only for "no display"), and the builds of `./rapidkoi-tools` and `./main`.

## SECURITY — NON-NEGOTIABLE

Never build these without the owner's explicit review: authentication, sessions, cryptography, payments, secrets, running processes (`std.process`), and **any host function exposed to a WebAssembly guest** (each is a capability untrusted code can call). If unsure whether something is security-sensitive, stop and ask.

- Never hardcode credentials, keys or tokens, not even in examples. Never log sensitive data.
- Never build SQL, shell commands or file paths from untrusted input: values go in as parameters.
- Validate all external input (files, args, env, network). Never show a raw internal error: map it to a sentence in the view.
- A new dependency, `extern` or `[link]` library needs its reason in the PRP. An `extern` matches its C prototype exactly: check the header.
- **Guests are untrusted.** Everything a bundle sends (trees, messages, lengths, pointers) is hostile: bounds-check every pointer and length (a bad one is a decode error, never a crash); cap tree size, depth, string length, fuel, time and memory (`packages/core/src/guest/limits.la`), and a cap hit stops that app with a sentence; a guest never gets a GTK handle, a file path, or anything the shell didn't decide to give it.

## OUTWARD-FACING ACTIONS

Ask before anything that leaves this machine: creating repositories, adding remotes, pushing, tagging, opening PRs or issues, and anything on the VM (show the exact commands first). Before a push or tag, check the test run's real exit status: `… | tail` hides a failure.

## PROTECTED FILES

Never read, modify or delete: `.env` and `.env.*`; each package's `lugha.lock` (written only by `lughac build`/`update`); built outputs (the paths in `.gitignore`). Sibling repositories are read for reference and never written from here: `../lugha/`, `../kivuli/`, `../lugha-gtk/`, `../lugha-wasmtime/`, `../lugha-cbor/`, `../lugha-sqlite/`, `../lugha-imagesize/`, `../rapidkoi-rust/`. Keep `.llmignore` and `.claude/settings.json` in step with this list. Never build or install `lughac` yourself: when a newer one is needed, ask the owner.

---

## COMMANDS

```bash
./scripts/check.sh                    # every package: fmt --check, tests, both builds (--no-build to skip the builds)
lughac check packages/shell/src/main.la                   # type-check the app (packages/tools/src/main.la: the tools)
lughac build -O 2 packages/shell/src/main.la -o main      # build ./main (needs gtk4 via pkg-config); -O 2 for smaller stack frames (DECISION-059, DECISION-109)
lughac build packages/tools/src/main.la -o rapidkoi-tools # build ./rapidkoi-tools (no GTK)
lughac test --integration packages/core/test/             # a package's tests (or name files: lughac test packages/shell/test/tabs.la)
lughac fmt --check packages                               # formatting; drop --check to rewrite
lughac update packages/shell/src/main.la                  # re-resolve a package's git packages (rewrites its lugha.lock)
lughac explain E0312                  # an error code
lughac skill                          # how to write Lugha; the reference is ../lugha/docs/specs/Language v18 Specification.md: check it before using any feature

# Rapidkoi for Android (platforms/android/; needs JDK 17, the Android SDK platform 36, lughac and the NDK r29)
(cd platforms/android && ./gradlew --no-daemon test)    # the state's tests
./platforms/android/build.sh debug | release             # the debug APK (installed on a connected phone), or the signed bundle for Play

# Rapidkoi's own apps (apps/: newtab, settings, allapps), on rapidkoi-rust by tag: cargo, never lughac
cargo test --manifest-path apps/Cargo.toml
./scripts/newtab.sh && ./scripts/settings.sh && ./scripts/allapps.sh   # build and repack into packages/core/assets/apps/ (after building ./rapidkoi-tools), then rebuild ./main

# Running apps (opening a window is the owner's)
./main app.wasm | ./main app.rkb | ./main rapidkoi://localhost:8000
./rapidkoi-tools pack app.wasm --name App --version 0.1.0 --description "…" --icon icon.png -o app.rkb
./rapidkoi-tools serve app.rkb --port 8000      # 127.0.0.1 only
# Signed apps, from the folder whose rapidkoi.toml describes the app (e.g. ../rapidkoi-rust/examples/counter/)
./rapidkoi-tools keygen      # once; the key goes outside the project, mode 0600
./rapidkoi-tools publish     # writes site/.well-known/rapidkoi/; --withdraw VERSION --reason TEXT
./rapidkoi-tools serve site/
```

Needs: `lughac` (the owner installs it from `../lugha`), `libgtk-4-dev`, `libsqlite3-dev`, `pkgconf`, `cc`; Rust with `wasm32-unknown-unknown` for the built-ins.

## STACK

- **Lugha v18** via `lughac` 0.18 (0.18.25 or later): only what its specification documents. The world comes only through what `main` is given (`Fs`, `Net`, `Clock`, `Env`, `Entropy`): the window holds a `World` (`window/world.la`), Rapidkoi's own files go through the data folder's `Dir` in the `Store`, and each module takes the narrowest capability it needs (DECISION-106). `lugha.toml` grants `ffi` to kivuli, wasmtime and sqlite.
- **kivuli 0.69** (git package): the UI. Import through its entry (`import kivuli { View, text };`); only the entry and `kivuli.testing` are public. Styling is one door, `.style([...])` of typed values (`Font`, `Spacing`, `Sizing`, `Background`, `Border`, `When(State, …)`, …). Read `../kivuli/README.md` or its source before using any API.
- **GTK 4** only through kivuli. rapidkoi never imports `gtk`.
- **wasmtime** (C API 49) through `lugha-wasmtime` 0.2 (`wat_to_wasm`). rapidkoi declares no wasmtime `extern`.
- **Picture headers** through `lugha-imagesize` 0.2 (PRP-047): a picture's format and size before anything decodes it.
- **CBOR** through `lugha-cbor` 0.2. **SQLite** through `lugha-sqlite` 0.3: one database per app, opened with `fs` and its path (`data/databases.la`), its changed tables read with `changed()` after each call, every connection `Guard.untrusted()` with `rapidkoi_` names reserved (Rapidkoi's own statements through `run_own`, `query_own`, `Step.Own`), every call in a `Cmd.task`; an app's writes one at a time.
- **The contract is version 11, the only one** (`docs/specs/contract-11.md`, DECISION-056, PRP-053, PRP-054, PRP-059, PRP-060): named-field state, links (with `kinds`), `on_` events, boxes (in columns, rows, layers, wrapping or fitting rows), texts (with `parts`: your name and times, filled in by Rapidkoi) and typing boxes (with `label`), styles (with gradients), roles, storage with blobs (`docs/specs/blobs.md`), `now`, a required icon. Older apps are refused, never run. Any change to it is a DECISIONS.md entry and a version bump, and the guest↔host contract carries its version from its first commit: published bundles can't be recompiled.
- **The Rust SDK is `rapidkoi-rust`** (`../rapidkoi-rust`, a git dependency by tag, now `v0.5.0-pre.10`: contract 11, with parts, `now`, blobs, blob pictures and bodies, the file asks Rapidkoi answers since PRP-056, contract 10's gradients, layers, wraps and fitting rows, contract 11's icons, its recent places, apps' primary colours, notifications, All apps' asks with App info, a box's right-click: `on_context` and `menu`, widgets with places, a slider, and Settings' `you`, `publishers`, `set_name`, `start`, `backup_words` and `use_backup_words`) with the examples counter and styled. Notes is its own repository, `../notes` (core decision 27). A contract change is tagged there first; then the built-ins move to the tag and are repacked.

## ARCHITECTURE

1. **The app is one kivuli program:** a `Model`, a `Msg` enum, a pure `update` and a pure `view`. State changed anywhere else doesn't render.
2. **Never touch a GTK widget or import `gtk`.** kivuli owns the widgets.
3. **`view` does no I/O, and `update` does no file, process or network I/O**: that goes through `Cmd` (`Cmd.task`) or a module returning `Result` called from one. Fetches, apps' requests and apps' database calls are checked, then run in tasks, and answered when the result arrives. The exceptions, in `update`: calling running guests (bounded by fuel), opening a local app file the person chose (≤ 32 MB), Rapidkoi's own small files in its data folder (`data/saving.la`, `data/states.la`), Forget removing a database and an app's kept copy (PRP-043, PRP-052), and reading the system's time zone offset (`Clock.local_offset`, in `window/zones.la` only; the C library caches it, PRP-053).
4. **Each `main.la` is wiring only** (`packages/shell/src/main.la`, `packages/tools/src/main.la`): everything worth testing lives in a module.
5. **`core` never imports kivuli, GTK, the shell or the tools**: its `lugha.toml` doesn't list them, so it can't. It's what every platform's app builds on.
6. **Follow the build path in order** (shell → links → a real app → storage and sync → live sessions → history). Steps 1–3 and storage are done; sync is parked by the owner. Never build part of a later step early.

**Layout** (PRP-078): four packages in `packages/`, each with its own `lugha.toml`, `lugha.lock`, `src/` and `test/`, depending on each other by path, in one direction: testkit, core ← tools ← shell.
- `core` (GTK-free): `guest/` (running guests and the contract), `bundles/`, `trust/` (keys, signed sites), `net/` (addresses, dialing, fetching, keeping), `data/` (the data folder, storage), `people/` (identity, people); the backup word list in `assets/words/`; Rapidkoi's own apps, `assets/apps/*.rkb` (committed, built in by `bundles/builtins.la`; repack, then rebuild `./main`).
- `shell` (package `rapidkoi`, `./main`): `main.la` (wiring), `shell.la` (boot, update, view: composition), `boot/` (Rapidkoi's start as its stages, and Settle: PRP-068), `window/` (the model and its changes), `ui/` (pure views, the theme, tokens), and the modules that drive the window, in `data/`, `guest/`, `net/` and `people/` (saving, the answers to apps' asks, loads, queries, access, account). Icons are `assets/icons/` (built in with `include_str`).
- `tools` (`./rapidkoi-tools`): `main.la` and `commands/` (`pack`, `publish`, `serve`, `desk`).
- `testkit`: what the packages' tests share (stand-in apps, fake capabilities, TLS fixtures in `fixtures/`). Only tests import it.

`platforms/android/` (PRP-079): Rapidkoi for Android, in Kotlin with Jetpack Compose: `ShellState.kt` (the state and a pure `update`, no Android imports), `Shell.kt` (the screens), `Theme.kt` (Rapidkoi's colours, from `schemes.la`), the desktop's icons as vector drawables. The shell runs on a stand-in state; core is linked through `platforms/android/bridge/` (PRP-080), a Lugha package Gradle builds with `lughac --shared --jni` for `armeabi-v7a` and `arm64-v8a` (needs the NDK r29), so far two calls, logged at start (`adb logcat -s Rapidkoi`): the contract version, and a start count core keeps in its data folder, `filesDir/rapidkoi` (PRP-081; the runtime gives an export the capabilities it names, lughac milestone 300).

Within a package, imports name the folder (`import ui.layout;` binds `layout`); another package's module is named with its package (`import core.guest.nodes { Node };`). In the shell they run one way: core ← ui.tokens ← themes ← render ← window.tabs ← actions ← ui.frame ← suggestions ← window.window ← ui.content, addressbox ← layout ← shell ← main. Rapidkoi's own Rust apps are `apps/`, outside the packages.

**Errors:** expected failures return `Result<T, E>` with the module's own error enum; programmer errors `panic`. Never `Option` for an error, never a bare `string` error, never `unwrap`/`expect` on anything external (`expect("…")` only for true invariants). `update` turns every `Err` into model state the view shows; it never panics on one.

## DESIGN AND CODE STYLE

- **Read `docs/DESIGN.md` before writing any view.** Every spacing, size and text size in Rapidkoi's own screens is a token from it; every colour comes from `packages/shell/src/ui/themes.la` (the desktop theme is ignored, DECISION-031). Never a hardcoded colour, never a bare number in `Spacing`, `Sizing`, `Font` or `Border`.
- Apps style their own content (contract 7): their values are checked by `packages/core/src/guest/styles.la`, and Rapidkoi's names they use are resolved by `packages/shell/src/ui/paint.la`. The frame, address and dialogs stay Rapidkoi's.
- **Read `docs/CODE_STYLE.md` before writing code.** The shell is a program, so nothing in it is `public` (an item with no keyword is visible to its whole package, tests included). In `core`, `tools` and `testkit`, an item another package uses is `public`, with every field of a `public` struct; the rest stays package-visible. Every item used outside its module has a `/** … */` comment; every non-obvious decision inside a function has a `//` comment saying why. Code reads like the code around it.

## ANTI-PATTERNS

1. Never use a Lugha feature without checking the v18 specification (or `lughac skill`), or a kivuli API from memory.
2. Never name a function `of` (a keyword), a method like a field (E0310), or a local after an imported module (E0311).
3. Never reassign a captured variable in a closure (E0511): capture a `Ref` and `set`/`update` it.
4. Never compare messages or views with `==`: test views through `kivuli.testing`.
5. Never let a guest's failure crash the shell: a trap, a decode error or a cap hit ends that app.

Known gaps waiting on kivuli, lughac or the packages are DECISIONS.md's deferred entries (DECISION-018 lists the placeholders): don't fix or work around them here.
