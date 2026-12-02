## FEATURE: Rapidkoi for Android opens apps from their address: pins and the address bar load signed sites, checked by core

**Status:** approved 2026-12-02. Asked for by the owner (2026-12-02): "go with option 1", after PRP-082. Builds on PRP-082 (an app runs in core, drawn with Compose).

## OBJECTIVE
On the phone, the person taps the **Counter** pin, or types `counter.dafifi.net` in the address bar. Its tab shows a spinner while core fetches the site, checks its signature and key, and opens it; then the counter shows and counts, as in PRP-082. The **Notes** pin opens `notes.dafifi.net` the same way. A site that can't be reached or fails a check shows core's sentence for why, and the rest of the shell runs on.

The first key seen for a host is trusted and remembered in core's data folder, so a site later signed by another key without a signed trail is refused, as on the desktop. A copy of each opened app is kept, and opens when its site can't be reached.

Apps' asks stay unanswered (PRP-082): Notes runs but saves nothing (the owner, 2026-12-02: "Open it anyway").

## CONTEXT
- **Checked 2026-12-02:**
  - Core already opens a signed app from its address: `net.keeping.open_app(address, known, network, timeout, keeping)` fetches the key file, index and build, checks them (`trust.verify`), keeps a copy (`data.kept`), and falls back to the copy when the site can't be reached. `net.dialing.reaching(net, clock)` gives its `Network`; `bundles.loader.checked_fetched` reads the result; `why(refusal)` is the sentence.
  - The trusted keys are core's too: `trust.verify`'s `Keyring` (`known_for`, `record`) and its file, `data.remembered` (`trust_file`, `read_trust`), in the data folder (`data.store`).
  - These reach `std.http`, `std.tls` and `std.crypto`, so the bridge needs OpenSSL for Android: lughac links a static OpenSSL named by `LUGHA_OPENSSL_<TARGET>` (E0334, E0336), and Lugha's `tests/openssl.sh` builds OpenSSL 3.5.4 for `armv7-linux-androideabi` and `aarch64-linux-android` (API 29, the NDK). On Android, `std.tls` trusts the system's certificate store.
  - Android needs `android.permission.INTERNET` in the manifest (granted at install, no prompt).
- **Changes:**
  - `platforms/android/bridge/src/` (`lib.la`, `app.la`, `page.la`, a new `opening.la` and `trust.la`) and its tests.
  - `platforms/android/app/` (`Apps.kt`, `ShellState.kt`, `Shell.kt`, `build.gradle.kts`, `AndroidManifest.xml`) and its tests; the built-in `assets/apps/counter.rkb` is removed.
  - A new `platforms/android/openssl.sh`; `scripts/counter-android.sh` is removed.
  - `platforms/android/README.md`, CHANGELOG, DECISIONS.md.
- **Decisions:** DECISION-112 and DECISION-113 (resolved) hold: an app is an actor in a scope per tab. No open decision applies. The owner's choice (Notes opens anyway) is a new resolved entry.

## REQUIREMENTS

### Must Do
**The bridge** (Lugha)
- **Trust** (`trust.la`): one `Trust` actor for the whole library, started in a scope Kotlin opens at start. It reads the keyring from the data folder's trust file (an unreadable or missing file is an empty keyring), answers `known_for(host)`, and records what a load found, writing the trust file after each change. One actor, so two loads never write it at once.
- **Opening** (`opening.la`): `open(trust, fs, net, clock, data, address)` parses the address (`net.address.parse`), takes the host's identities from `Trust`, calls `keeping.open_app` with the data folder's store (site first: `cache_first` off, so the kept copy opens only when the site can't be loaded; the desktop's open-from-copy-then-check is a later PRP), records what came back in `Trust`, and checks and compiles the build as `bundles.loader` does. It gives the module and its manifest, or a refusal sentence.
- **The app** (`app.la`): `App.start` opens from an address instead of a path; everything after compiling is PRP-082's page.
- **The exports** (`lib.la`):
  - `open_trust(s: Scope, fs: Fs, folder: string): Held<Trust>`, once at start.
  - `open_app(s: Scope, t: Held<Trust>, fs: Fs, net: Net, clock: Clock, folder: string, address: string): Held<App>`, replacing PRP-082's path.
  - `press`, `change`, `screen` and `close_app` as now. `count_start` and `contract_version` stay.
- **Failures:** an address that isn't one, a site that can't be reached with no kept copy, a refused site (a bad signature, an untrusted key, a withdrawn version, a build over the limit) and an app that can't start each give a stopped page with core's sentence. Nothing panics on a network or trust failure.

**Kotlin**
- **Opening:** any tab with a host runs its app (no more `COUNTER_HOST`). `Apps` opens the trust actor's scope once and passes `filesDir/rapidkoi` and `rapidkoi://<host>`. The pins are unchanged: `notes.dafifi.net`, `counter.dafifi.net`.
- **Loading:** while a tab has no screen yet, its page shows a spinner in the accent colour, with no words.
- **Calls:** a load blocks on the network, so loads don't queue behind other tabs' presses: each tab's calls run in order on a thread of its own (an executor per tab), never the main thread.
- **Manifest:** `android.permission.INTERNET`.

**The build**
- **`platforms/android/openssl.sh`:** runs Lugha's `tests/openssl.sh` (from `$LUGHA_DIR`, else `../lugha`) for both Android targets into `~/.cache/rapidkoi/openssl-3.5.4/<abi>/`, once; it skips an ABI already built.
- **Gradle:** sets `LUGHA_OPENSSL_ARMV7_LINUX_ANDROIDEABI` and `LUGHA_OPENSSL_AARCH64_LINUX_ANDROID` for the bridge's build; a missing one stops with "OpenSSL for <abi> isn't built: run platforms/android/openssl.sh". OpenSSL is linked statically into the bridge; nothing built is committed.

### Must NOT Do
- **Answer asks** (storage, identity, notifications, widgets), follow links, or run timers.
- **Open from the kept copy first** and check the site afterwards (the desktop's `net.checks`): a later PRP.
- **Ask about a moved key or several apps at one address** ("Which app?"): a site signed by a key with no trail from the trusted one is refused with core's sentence.
- **Give Kotlin a path, a key or the site's bytes:** only the address goes in, and a screen or sentence comes out.
- **Open local files or plain-HTTP servers on the phone:** only what the address bar and pins name.
- **Add copy** beyond core's sentences.

## DESIGN
- **Trust in one actor:** the keyring is shared state written to disk; one actor owns it, so loads in several tabs never interleave writes. A load takes the host's identities, then records its result: two first loads of one new host at once each trust the key they saw, as the desktop's snapshot-and-record does, and the second finds it already recorded.
- **Site first:** opening from the copy first needs the check that follows it, which shows notices in the shell; without it a withdrawn version would run unnoticed. Asking the site first is always current, and the copy still opens offline.
- **A thread per tab:** PRP-082 ran every call on one thread; a load can take up to the fetch timeout (`FETCH_TIMEOUT_MS`), which would freeze presses in every other tab.
- **Security:**
  - Every site is checked by core exactly as on the desktop: signature, trusted key, index sequence, build hash and size, contract version, limits. Nothing in the bridge or Kotlin skips a check.
  - Hosts that resolve to this phone or the local network are refused by core's dialing (`check_addresses`).
  - The trust file and kept copies live in the app's own storage (`filesDir/rapidkoi`, owner-only, PRP-081).
  - TLS trusts Android's system certificate store (lughac on Android).
  - New permission: `INTERNET`. New dependency: OpenSSL 3.5.4 (Apache-2.0), built by Lugha's pinned, hash-checked recipe, linked statically: the network and the checks need it.
- **File sizes:** the bridge's new modules stay small; `Apps.kt` grows by the per-tab executors.

## TESTS
- [ ] **Bridge** (`lughac test platforms/android/bridge/test/`):
  - Trust: a new keyring records a host's key and writes the trust file; a second `Trust` on the same folder reads it back; an unreadable file is an empty keyring.
  - Opening, over a loopback `Net` with a plain-HTTP server on `127.0.0.1` serving testkit's `counting()` bundle (core's development path): the app opens and counts.
  - A port nothing listens on gives core's unreachable sentence; an address that isn't one gives its sentence; a server answering 404 gives core's sentence.
  - (Signed checking is core's, already tested in `packages/shell/test/fetching.la`.)
- [ ] **Kotlin** (`./gradlew test`): any tab with a host is one `Apps` runs; an empty tab isn't.
- [ ] **The build:** `./build.sh debug` builds both ABIs with OpenSSL after `openssl.sh`; without it, Gradle stops with the sentence naming the script.

## ACCEPTANCE
- [ ] `./scripts/check.sh` passes, and `(cd platforms/android && ./gradlew --no-daemon test)`.
- [ ] `lughac fmt --check` is clean on the bridge; every file is at or under 500 lines.
- [ ] DECISIONS.md records the owner's choice: apps asking for storage open anyway.
- [ ] On the phone (I can drive it over adb; the owner judges the look):
  - Tap **Counter**: a spinner, then the counter from `counter.dafifi.net`; it counts.
  - Type `notes.dafifi.net`: Notes opens.
  - Type a host that doesn't exist: core's sentence shows.
  - With Wi-Fi and data off, reopen Counter: the kept copy opens.
