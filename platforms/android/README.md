# Rapidkoi for Android

Rapidkoi's shell on Android, in Kotlin with Jetpack Compose: the sidebar,
the page, the address bar and the menu, as designed on the canvas "Rapidkoi
for Android". Core isn't linked yet, so no app runs: the shell works on a
stand-in state (PRP-079).

## Building

You need JDK 17 and the Android SDK with platform 35 and its build-tools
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
./gradlew test                  # the shell's state and its rules, no device
./gradlew assembleDebug         # app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## A release for Google Play

Play takes an app bundle signed with your upload key. Make the key once,
outside this repository (it asks for its passwords; keep them, and the
file, safe: a lost upload key has to be reset through Play):

```bash
mkdir -p ~/.rapidkoi-keys && chmod 700 ~/.rapidkoi-keys
keytool -genkeypair -v -keystore ~/.rapidkoi-keys/upload.jks \
    -keyalg RSA -keysize 4096 -validity 10000 -alias upload
chmod 600 ~/.rapidkoi-keys/upload.jks
```

Then build, with the key's place and passwords in the environment, never in
a file here (`read -s` keeps them off the screen and out of your history):

```bash
export RAPIDKOI_KEYSTORE=~/.rapidkoi-keys/upload.jks RAPIDKOI_KEY_ALIAS=upload
read -s -p "Keystore password: " RAPIDKOI_KEYSTORE_PASSWORD; echo; export RAPIDKOI_KEYSTORE_PASSWORD
read -s -p "Key password: " RAPIDKOI_KEY_PASSWORD; echo; export RAPIDKOI_KEY_PASSWORD
./gradlew --no-daemon bundleRelease
# app/build/outputs/bundle/release/app-release.aab
```

Without the four variables, `bundleRelease` builds an unsigned bundle.

## Layout

- `app/src/main/java/app/rapidkoi/ShellState.kt`: the state, its messages
  and `update`, with the show-and-hide rule. No Android imports.
- `Shell.kt`: the screens, drawn from the state. `Theme.kt`: Rapidkoi's
  colours and sizes. `MainActivity.kt`: wiring.
- `app/src/main/res/drawable/`: the desktop's icons as vector drawables.
