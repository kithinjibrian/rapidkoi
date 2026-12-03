## FEATURE: Rapidkoi for Android keeps apps' data: their `sql`, `sql_batch`, `blob_get` and `blob_list` asks answered from a database per app in core's data folder

**Status:** approved 2026-12-03. Asked for by the owner (2026-12-02): "go with storage", after PRP-083. Builds on PRP-083 (apps open from their address) and DECISION-115 (SQLite for Android, unblocked by lughac 0.18.34's `LUGHA_INCLUDE_<TARGET>`).

## OBJECTIVE
On the phone, the person opens **Notes** from its pin. Its notes list shows (empty the first time), they write a note, and it's kept: closing the tab, or the whole app, and opening Notes again shows it. The **Counter** works as before.

Each app's data is its own database in core's data folder, named and guarded exactly as on the desktop, so an app can't reach another's data or anything outside its own. An app's mistake in its SQL reaches it as the same sentence the desktop gives (`on_fail`), and the rest of the shell runs on.

Two tabs of one app share its data: a tab brought to the front hears which tables another tab changed (`on_change` with the tables), as the desktop's other windows do.

## CONTEXT
- **Checked 2026-12-03:**
  - The desktop answers these four asks in the shell: `guest/storing.la` passes them to `data/queries.la` (in-flight count, writes one at a time per database, answers, telling other windows), which calls `data/databases.la` (`call(fs, store, name, Call)`: the file, the guard, reads, writes, blobs). `databases.la` is 513 lines, over the limit, and only `name_for`, `name_in` and `db_in` depend on the shell (`AppPage`); the rest needs only `sqlite`, `cbor` and core (`data.store`, `data.blobs`, `data.blobmap`, `guest.effectkinds`, `guest.limits`, `trust.keys`).
  - Core already lists `lugha-sqlite` 0.3 (`packages/core/lugha.toml`). It links `libs = ["sqlite3"]` and compiles `c/shim.c`, which includes `<sqlite3.h>`, checked against SQLite 3.46.1 (its `docs/SQLITE_VERSION`). It calls only SQLite's core API (`open_v2`, `prepare_v2`, `step`, binds and columns, `set_authorizer`, `progress_handler`, `limit`, `db_config`, `hard_heap_limit64`, `interrupt`).
  - lughac 0.18.34 (installed): `LUGHA_INCLUDE_<TARGET>` names a target's header folders for `[link] c` files; `LUGHA_LIBS_<TARGET>` takes several folders separated by `:`.
  - The desktop's SQLite (Ubuntu's 3.46.1) has FTS3, FTS4, FTS5, R*Tree, math functions, SOUNDEX and secure delete compiled in, so apps may rely on them.
  - The bridge's page (`page.la`) reads each update's state and drops its `effects`; `core.guest.events.Happened.Answer(msg, value)` is how an answer reaches a guest, and `core.guest.contract.reply(Reply.Failed(why))` is a refusal's value, as on the desktop.
  - A database's name comes from the app's trust (`host` and `origin`) when signed, else its address: `core.bundles.loader.Loaded.trust` gives the bridge the same `Trust` the desktop's `AppPage` keeps.
- **Changes:**
  - `packages/core/src/data/`: new `databases.la` (the generic part of the shell's) and `blobcalls.la` (the blob answers, split out to stay under 500 lines); their tests move to `packages/core/test/`.
  - `packages/shell/src/data/databases.la` keeps only the names; the shell's modules and tests that import it take `Call`, `Queried` and the calls from core.
  - `platforms/android/bridge/src/`: new `data.la`; `page.la`, `app.la`, `lib.la` change; tests.
  - `platforms/android/app/`: `Apps.kt`, `build.gradle.kts`; tests where `ShellState` changes.
  - New `platforms/android/sqlite.sh`. `platforms/android/README.md`, CHANGELOG, DECISIONS.md (DECISION-115 resolved).
- **Decisions:** DECISION-115 (decided: SQLite built by a script, both variables set); DECISION-112 and DECISION-113 (an app is an actor in a scope per tab). No open decision applies.

## REQUIREMENTS

### Must Do
**Core**
- **`core.data.databases`:** `Call`, `Queried`, `name_of(trust: Option<Trust>, path: string): Option<string>` (the desktop's naming: signed is host and origin key; an address is its host and port; a file its path; `builtin:` none), `file_of`, `call`, `size_of`, `clear`, moved unchanged in behaviour. Items the shell or bridge use are `public`, with doc comments.
- **`core.data.blobcalls`:** the blob checks and answers (`checked`, `got`, `listed`) the move splits out.

**The shell**
- `data/databases.la` keeps `name_for(p)` (now `name_of(p.trust, p.path)`), `name_in` and `db_in`. Everything else imports core's. The desktop behaves exactly as before.

**The bridge** (Lugha)
- **The data** (`data.la`): one `Data` actor for the library, like `Trust`, holding the data folder's store. It runs each call (`core.data.databases.call`) one at a time, so an app's writes never race, across its tabs. After a call that changed tables, it records them against the database's name and a counter, keeping the last 64 changes per database.
- **Asks** (`page.la`, `app.la`): a step keeps its update's `sql`, `sql_batch`, `blob_get` and `blob_list` asks, each with its `msg`, waiting; at most `MAX_IN_FLIGHT` wait, and one past that is refused at once ("This app asked for too much at once"), as on the desktop. Other asks stay dropped (PRP-082).
- **A round** (`App.answer`): runs every waiting call through `Data`, in order, and gives each answer to the guest (`Happened.Answer`: `on_answer`, or `on_fail` with the sentence); asks those answers make wait for the next round. `App.waiting()` says whether any wait.
- **Other tabs** (`App.resume`): when its tab comes to the front, an app hears the tables other tabs of the same app changed since it last looked (`Happened.DataChanged`); if more changed than `Data` kept, it gets `on_change` with no tables (`Happened.Change`). Its own writes it doesn't hear of.
- **No data folder:** an app whose database can't be named, or a library started without a data folder, is refused "This app can't keep data here", as on the desktop.
- **The exports** (`lib.la`): `open_data(s: Scope, fs: Fs, folder: string): Held<Data>`, once at start; `open_app` also takes the `Held<Data>`; `answer(a: Held<App>)`, `waiting(a: Held<App>): bool` and `resume(a: Held<App>)`. The rest as now.

**Kotlin**
- `Apps` opens `Data` in the keys' scope, at the first load, and closes it last.
- After each call on a tab, while `Core.waiting(app)` is true, the tab queues `Core.answer` on its own thread and sends the new screen, so each round shows, and presses queued meanwhile run between rounds.
- When the selected tab changes to one with an app, `Core.resume` runs on that tab's thread, then its screen is sent.

**The build**
- **`platforms/android/sqlite.sh`:** downloads SQLite 3.46.1's amalgamation from sqlite.org, checks it against its pinned SHA3-256, and compiles it with the NDK's clang for `armeabi-v7a` and `arm64-v8a` (Android 10, API 29, `-O2 -fPIC`) into a static `libsqlite3.a` and `sqlite3.h` under `~/.cache/rapidkoi/sqlite-3.46.1/<abi>/{lib,include}`, once; an ABI already built is skipped.
- **Options:** `THREADSAFE=1` and what apps may see on the desktop: FTS3 (with parentheses), FTS4, FTS5, R*Tree, math functions, SOUNDEX, secure delete; `OMIT_LOAD_EXTENSION`, since no app may load one and the guard refuses it anyway.
- **Gradle:** `LUGHA_INCLUDE_<TARGET>` is SQLite's `include`; `LUGHA_LIBS_<TARGET>` is wasmtime's folder and SQLite's `lib`. A missing one stops with "SQLite for <abi> isn't built: run platforms/android/sqlite.sh". SQLite is linked statically into the bridge; nothing built is committed.

### Must NOT Do
- **Files** (`file_open`, `file_save`, `file_save_as`): they need a file picker; a later PRP. They stay dropped.
- **`blob:` pictures** on Android's screens, or the app's size and **Forget** (no App info on Android yet).
- **Change the guard, the limits, a name or a sentence:** the desktop's rules hold on the phone, and a database moved between them would be the same app's.
- **Live updates to background tabs:** only the front tab is seen; it hears of changes when it comes to the front.
- **Change `lugha-sqlite`:** it keeps the system's SQLite on the desktop (DECISION-115).
- **Add copy** beyond the desktop's sentences.

## DESIGN
- **One `Data` actor:** writes must run one at a time per database; one actor does that for every database, the way `Trust` owns the keyring. Reads queue behind writes too, where the desktop runs them beside: a call is capped at a second (`QUERY_MS`), so the worst wait is short, and it keeps the bridge simple. A per-database actor is the step if it's ever felt.
- **Rounds Kotlin drives:** an answer can make another ask, without end. Each round ends with a screen and Kotlin queues the next behind anything the person did, so an app that keeps asking never freezes its tab or blocks a press; nothing calls Kotlin from core.
- **Names in core:** the database's name decides whose data an app sees. One function for both platforms keeps a signed app's data the same app's on either.
- **Security** (for the owner's review: these are host functions a guest reaches on Android): the calls are the desktop's, unchanged: an app's SQL runs on a connection guarded as untrusted (`Guard.untrusted()`, time, size, SQL and value limits, `rapidkoi_` names reserved); the file is named by a hash, never from anything the app says; an answer is capped at `MAX_ANSWER`; blobs by `MAX_BLOB`, `MAX_BLOBS` and `BLOBS_BYTES`; asks waiting by `MAX_IN_FLIGHT`. Kotlin is given no path, SQL or value: only whether a round waits, and the screen. SQLite is downloaded over HTTPS and checked against a pinned SHA3-256 before it's compiled; it's linked statically, so the phone's own SQLite is never used.

## TESTS
- [ ] Core (`test/databases.la`, `test/blobcalls.la`, moved from the shell's `databases.la` and `blobmap.la`): every case as now, plus `name_of` for signed, local-server, file and built-in apps.
- [ ] Shell: its tests pass unchanged apart from imports (`storing`, `queries`, `files`, `requests`, `downloads`, `account`).
- [ ] Bridge `test/data.la`: a write then a read through `Data`; a failing statement's sentence; changes recorded per database, an app's own left out, and past 64 kept, `Change`.
- [ ] Bridge `test/app.la`: a stand-in app that writes a row on `on_open` and reads it on its answer: `waiting` is true, a round answers it, the screen shows the row; a second app opened on the same data folder reads it; an ask past `MAX_IN_FLIGHT` (4) waiting is refused; an app opened without a data folder is refused.
- [ ] Kotlin (`ShellStateTest`, if `ShellState` changes): selecting a tab is seen by `Apps`.
- [ ] `sqlite.sh`: a bad hash stops before compiling (checked by hand once).

## ACCEPTANCE
- [ ] `./scripts/check.sh` passes (core, tools, shell and the bridge; both builds).
- [ ] `./platforms/android/build.sh debug` builds and installs, with SQLite built by `sqlite.sh`.
- [ ] For the owner, on the phone: open Notes, write a note, close Rapidkoi, open it and Notes again: the note is there. Open Notes in two tabs, add a note in one, switch to the other: it's listed. Counter still counts.
