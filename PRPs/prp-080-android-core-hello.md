## FEATURE: Rapidkoi for Android links core: one call across, a hello world proving Lugha runs inside the app

**Status:** draft, 2026-12-02, for review. The owner: "we can link the core but do the least. just a hello world to make sure everything is working." Builds on PRP-079 (its branch, not yet merged).

## OBJECTIVE
When Rapidkoi starts on a phone, it calls into core once and logs what came back:

```
$ adb logcat -s Rapidkoi
I Rapidkoi: core: contract 11
```

The 11 is `core.guest.limits.CONTRACT_VERSION`, read by Lugha code running inside the app. If the library can't load or the call fails, the log says why, and the shell runs on as before. Nothing on screen changes: no new copy.

It runs on the owner's phone, a 32-bit-only Android Go phone (`armeabi-v7a`), and on 64-bit phones (`arm64-v8a`). Google Play requires the 64-bit build for any app with native code.

## CONTEXT
- **Checked 2026-12-02**, with lughac 0.18.25 built from lugha's `main` (milestone 299) and NDK r29 in `~/Android/ndk`:
  - `lughac build --target armv7-linux-androideabi --shared --jni <class> <file>` builds a 32-bit ARM `lib<file>.so` for Android 10+ and the class's Kotlin `object`.
  - A scratch bridge depending on `packages/core` by path, importing `core.guest.limits`, built for that target. Its only needs are `libc.so`, `libm.so` and `libdl.so`: importing a pure core module pulls in nothing of wasmtime's or sqlite's C.
  - A package can't share its name with one of its modules (E0320).
- **lughac's JNI** (its milestone 286): numbers, `bool`, `char`, strings and handles cross. A Lugha panic reaches Kotlin as `<Class>.Panic`. Exported functions get no capabilities yet (E0485), which a hello world doesn't need.
- **Creates:**
  - `platforms/android/bridge/`: a Lugha package (`lugha.toml`, `src/lib.la`, `test/lib.la`) depending on `packages/core` by path.
  - A Gradle task that builds it for both ABIs before the app builds.
- **Changes:**
  - `MainActivity.kt`: the one call and its log line.
  - `app/build.gradle.kts`: the task and the ABIs.
  - `build.sh`, the README, CLAUDE.md, `.gitignore`, the CHANGELOG.
- **Decisions:** DECISION-105 (resolved): `platforms/android/` holds "the Gradle app and a small Lugha bridge over core". No open decision applies.

## REQUIREMENTS

### Must Do
- **The bridge,** `platforms/android/bridge/` (package `bridge`, `src/lib.la`): one exported function, `extern fun contract_version(): i64 { CONTRACT_VERSION as i64 }`, from `core.guest.limits`, with a `/** … */` comment. A `@test` in `bridge/test/lib.la` checks it gives 11.
- **Gradle builds it,** for `armeabi-v7a` (`--target armv7-linux-androideabi`) and `arm64-v8a` (`--target aarch64-linux-android`):
  - A task runs before `preBuild` and calls `lughac build --shared --jni app.rapidkoi.core.Core` for each ABI.
  - It writes each `libbridge.so` into `app/build/generated/lugha/jniLibs/<abi>/`, and the Kotlin `Core` object into `app/build/generated/lugha/kotlin/`. Both are added to the app's sources.
  - Nothing generated is committed.
  - A missing `lughac` or NDK stops the build with a sentence naming what's missing (`ANDROID_NDK_HOME` unset, or `lughac` not on `PATH`).
- **The call:** `MainActivity` calls `Core.contractVersion()` once, at start.
  - On success it logs `core: contract 11` at info level under the tag `Rapidkoi`.
  - On an `UnsatisfiedLinkError` or a `Core.Panic` it logs the error at error level, and the shell runs on.
- **The app's ABIs** are exactly `armeabi-v7a` and `arm64-v8a`.
- **`build.sh`** works as before: Gradle's task does the Lugha part, given `ANDROID_NDK_HOME`, which the script sets to `~/Android/ndk/android-ndk-r29` when it's unset and that folder exists.

### Must NOT Do
- **Link more of core.** No wasmtime, sqlite, guests, contract decoding or storage: those need their C libraries built for Android, each its own work. No capabilities cross yet.
- **Change what's on screen,** or the shell's state.
- **Build for `x86_64`** (the emulator) or 32-bit x86: not asked for. Adding them later is one line each.
- **Commit generated files:** `.so`, the generated `Core.kt` and `door.h`-style headers are build outputs.

## DESIGN
- **New dependencies:** none. The NDK r29 joins the build's needs, as lughac's Android targets require. It's pinned by lugha's `tests/ndk.sh`, which fetches it.
- **Where the bridge lives:**
  - The bridge is Rapidkoi's own, the door from Android into core. It sits beside the app that uses it, `platforms/android/bridge/`, as DECISION-105 says. It isn't a `packages/` package: only Android uses it.
  - It depends on `packages/core` by path (`../../../packages/core`), granting it `ffi` as the shell does.
  - Its tests run with `lughac test --integration platforms/android/bridge/test/`, and `scripts/check.sh` gains that step.
- **Decisions made in discovery (mine, for review):**
  1. **The call** is the contract version: it proves core's own code ran, not just a string from the bridge, and needs no C.
  2. **The log line** under tag `Rapidkoi`, checked with `adb logcat -s Rapidkoi`. It isn't on screen, per "no copy in screens beyond what the owner asked for".
  3. **Gradle drives lughac** (an `Exec` task per ABI), so `./gradlew` and `build.sh` stay the one way to build, and nothing generated is committed.
  4. **The Kotlin class** is `app.rapidkoi.core.Core`, beside the app's own package.

## TESTS
- [ ] `platforms/android/bridge/test/lib.la`: `contract_version()` is 11.
- [ ] `./gradlew --no-daemon test` still passes (the shell's state); the build makes both `.so` files (checked by `assembleDebug` listing `lib/armeabi-v7a/libbridge.so` and `lib/arm64-v8a/libbridge.so` in the APK).
- [ ] On the owner's phone: `adb logcat -s Rapidkoi` shows `core: contract 11` after the app starts.

## ACCEPTANCE
- [ ] `./build.sh debug` builds, installs and the log line appears on the owner's 32-bit phone.
- [ ] `./build.sh release` builds a signed bundle holding both ABIs' libraries.
- [ ] The bridge's test passes and `scripts/check.sh` runs it; CLAUDE.md and the README name the bridge, the NDK and how to see the log; the CHANGELOG says what's new.
