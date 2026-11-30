## FEATURE: Rapidkoi for Android, the shell alone: the sidebar, the page, the address bar and the menu, in Kotlin and Compose, with no core linked yet

**Status:** approved 2026-11-30. From DECISION-105 (a Lugha core under a native UI on each platform) and the owner's design on the canvas "Rapidkoi for Android" (https://claude.ai/artifact/Qp3EXyELDRhyA45dMwuAZa).

## OBJECTIVE
On an Android phone, Rapidkoi opens to its shell, drawn as on the canvas, in the dark theme:
- **The sidebar** on the left is the desktop dock: pinned apps, a line, the open apps and +, and All apps at the bottom. The app in front is ringed in the accent and has a ×.
- **The page** fills the rest. Its left corners are rounded, and it runs square to the screen's top and right edges.
- **The address bar** sits under the page: a pill-shaped address box ("Enter Address" on an empty tab; the shield, the host and ⚙ on an app), then the bell and ☰.
- **☰** opens a sheet holding Back up your words, Open App…, Settings and About Rapidkoi.
- **The shell shows and hides** on its own:
  - It's shown on an empty tab, when an app opens, and when you switch apps.
  - It hides at your first touch in an app's page, leaving a handle at the bottom that shows the app's host.
  - Tapping or swiping up the handle shows it again.
  - Back goes back in the app first, then shows the shell.

Nothing runs an app yet. `core` isn't linked, so an app's page is empty. The shell works on a stand-in state: two pinned apps (Notes and Counter, as on the canvas), the tabs you open, and the address you type. That's enough to try every control and the show-and-hide rule by hand.

## CONTEXT
- **The design:** the canvas's four screens, which are Empty tab, An app opens, In use with the shell hidden, and Menu.
  - Colours come from `packages/shell/src/ui/schemes.la`'s dark scheme: frame `#242424`, page `#161616`, edge `#3a3a3a`, text `#e8e8e8`, control `#2e2e2e`, accent `#ff7700`, the instance colours for app circles, and the rest as named there.
  - Sizes come from `tokens.la` where one applies, with a 44 dp touch target as the floor.
  - Icons are the desktop's own SVGs from `packages/shell/assets/icons/` (menu, shield-tick, settings, notification, layout-grid-circles, x), converted once to Android vector drawables.
  - The words are the desktop's own: "Enter Address", "Site information", "Site settings", "Notifications", "All apps", "New tab", "Close", and the menu's four items.
- **Creates:** `platforms/android/`, a Gradle project with one app module (`app/`) in Kotlin with Jetpack Compose, and its README. Changes CLAUDE.md (layout, commands, needs), `.gitignore` (Gradle's outputs), and the CHANGELOG.
- **Decisions:** DECISION-105 (resolved): `platforms/android/` holds the Gradle app and, later, a Lugha bridge over core. DECISION-007 (resolved by it). No open decision applies.
- **This machine has no JDK, Gradle or Android SDK** (checked 2026-11-30: only `adb`). The owner installs them: JDK 17, and the Android SDK command-line tools with platform 36 and its build-tools, or Android Studio, which brings both. The Gradle wrapper (`gradlew`) is made with the first build and committed.

## REQUIREMENTS

### Must Do
- **The project:**
  - `platforms/android/`, application id `org.rapidkoi.app` (as registered on Google Play; the Kotlin package stays `app.rapidkoi`), `minSdk` 29 (Android 10, the oldest lughac's Android target builds for), `targetSdk` and `compileSdk` 36 (Google Play's minimum).
  - One activity, edge to edge.
  - The dark theme only, from Rapidkoi's own colours. The desktop ignores the system's theme too (DECISION-031).
- **The shell's state is one Kotlin class with a pure `update`,** as the desktop's Elm architecture has it. The Compose screens only draw it and send its messages.

  `ShellState` holds:
  - the pinned apps, the open tabs and the tab in front;
  - the address being typed;
  - whether the shell is shown, and whether the menu is open.

  Its messages are: open a tab, open a pinned app, switch to a tab, close a tab, type, go, touch the page, the handle, back, open the menu, close the menu.
- **The show-and-hide rule lives in `update`:**
  - **Shown** on an empty tab, after go, opening or switching to an app, and at the handle.
  - **Hidden** when the page is touched while an app is in front, never on an empty tab.
  - **Back** closes the menu if it's open; otherwise shows the shell if it's hidden; otherwise lets Android handle it.
- **Go turns an address into a stand-in app tab:** `rapidkoi://host` or a bare host becomes a tab named by its host, its page empty. Anything else stays on the address box, unchanged. (The address's real checks come with core.)
- **Accessibility:**
  - Every control is a real button with a content description, using the desktop's words above.
  - Text and its background meet 4.5:1.
  - Touch targets are at least 44 dp.

### Must NOT Do
- **Link or build any Lugha.** There's no core, no `.so`, and no JNI yet. The bridge to core is its own PRP, after this one.
- **Fetch, save or ask for any permission.** No network, no files, and nothing the Android manifest must declare beyond the launcher activity. The stand-in state lives only while the app runs.
- **Draw anything the desktop doesn't have, or add copy.** No explanatory text, no onboarding. The handle shows only the host.
- **Run apps, show Settings, All apps or About, or open files.** Their buttons are there and do nothing yet, except Close, New tab, the pinned apps and the menu, which work on the stand-in state.

## DESIGN
- **New dependencies,** each needed to build an Android app with this UI and nothing else:
  - the Android Gradle Plugin and Kotlin, to build;
  - Jetpack Compose (by its BOM) with Material 3, only for its sheet and text field;
  - `androidx.activity:activity-compose`, for the activity and back handling;
  - JUnit 4, for the state's tests.

  All come from Google's Maven repository and Maven Central, at versions pinned in a version catalog (`gradle/libs.versions.toml`). No other library.
- **Files:**
  - `ShellState.kt`: the state, the messages and `update`; no Android imports.
  - `Theme.kt`: Rapidkoi's colours and sizes.
  - `Shell.kt`: the sidebar, page, address bar, handle and menu sheet as composables.
  - `MainActivity.kt`: wiring only.
  - Icons go in `res/drawable/` as vector drawables made from the desktop's SVGs.
- **Decisions made in discovery (mine, for review):**
  1. **Jetpack Compose,** not Android Views: it's declarative like kivuli, so `update` and the views read like the desktop's.
  2. **A stand-in state** in place of core, so the shell can be tried now. The bridge PRP replaces it with core's model.
  3. **No icon for the app's own launcher** beyond a plain Rapidkoi mark in the accent, made from the desktop's colours, until there's a real one.
  4. **The Gradle wrapper** is made by the owner's first build (`gradle wrapper`) and committed with it. I can't run Gradle here.

## TESTS
- [ ] `ShellStateTest` (JUnit, no device):
  - A new state is an empty tab with the shell shown.
  - Typing `notes.dafifi.net` and going opens a tab named `notes.dafifi.net` in front, with the shell shown.
  - Touching the page hides the shell; touching an empty tab's page doesn't.
  - The handle shows the shell.
  - Back closes an open menu first, then shows a hidden shell, then is Android's.
  - Switching apps shows the shell.
  - Closing the tab in front puts its neighbour in front, and closing the last leaves an empty tab.
  - A pinned app opens its tab, or switches to it when it's already open.
- [ ] By eye, on a phone or emulator (the owner): the four screens as on the canvas, and the show-and-hide rule.

## ACCEPTANCE
- [ ] `./gradlew test` passes, and `./gradlew assembleDebug` builds an APK, both from `platforms/android/`.
- [ ] CLAUDE.md names `platforms/android/`, its commands and what building it needs; the CHANGELOG says what's new.
- [ ] For the owner, by eye: installed with `adb install`, Rapidkoi opens as on the canvas. Type `notes.dafifi.net` and go; touch the page and the shell hides; the handle brings it back; Back does the same; ☰ opens the menu; the sidebar's pins, + and × work.
