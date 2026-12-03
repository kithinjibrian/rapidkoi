## FEATURE: Rapidkoi for Android keeps your apps and your pins

**Status:** approved 2026-12-03. Asked for by the owner (2026-12-03): "Your apps and pins", after PRP-085; All apps' list is PRP-087 ("Next PRP"); pinning is a long-press in the sidebar. Builds on PRP-083 (apps open from their address, the trust actor) and PRP-084 (the data folder).

## OBJECTIVE
On the phone, the sidebar's pins are yours, not a stand-in. You pin an open app by long-pressing its circle in the sidebar and choosing Pin; you unpin by long-pressing a pin and choosing Unpin. Your pins are there after Rapidkoi restarts, in the order you pinned them.

Every app you open is kept in your apps, as on the desktop (DECISION-094), so All apps can list it when it comes to the phone (PRP-087).

The phone writes the desktop's `pins` and `apps` files, in the desktop's format, so the files mean the same thing on both.

## CONTEXT
- **Checked 2026-12-03:**
  - The desktop's pins file is `packages/shell/src/data/pinfiles.la` (64 lines): `pins_file`, `read_pins`, at most 256 pins, each with a name, a path, an optional icon and an optional first key. Its `Pin` is in `window/tabs.la`.
  - The desktop's apps file is `packages/shell/src/data/yourappsfile.la` (119 lines). It borrows `MAX_ADDRESS`, `LAST_SEEN` and `named` from `data/recentfile.la`. Its rules are in `window/yourapps.la` (171 lines): `App`, `Apps`, `opened`, `forgotten`, `listed`, `same`, `newest` (at most 500 apps). `seeded` and `app_of` use the window's `Recent` and `AppPage`.
  - Both files are read with core's `recall` and written with core's `save` (`data/restoring.la`, `data/saving.la`). Their parts, `PINS` and `APPS`, are already in `core.data.parts`.
  - On a first run the desktop pins Settings (`restoring.la`). The phone doesn't run Rapidkoi's own apps yet.
  - The phone's state (`ShellState.kt`) has stand-in pins: name, host and colour, Notes and Counter. Tabs are by host. The sidebar draws a circle with a colour and a first letter, no icon.
  - The bridge keeps trust in one actor for the library (`trust.la`): read at start, written after each change, so two tabs never write a file at once. It opens an app as core's `Loaded`, with its name, icon, manifest (its primary colour) and trust (its host and first key).
  - Only numbers, `bool`, strings and handles cross JNI, so a list goes to Kotlin as JSON, as screens do.
  - On the desktop, the dock's right-click menu says "Pin" and "Unpin" (`ui/sidebar.la`).
- **Changes:**
  - `packages/core/src/data/pinsfile.la` (new): `Pin`, `pins_file`, `read_pins`, `MAX_PINS`, `MAX_PINS_FILE`, moved from the shell unchanged. (Not `pins` or `pinned`: the shell has a `window.pins` module and a `pinned` function, E0314.)
  - `packages/core/src/data/appslist.la` (new): `App`, `Apps`, `no_apps`, `listable`, `opened`, `forgotten`, `listed`, `same`, `apps_file`, `read_apps`, `MAX_APPS_FILE`, moved from the shell unchanged (not `yourapps`: the shell keeps `window.yourapps`, E0314).
  - `core.data.remembered` takes `MAX_ADDRESS`, `LAST_SEEN` and `named` from the shell's `recentfile.la`, which the shell's files then import.
  - The shell: `pinfiles.la` and `yourappsfile.la` go. `window/yourapps.la` keeps `seeded` and `app_of`. Importers move to core's modules. Tests move with the code they test: core's `test/pinsfile.la` and `test/appslist.la`.
  - `platforms/android/bridge/src/`: a new `yours.la` (the actor), `lib.la`, `app.la`; tests.
  - `platforms/android/app/`: `ShellState.kt`, `Shell.kt`, `MainActivity.kt`, `Apps.kt`; their tests.
  - CHANGELOG, `platforms/android/README.md`.
- **Decisions:** DECISION-094 (your apps), DECISION-064 (an app is its host and first key), DECISION-105. No open decision applies.

## REQUIREMENTS

### Must Do
**Core** (`core.data.pins`, `core.data.yourapps`: moved, unchanged in behaviour)
- Every item the shell or the bridge uses is `public`, with a doc comment. The files' formats don't change.

**The shell**
- Behaves exactly as before: the same files read and written, and Settings pinned on a first run.

**The bridge**
- **One actor, `Yours`**, started once at start in a scope Kotlin opens (as trust is). It reads the pins and apps files from the data folder. A missing file is empty; a broken one is set aside (core's `recall`) and starts empty. After each change it writes the file that changed. A failed write is dropped; the next change writes the whole file again.
- **Opened apps:** when an app opens, it's recorded in your apps (`opened`) with its path, first key, host, name, icon, colour and the time, and the apps file is written.
- **Exports:**
  - `pins(): string`: your pins as JSON, in order, each with its name, its host and its colour (`#rrggbb`, from your apps; empty when it has none).
  - `pin(a: Held<App>)`: pins the running app, with its name, path, icon and first key. A pinned app isn't pinned twice. Past 256 pins, nothing changes.
  - `unpin(host: string)`: removes the pin at that host.
- No pins on a first run: Settings doesn't run on the phone yet.

**Kotlin**
- The stand-in pins go. At start, and after each pin or unpin, the state's pins come from `Core.pins()`.
- A pin with no colour takes the next of the sidebar's colours, as an unpinned tab does.
- **Long-press** an app's circle in the sidebar:
  - an open app that isn't pinned: a menu with "Pin";
  - a pin: a menu with "Unpin".
  - The empty tab's circle has no menu.
- Pinning an app keeps its tab open; its circle moves above the line.

### Must NOT Do
- **All apps:** listing your apps, opening one from the list, and Forget are PRP-087.
- **Change a file's format, a limit, or the desktop's behaviour.**
- **Icons in the sidebar:** the phone draws a colour and a letter. The icon is kept in the files, for All apps.
- **Reorder pins, or pin from the address bar.**
- **Add copy** beyond "Pin" and "Unpin".

## DESIGN
- **One actor for the library:** tabs open apps on their own threads, and a pin comes from the main thread. One actor keeps the two files' writes in order, as trust's actor does.
- **Pins by host on the phone:** the phone opens only `rapidkoi://host`, one app per host (DECISION-064), so Kotlin names a pin by host. The file keeps the path and first key, as the desktop's does.
- **Pinning from a running app:** only an open app can be pinned, since the name, icon and first key come from what core opened. A pin holds no screen or state.
- **Security:** no host function reaches a guest. The files are read as hostile, by the desktop's readers, unchanged. Kotlin gets names, hosts and colours, never icons, keys or paths.

## TESTS
- [ ] Core `test/pinsfile.la` and `test/appslist.la`: the shell's tests for these files and rules, moved.
- [ ] The shell's remaining tests pass unchanged.
- [ ] Bridge `test/yours.la`:
  - no files: no pins, no apps;
  - pin then read: the pin comes back, and after a restart (a new actor on the same folder);
  - pinning twice keeps one; unpin removes it;
  - an opened app is in the apps file with its host and times, and opening it again keeps its first time;
  - a broken pins file is set aside and starts empty;
  - `pins()`'s JSON gives the colour from your apps, or empty.
- [ ] Kotlin `ShellStateTest` and `PinsTest` (core's JSON): pins from core replace the state's; a pinned tab is drawn above the line; long-press menus (pin, unpin, none for the empty tab).

## ACCEPTANCE
- [ ] `./scripts/check.sh` passes, and the bridge's tests.
- [ ] `./platforms/android/build.sh debug` builds and installs.
- [ ] For the owner, on the phone: no pins at first. Open `notes.dafifi.net`, long-press it, Pin: it moves above the line. Restart Rapidkoi: the pin is there and opens Notes. Long-press it, Unpin: it goes.
