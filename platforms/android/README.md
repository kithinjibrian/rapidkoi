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

## Layout

- `app/src/main/java/app/rapidkoi/ShellState.kt`: the state, its messages
  and `update`, with the show-and-hide rule. No Android imports.
- `Shell.kt`: the screens, drawn from the state. `Theme.kt`: Rapidkoi's
  colours and sizes. `MainActivity.kt`: wiring.
- `app/src/main/res/drawable/`: the desktop's icons as vector drawables.
