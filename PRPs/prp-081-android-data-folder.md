## FEATURE: Rapidkoi for Android opens core's data folder: core counts the app's starts, proving files work on the phone

**Status:** approved and built 2026-12-02. Checked on the owner's phone: the count rose 1 to 4 over four starts and was 1 again after clearing the app's storage; the folder is 0700 and the file 0600. The owner: "okay let's link the core", the next step after PRP-080, now that lughac lets an exported function take capabilities (its milestone 300, lughac's PRP-316; DECISION-111). Builds on PRP-080 (its branch, not yet merged).

## OBJECTIVE
Each time Rapidkoi starts on a phone, core opens its data folder inside the app's own storage, reads how many times it has started, adds one and saves it, and the app logs the count:

```
$ adb logcat -s Rapidkoi
I Rapidkoi: core: contract 11
I Rapidkoi: core: started 3 times
```

The count survives closing the app and restarting the phone, and starts again at 1 after the app's storage is cleared. If the folder or file can't be used, the log says why in a sentence (`core: the data folder couldn't be used: …`), and the shell runs on. Nothing on screen changes.

## CONTEXT
- **Checked 2026-12-02** with lughac 0.18.25 at milestone 300: an `extern fun` taking `Fs` and `Clock` builds for `armv7-linux-androideabi` with `--jni`, and the Kotlin method lists only the other parameters.
- **Core's storage:** `core.data.store`: `open_data(fs, path)` (the folder, made owner-only), `store_at(dir, at)`, `load(s, name, max)`, `save(s, name, bytes)` (written owner-only, synced, renamed into place), `reason(e)`. Imports only `data.folders`: no wasmtime or sqlite C.
- **Where Android keeps an app's files:** `Context.filesDir`, private to the app, removed when it's uninstalled or its storage cleared.
- **What doesn't cross JNI yet:** a Lugha value as a handle (a `Store` kept between calls). Each call here opens the folder again, which is all this step needs.
- **Changes:** `platforms/android/bridge/src/lib.la` and its test, `MainActivity.kt`, the README, the CHANGELOG, DECISIONS.md (DECISION-111 resolved).
- **Decisions:** DECISION-111 (deferred, waiting on lughac: now shipped) becomes resolved. DECISION-105 (resolved): the bridge lives in `platforms/android/bridge/`. No open decision applies.

## REQUIREMENTS

### Must Do
- **The export,** `extern fun count_start(fs: Fs, folder: string): string`: opens the data folder at `folder` with `open_data`, then counts the start. It gives back the log line's text: `started N times` (`started 1 time` the first time), or `the data folder couldn't be used: <reason>` from `reason(e)`.
- **The count** is its own function, `started(s: Store): Result<i64, StoreError>`, tested without Android:
  - reads `starts` (at most 32 bytes) from the store; no file is 0;
  - a file that isn't a whole number from 0 up counts as 0, so a broken file starts the count again rather than stopping the app;
  - saves the count plus one and returns it.
- **The call:** `MainActivity` calls `Core.countStart("${filesDir.absolutePath}/rapidkoi")` once at start, after the contract version, and logs `core: <text>` at info level under the tag `Rapidkoi`. A `LinkageError` or `Core.Panic` is logged at error level, and the shell runs on, as PRP-080's call does.
- **Off the main thread?** No: one small file at start is milliseconds, the same as PRP-080's call. Moving core's calls off Android's main thread comes with the first slow one.

### Must NOT Do
- **Keep a `Store` between calls**, or pass any Lugha value to Kotlin as a handle: lughac can't yet; a later need, recorded when a PRP needs it.
- **Run guests, wasmtime, sqlite or the network.** Those need their C libraries built for Android, each its own PRP.
- **Change the screens** or the shell's state.
- **Write outside `filesDir`,** or ask Android for any permission: the app's own folder needs none.

## DESIGN
- **New dependencies:** none.
- **Security:** core gets `Fs`, all of the file system the app can reach, which on Android is the app's own sandbox. It's given one path, built by the app, never from outside input. The file holds a number; a hostile one is read as 0, never trusted further.
- **Decisions made in discovery (mine, for review):**
  1. **What proves storage:** a start count. It needs reading, writing and the folder, and survives restarts, so a correct count on the third start shows the whole path works. It's not part of the desktop's data folder format: the file is `starts`, which the desktop never reads.
  2. **The data folder** is `filesDir/rapidkoi`, so the folder's layout matches the desktop's, below one name.
  3. **The export gives a string,** the log line's text: an error can't cross JNI as a `Result`, and Kotlin only logs it.
  4. **The export stays thin:** it opens the folder from `Fs` and calls `started`, which a plain `@test` runs with its own folder (a plain test can't take `Fs`).

## TESTS
- [ ] `platforms/android/bridge/test/lib.la`: `started` gives 1, then 2, on a fresh test folder; a `starts` file holding `x`, `-4` or 40 bytes counts as 0 and gives 1; the contract version is still 11.
- [ ] `./gradlew --no-daemon test` passes; `assembleDebug` builds both ABIs.
- [ ] On the owner's phone: the count goes 1, 2, 3 over three starts, keeps after closing the app, and is 1 again after clearing its storage.

## ACCEPTANCE
- [ ] `./build.sh debug` installs it and `adb logcat -s Rapidkoi` shows the count rising.
- [ ] `./scripts/check.sh --no-build` passes, the bridge's tests included.
- [ ] DECISION-111 resolved; README and CHANGELOG updated.
