# Rapidkoi for Android

Rapidkoi's shell on Android, in Kotlin with Jetpack Compose: the sidebar,
the page, the address bar and the menu, as designed on the canvas "Rapidkoi
for Android". Core isn't linked yet, so no app runs: the shell works on a
stand-in state (PRP-079).

## Building

You need JDK 17 and the Android SDK with platform 36 and its build-tools
(or Android Studio, which brings both), and `ANDROID_HOME` pointing at the
SDK.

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
- `Shell.kt`: the screens, drawn from the state. `Theme.kt`: Rapidkoi's
  colours and sizes. `MainActivity.kt`: wiring.
- `app/src/main/res/drawable/`: the desktop's icons as vector drawables.
