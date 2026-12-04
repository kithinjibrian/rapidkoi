## FEATURE: Rapidkoi for Android runs the new tab, with your recent places

**Status:** approved 2026-12-04. Asked for by the owner (2026-12-04): "start new tab", then "New tab + Recent": the phone runs the desktop's new tab (`newtab.rkb`), and keeps your recent places so its Recent fills in. Restore and Notifications stay empty, each its own PRP. Builds on PRP-089 (built-in apps from core, their asks answered in the bridge) and PRP-088 (icons).

## OBJECTIVE
On the phone, an empty tab (from + or at start) shows the new tab, the same app as on the desktop: the wordmark, the glow and Recent, the places you've been, newest first, each app once, with its icon, name and screen title. A tap opens that app, as a pin does. Your recent places stay after Rapidkoi restarts. Forgetting an app in App info removes its places.

Restore and Notifications don't show, since the phone keeps no session and no notifications yet.

## CONTEXT
- **Checked 2026-12-04:**
  - The new tab is `apps/newtab` (Rust). Its bundle is already in core (`packages/core/assets/apps/newtab.rkb`, `bundles/builtins.la`, PRP-089). On opening, resuming and `on_change` it asks `session`, `recent` and `notifications`. Its presses ask `restore_session`, `open_recent(i)`, `open_notification(i)` and `dismiss_notification(i)`. Its page has a widget slot (`Node.Slot("widgets")`).
  - The desktop keeps recent places in the shell:
    - `window/recent.la` (165 lines): `Place`, `Recent`, `record`, `forget_app`, `kept` and `matching` are pure, on core's types. `remember`, `shown`, `address_of` and `place_of` read the shell's `AppPage`.
    - `data/recentfile.la` (208 lines) reads and writes the `recent` file, on core's `remembered` and `store`. It imports only `window.recent`'s pure part.
    - `guest/home.la`: `recent_of(m)` builds `{places: [{name, place, icon, address, title?, seen, colors: {primary}}]}`, at most `MAX_PLACES`, each app once (`listed`); `recent_msg(m, i)` gives the place to open. An app's colour is its manifest's primary colour, else the theme's publisher colour picked by its first key or name (`ui/themes.la`, `publisher_colour`).
    - `window/remembering.la` records a window's place when it first runs, when its address or title changes, and when it leaves the front, unless it's the new tab or All apps, or its app's "Show in Recent" is off (`core.people`).
  - On the phone, an empty tab is a `Tab` with no host (`ShellState.kt`, `Msg.NewTab`) and shows nothing. The bridge keeps your apps and pins (`yours.la`), starts All apps from core's bytes (`opening.la`, `open_all_apps`), answers its asks in the round (`pending.la`), and has `resume(a)`, `changed(a)` and `opening(a)`. The screen JSON already carries the app's title (`screens.la`). The phone doesn't keep an app's fields, so its addresses have none.
  - The phone draws Kotlin's publisher colours (`Theme.kt`, `Colours.publishers`, from the desktop's `schemes.la`).
- **Changes:**
  - **Core:** `data/recent.la` (new) holds `window/recent.la`'s pure part, and `data/recentfile.la` moves from the shell. `guest/recentanswers.la` (new): the `recent` answer and the place at an index, from a `Recent` and a colour for an app that names none.
  - **Shell:** `window/recent.la` keeps `remember`, `shown`, `address_of` and `place_of`. `guest/home.la` calls core's answer with the theme's colour. `data/saving.la` and the imports follow.
  - **Bridge:**
    - `opening.la`: `new_tab` starts the new tab from core's bytes as `Origin.BuiltIn`.
    - `yours.la`: your recent places, read at start and saved on each change; `remember(place)`, and Forget drops the app's places.
    - `app.la` and `pending.la`: the new tab's actor answers `recent` and `open_recent` (held for Kotlin, as All apps' `open_app` is); `session` gets null and `notifications` `{unread: 0, items: []}`; `restore_session` and the notification presses are dropped.
    - `lib.la`: exports `open_new_tab`, `remember(clock, a)`, and the palette Kotlin gives at start.
  - **Kotlin:** `ShellState.kt` (an empty tab runs the new tab; leaving a tab and a title's change record its place), `Apps.kt`, `MainActivity.kt`.
  - **Tests and docs:** each part's tests, CHANGELOG, `platforms/android/README.md`.
- **Decisions:** DECISION-094 (built-in apps), DECISION-096 (modules kept for the run). DECISION-117 (responsiveness) is deferred and doesn't block this: the new tab's sections wrap. No open decision applies.

## REQUIREMENTS

### Must Do
**Core**
- **Recent places, shared:** `Place`, `Recent`, `no_recent`, `record`, `forget_app`, `kept` and `matching` move to `data/recent.la`, and the `recent` file's reading and writing to `data/recentfile.la`, unchanged. Both platforms write the same file.
- **The answer, shared:** `recent_answer(r, colour)` gives exactly today's `recent` value; `colour(place)` is the app's colour when its manifest names none. `recent_at(r, i)` gives the place at an index as listed, or none past either end.

**Bridge**
- **Starting the new tab:** `open_new_tab` starts it from core's bytes, checked as `Origin.BuiltIn`, with no address, kept copy, database or fetches. It isn't recorded in your apps or your recent places.
- **Recording a place:** `remember(clock, a)` records the app's place at the clock's time: its address (a site's link, no fields), its app's path, first key, name, icon, primary colour and screen title. Not for the new tab or All apps. Saved to the `recent` file at once.
- **Its asks, answered in the round:**
  - `recent` gets `recent_answer` of your places, with the palette's colour for an app that names none, picked as the desktop picks it (by its first key, else its name).
  - `open_recent(i)` keeps the place's address for Kotlin (`opening(a)`, taken once).
  - `session` gets null and `notifications` `{unread: 0, items: []}`, so Restore and Notifications don't show.
  - `restore_session`, `open_notification` and `dismiss_notification` are dropped.
  - Only the new tab's actor answers these. Any other app's are dropped, as now.
- **Forget** removes the app's places too, as on the desktop.
- **The palette:** Kotlin gives its publisher colours once at start.

**Kotlin**
- **An empty tab runs the new tab:** + and an empty tab at start show it. It's told `resume` each time its tab comes to the front, so Recent is fresh.
- **Places recorded** as the desktop does: when an app's tab first shows its screen, when its title changes, and when its tab leaves the front.
- **Opening from Recent:** after each round, Kotlin takes `opening`. The address opens as a pin does: its tab if it's open, else in this tab.
- **The widget slot** draws nothing: widgets on the phone come later.

### Must NOT Do
- **Restore or Notifications:** no session or notifications are kept on the phone. Each gets its own PRP.
- **Show in Recent:** the phone has no Settings, so every app's places are kept. The setting comes with Settings on the phone (DECISION-117 first).
- **Fields in addresses:** the phone doesn't keep an app's fields yet.
- **Change the new tab, the contract, a permission's tier, or a check.**
- **Add copy:** the only words are the new tab's.

## DESIGN
- **One recent list for both platforms:** today's pure shell code moves to core, the shell's `AppPage` parts stay. The desktop's answers don't change, and its tests prove it.
- **The colour:** the publisher palette is a theme's, so core takes it as a function rather than owning it. The shell passes `publisher_colour`; the bridge passes the palette Kotlin gives (`Colours.publishers`), picked the same way.
- **Recording in the bridge:** the actor already holds the app's path, name, icon, first key, manifest and screen title, so the place is built there; Kotlin only says when.
- **Security:** no new host function. The asks are contract 11's, answered on the desktop; the phone answers them only for the built-in bytes. The new tab gets names, places, icons, titles and times, never a path, a key or a file. The `recent` file is read as hostile, as on the desktop. This needs your review, as an answer to a guest.

## TESTS
- [ ] Core `test/recent.la` and `test/recentfile.la` (moved from the shell's): recording, forgetting, the file's round trip and its hostile reads.
- [ ] Core `test/recentanswers.la`: the answer for several places (each app once, newest first, at most `MAX_PLACES`, the title only when there is one), the app's own colour and the given one; `recent_at` inside and past both ends.
- [ ] Shell: the existing tests for the new tab's answers and recent places pass unchanged.
- [ ] Bridge `test/newtab.la` (new): the new tab starts from core's bytes; `recent` lists what was remembered, newest first; `open_recent` gives the address once; `session` is null and `notifications` empty; the new tab and All apps aren't remembered; Forget drops an app's places; the places survive a new `Yours` on the same folder; an app from an address asking `recent` gets nothing.
- [ ] Kotlin `ShellStateTest`: + and the first empty tab run the new tab; leaving a tab records its place; opening from Recent switches to the app's tab or opens it in this one.

## ACCEPTANCE
- [ ] `./scripts/check.sh` passes, and the bridge's and Kotlin's tests.
- [ ] `./platforms/android/build.sh debug` builds and installs.
- [ ] For the owner, on the phone: + shows the new tab. After opening Notes and Counter, Recent lists them, newest first, with their icons and titles. A tap opens the app. Recent stays after a restart. Forget in App info removes the app from Recent.
