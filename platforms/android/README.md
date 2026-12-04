# Rapidkoi for Android

Rapidkoi's shell on Android, in Kotlin with Jetpack Compose: the sidebar,
the page, the address bar and the menu, as designed on the canvas "Rapidkoi
for Android" (PRP-079). A pin or an address opens its app from its site, fetched and checked
by core as on the desktop, and runs it in core (PRP-082, PRP-083), its
data kept in a database per app as on the desktop (PRP-084), its requests
sent to its servers and the time given as on the desktop (PRP-085). Your
pins and every app you open are kept as on the desktop (PRP-086), and an
app's screen is drawn as on the desktop (PRP-087), with its bundle's
pictures and apps' icons, drawn by AndroidSVG when they're SVGs (PRP-088),
and its pictures from its servers and its own storage, fetched and checked
on core's rules as on the desktop (PRP-092). All
apps is the desktop's, run from the bytes built into core (PRP-089), and
its App info and Forget are the desktop's, but Account and App settings
(PRP-090). Core
is linked through `bridge/`, a Lugha package lughac builds for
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

Core runs apps with wasmtime's C library, fetches them with OpenSSL and
keeps their data with SQLite, each built once for both ABIs (wasmtime
needs Rust and `cmake`, else the SDK's; OpenSSL uses Lugha's own recipe,
from `../lugha` or `$LUGHA_DIR`, and needs curl, perl and make; SQLite
needs curl, unzip and openssl, and lughac 0.18.34 or later to find its
header). The bridge needs lughac 0.18.35 or later, which passes bytes to
Kotlin:

```bash
./wasmtime.sh                   # into ~/.cache/rapidkoi/wasmtime-49.0.3/<abi>/
./openssl.sh                    # into ~/.cache/rapidkoi/openssl-3.5.4/<abi>/
./sqlite.sh                     # into ~/.cache/rapidkoi/sqlite-3.46.1/<abi>/
```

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
- `Shell.kt`: the screens, drawn from the state; `Dock.kt`, the dock. `Screen.kt`: an app's
  screen, read from the bridge's JSON; `Draw.kt` draws it, and `Looks.kt`
  resolves Rapidkoi's names in it. `Theme.kt`: Rapidkoi's
  colours and sizes. `Apps.kt`: the apps running in core, each tab's in a
  scope and on a thread of its own. `Info.kt`: App info and Forget's
  question. `MainActivity.kt`: wiring.
- `app/src/main/res/drawable/`: the desktop's icons as vector drawables.
- `bridge/`: the Lugha door into core, `lughac build --shared --jni`
  for `armeabi-v7a` and `arm64-v8a` (Gradle's `lughaBridge-*` tasks), seen
  from Kotlin as `app.rapidkoi.core.Core`. An app opens from its address
  (`opening.la`), checked against the keys one actor trusts (`trust.la`),
  and runs as an actor (`app.la`) holding its page (`page.la`); its screen
  goes to Kotlin as JSON (`screens.la`, its looks by `looks.la`). Its asks (`pending.la`) wait for
  rounds Kotlin queues: its data answered through one actor (`data.la`)
  running core's database calls, and its requests' replies, sent by core
  on Kotlin's threads, outside the app. Your apps, pins and recent places
  are one actor (`yours.la`) writing core's files, which answers All
  apps' and the new tab's asks too: each is an `App` started from core's
  built-in bytes (`built_in`, by its `Role`), the only one whose asks for
  your apps or places are kept. An app from an address gives its place
  for Kotlin to record (`remember`). App info's facts are
  core's, read without starting the app (`info.la`), and Forget clears an
  app's data through the data actor. Its tests: `lughac test bridge/test/`.
