# Rapidkoi for Android

Rapidkoi's shell on Android, in Kotlin with Jetpack Compose: the sidebar,
the page, the address bar and the menu, as designed on the canvas "Rapidkoi
for Android" (PRP-079). The shell works on a stand-in state, but for one
app: the Counter pin runs the counter, built into the APK, in core
(PRP-082). Core is linked through `bridge/`, a Lugha package lughac builds for
32-bit and 64-bit ARM (PRP-080); at start the app logs the contract
version core speaks, and the start count core keeps in its data folder
inside the app's storage (PRP-081): `adb logcat -s Rapidkoi`.

## Building

You need JDK 17, the Android SDK with platform 36 and its build-tools (or
Android Studio, which brings both; `build.sh` finds it in `~/Android/Sdk`,
else set `ANDROID_HOME`),
`lughac` on `PATH`, and the Android NDK r29 (`sh tests/ndk.sh
~/Android/ndk` in Lugha's repository; `build.sh` finds it there, else set
`ANDROID_NDK_HOME`).

Core runs apps with wasmtime's C library, built once for both ABIs
(about 2 minutes each; it needs Rust and `cmake`, else the SDK's):

```bash
./wasmtime.sh                   # into ~/.cache/rapidkoi/wasmtime-49.0.3/<abi>/
```

The counter is committed as `app/src/main/assets/apps/counter.rkb`;
`../../scripts/counter-android.sh` builds and packs it again from
`../rapidkoi-rust` at the pinned tag (after building `./rapidkoi-tools`).

The first time, make the Gradle wrapper (with Gradle 8.11 or newer
installed), and commit it:

```bash
cd platforms/android
gradle wrapper --gradle-version 8.11.1
```

Then:

```bash
./build.sh debug                # the debug APK, installed on a connected phone
./build.sh release              # the signed bundle for Google Play
./gradlew --no-daemon test      # the shell's state and its rules, no device
```

## A release for Google Play

Play takes an app bundle signed with your upload key. Make the key once,
outside this repository (back the folder up off this computer: a lost upload key
has to be reset through Play):

```bash
mkdir -p ~/.rapidkoi-keys && chmod 700 ~/.rapidkoi-keys && cd ~/.rapidkoi-keys
openssl rand -base64 32 | tr -d '\n' > upload.password && chmod 600 upload.password
keytool -genkeypair -keystore upload.jks -storetype PKCS12 -keyalg RSA -keysize 4096 \
    -validity 10000 -alias upload -dname "CN=Rapidkoi" \
    -storepass:file upload.password -keypass:file upload.password
chmod 600 upload.jks
```

Then `./build.sh release` signs with it: it reads the password from
`upload.password` without printing it, gives the bundle a version code from
the time (so each upload's is higher than the last), and prints where the
bundle is. Building by hand instead: set `RAPIDKOI_KEYSTORE`,
`RAPIDKOI_KEYSTORE_PASSWORD`, `RAPIDKOI_KEY_ALIAS` and
`RAPIDKOI_KEY_PASSWORD`, then `./gradlew bundleRelease`.

Without the four variables, `bundleRelease` builds an unsigned bundle.

## Layout

- `app/src/main/java/app/rapidkoi/ShellState.kt`: the state, its messages
  and `update`, with the show-and-hide rule. No Android imports.
- `Shell.kt`: the screens, drawn from the state. `Screen.kt`: an app's
  screen, read from the bridge's JSON and drawn. `Theme.kt`: Rapidkoi's
  colours and sizes. `Apps.kt`: the apps running in core, a scope per
  tab, called on a thread of their own. `MainActivity.kt`: wiring.
- `app/src/main/res/drawable/`: the desktop's icons as vector drawables.
- `bridge/`: the Lugha door into core, `lughac build --shared --jni`
  for `armeabi-v7a` and `arm64-v8a` (Gradle's `lughaBridge-*` tasks), seen
  from Kotlin as `app.rapidkoi.core.Core`. An app runs as an actor
  (`app.la`) holding its page (`page.la`); its screen goes to Kotlin as
  JSON (`screens.la`). Its tests: `lughac test bridge/test/`.
