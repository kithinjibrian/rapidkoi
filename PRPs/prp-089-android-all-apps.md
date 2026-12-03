## FEATURE: Rapidkoi for Android runs All apps

**Status:** approved 2026-12-03. Asked for by the owner (2026-12-03): "Run the built-in": the phone runs the desktop's All apps (`allapps.rkb`, DECISION-094), and its answers move into core so both platforms share them; "Show, do nothing": All apps' App info and Forget stay in its menu and do nothing on the phone until their own PRP. Builds on PRP-086 (your apps and pins) and PRP-087 (the phone draws contract 11). Pictures are PRP-088.

## OBJECTIVE
On the phone, the dock's All apps button opens All apps, the same app as on the desktop. It lists every app you've opened, A–Z, with search. A tap opens an app. Its menu pins or unpins an app, and the sidebar shows the change at once. Pressing the button again, or going to another tab, closes All apps and takes you back where you were, as on the desktop.

Icons are empty boxes until pictures come (PRP-088). Settings isn't listed, since the phone doesn't run it yet.

## CONTEXT
- **Checked 2026-12-03:**
  - All apps is `apps/allapps` (289 lines of Rust). Its bundle is `packages/shell/assets/apps/allapps.rkb`, written by `scripts/allapps.sh` and built into `./main` with `include_bytes` (`window/allapps.la`). It asks `apps`, `open_app`, `pin_app`, `unpin_app`, `app_info` and `forget_app`. It asks `apps` again on `on_change`, `on_resume` and when it opens.
  - Its permissions (`read_apps`, `open_apps`, `manage_pins`) are `Tier.BuiltIn`. Core's loader refuses them unless the bytes are `Origin.BuiltIn` (`bundles/loader.la`, `checked_bytes` is public).
  - The desktop answers these asks in the shell (`guest/appanswers.la`, 146 lines): `apps_of` builds `{items: [{name, place, icon, from, address, publisher, signed, pinned, opened}]}` from the window's apps and pins; `at` picks the app by its index; pin and unpin change the window's pins. It uses `place_of` and `address_shown` (`guest/home.la`) and `pins_app` (`window/pins.la`). All of these are pure and use only core's types except the `Model`.
  - The desktop opens All apps as a tab the dock doesn't draw (`ui/sidebar.la`), toggled by its button, closed when you leave it (`window/ownapps.la`: `open_all_apps`, `left_all_apps`).
  - `include_bytes` reads only inside its own package (spec, v17 milestone 128, E0447). The bridge can't read the shell's `assets/`.
  - On the phone the dock's All apps button does nothing (`Shell.kt`, `onClick = {}`). The bridge already keeps your apps and pins (`yours.la`: `apps()`, `pin`, `unpin`, `pins_json`). An app's asks other than data, `now` and fetches are dropped (`pending.la`, `kept`).
  - `Shell.kt` is 480 lines.
- **Changes:**
  - **Core:**
    - `assets/apps/` (new) holds the three built-in bundles, moved from the shell's `assets/apps/`, with `bundles/builtins.la` (new) holding them as public constants.
    - `guest/appanswers.la` (new) has the answers: the `apps` value, the app at an index, and pinning and unpinning a list of pins.
    - `place_of` and `address_shown` move to `net/whereabouts.la` (new; amended while building: `places` is a local name in the shell, E0311) from the shell's `guest/home.la`, and `pins_app` moves from `window/pins.la` to `data/pinsfile.la`.
  - **Shell:**
    - `window/allapps.la`, `window/newtab.la` and `window/settings_app.la` take their bundles from core.
    - `guest/appanswers.la` keeps only the window's part: adding Settings to the list, and the window's messages.
    - `guest/home.la` and `window/pins.la` import what moved.
  - **Scripts:** `newtab.sh`, `settings.sh` and `allapps.sh` write into `packages/core/assets/apps/`.
  - **Bridge:**
    - `opening.la` starts All apps from core's bytes as `Origin.BuiltIn`.
    - `app.la` and `pending.la`: the All apps actor answers its asks through `Yours`, and holds the address it was asked to open for Kotlin to take.
    - `lib.la`: new exports `open_all_apps`, `opening(a)` and `changed(a)`.
  - **Kotlin:**
    - `ShellState.kt`: All apps' tab, its toggle and its closing.
    - `Shell.kt` splits: the dock moves to `Dock.kt` (new), so both stay under 500 lines. Its address box shows the desktop's "Rapidkoi" chip for All apps, in place of the shield.
    - `Apps.kt`, `MainActivity.kt`.
  - **Tests and docs:** the tests of each, CHANGELOG, `platforms/android/README.md`, and CLAUDE.md's layout line (built-in apps in core).
- **Decisions:** DECISION-094 (All apps is a built-in app), DECISION-096 (modules kept for the run), DECISION-084 (Forget), DECISION-116 (pictures). No open decision applies.

## REQUIREMENTS

### Must Do
**Core**
- **Built-in bundles in one place:** `newtab.rkb`, `settings.rkb` and `allapps.rkb` move to `packages/core/assets/apps/`. They are public constants in `bundles/builtins.la`. The desktop and the phone build the same bytes in.
- **The answers, shared:**
  - `apps_answer(apps, pins)`: the `apps` value, exactly as the desktop gives it today.
  - `app_at(apps, i)`: the app at an index, or none past either end.
  - `pinned_with(pins, app)`: adds a pin at the end, never twice.
  - `unpinned(pins, app)`: removes the app's pin.
  - The list given is the one shown. The desktop adds Settings before calling them; the phone doesn't.

**Bridge**
- **Starting All apps:**
  - `open_all_apps` starts All apps from core's bytes, checked as `Origin.BuiltIn`. It gets no address, kept copy, database or fetches.
  - It isn't recorded in your apps, as on the desktop (`listable`).
- **Its asks, answered in the round** (as data calls are, PRP-084):
  - `apps` gets `apps_answer` of your apps (from `Yours`, A–Z) and your pins.
  - `pin_app` and `unpin_app` change the pins through `Yours`, so they're saved as the sidebar's are.
  - `open_app` keeps the app's address for Kotlin (`opening(a)`, taken once).
  - `app_info` and `forget_app` are dropped: they do nothing on the phone until their PRP.
  - Only the All apps actor answers these asks. Any other app's are dropped, as now.
- **Hearing changes:** `changed(a)` sends All apps `on_change`, so it asks again. Kotlin calls it when your pins change, from the sidebar or from All apps (amended while building: not when an app opens, since opening any app closes All apps).

**Kotlin**
- **The button** opens All apps in a tab of its own and brings it to the front, remembering the tab you were on. While All apps is in front, the button is ringed in the accent and another press closes it and shows that tab again.
- **The dock doesn't draw All apps' tab**, as on the desktop.
- **Leaving closes it:** switching to another tab, opening a pin, + or opening an app from its list closes All apps.
- **Opening from the list:** after each round, Kotlin takes `opening`. An address opens as a pin does: its tab if it's open, else a new one.
- **Pins:** after All apps pins or unpins, Kotlin asks for the pins again (`Msg.Pinned`), so the sidebar shows the change.

### Must NOT Do
- **App info and Forget:** they stay in All apps' menu and do nothing on the phone. They get their own PRP.
- **Settings and the new tab** on the phone: their bundles move to core here, but the phone doesn't run them.
- **Icons:** empty until PRP-088.
- **Change All apps, the contract, a permission's tier, or a check.**
- **Add copy:** the only words are All apps'.

## DESIGN
- **One answer for both platforms:** today's shell code moves to core with the `Model` taken out of it. The desktop's answers don't change, and its tests prove it.
- **The bundles in core:** core is what every platform builds on, and `include_bytes` can't leave a package. Moving all three keeps one place for Rapidkoi's own apps, not two.
- **All apps' actor is an `App` with a role:** an app opened from an address answers no built-in ask, whatever it declares. The loader refuses an outside bundle declaring one, and the bridge only answers in the actor it started from built-in bytes.
- **Compiling:** All apps compiles each time it opens, since wasmtime's handles can't leave their actor's task. The desktop keeps the module for the run (DECISION-096); if opening is slow on the phone, keeping it is a later change.
- **Security:** no new host function. The asks are contract 11's, already answered on the desktop; the phone answers them only for the built-in bytes. All apps gets names, places and the icon's name, never a path, a key or a file. This needs your review, as an answer to a guest.

## TESTS
- [ ] Core `test/appanswers.la` (moved from the shell's tests where they exist): the `apps` value for a list and pins; `app_at` inside and past both ends; pinning adds once at the end; unpinning removes only that app, with origins compared as `pins_app` does.
- [ ] Core `test/builtins.la`: each bundle loads as `Origin.BuiltIn`, and `allapps.rkb` is refused as `Origin.External`.
- [ ] Shell: the existing tests for All apps and its answers pass unchanged.
- [ ] Bridge `test/allapps.la` (new): All apps starts from core's bytes; `apps` lists what `Yours` holds; `pin_app` and `unpin_app` change the pins file; `open_app` gives the address once; `app_info` and `forget_app` change nothing; an app from an address asking `apps` gets nothing.
- [ ] Kotlin `ShellStateTest`: the button opens, toggles, and returns to the tab you were on; leaving closes it; the dock skips its tab; opening an address from it opens or switches to that app's tab.

## ACCEPTANCE
- [ ] `./scripts/check.sh` passes, and the bridge's and Kotlin's tests.
- [ ] `./scripts/allapps.sh` writes into core, and the rebuilt `./main` opens All apps as before.
- [ ] `./platforms/android/build.sh debug` builds and installs.
- [ ] For the owner, on the phone: All apps lists the apps you've opened, A–Z, and search narrows them. A tap opens an app. Pin and Unpin change the sidebar at once and survive a restart. The button toggles All apps, and leaving it closes it.
