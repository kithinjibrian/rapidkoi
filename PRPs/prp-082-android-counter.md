## FEATURE: Rapidkoi for Android runs its first app: the Counter pin opens the counter, built into the APK, and it counts when tapped

**Status:** approved 2026-12-02. Asked for by the owner (2026-12-02): run the counter on the 32-bit phone (Samsung SM-A032F, `armeabi-v7a`). Builds on PRP-079 (the shell), PRP-080 and PRP-081 (the bridge into core). Unblocked by lughac 0.18.30's `Held<T>` (DECISION-112), 0.18.32's scopes C opens and 0.18.33's actors built inside (DECISION-113). Revised 2026-12-02 to that design: an actor per app in a scope per tab.

## OBJECTIVE
On the phone, the person taps the **Counter** pin in the sidebar. Its tab opens and shows the counter, drawn with Compose from the screen core read:

```
Counter
Count: 0
[ Add ]  [ Reset ]  [ Notify me ]
[ Your name          ]
Hello, !
Not signed in
```

Tapping **Add** makes it `Count: 1`, then `Count: 2`. **Reset** goes back to 0 and is disabled at 0. Typing a name changes the greeting to `Hello, Ada!`. Switching tabs and back keeps the count; closing the tab ends the app, and opening the pin again starts it at 0. If the app can't start or stops (a trap, a limit hit), its page shows the reason as a sentence from core, and the rest of the shell runs on.

The counter's asks aren't answered yet: **Notify me** does nothing, there's no count widget, and it stays "Not signed in" (the identity ask goes unanswered).

## CONTEXT
- **Checked 2026-12-02:**
  - lughac 0.18.30: an export can return `Held<T>` and take it back (`LughaHeld`, a `Long` in Kotlin), released with `Core.releaseHeld`. Its tests run it on 32-bit ARM, through JNI and on Android.
  - Earlier on 2026-12-02, wasmtime 49.0.3's C API was built for `armv7-linux-androideabi` with cargo and the NDK (1 min 49 s, a 15 MB unstripped `libwasmtime.so`), and a lugha-wasmtime probe ran on the phone (Pulley, wasmtime's interpreter, since 32-bit ARM has no compiler).
- **Core already does the work:**
  - `guest.guest`: `open(engine, module)`, `Guest.handle(state, event)`, `Guest.view(state)`, `Guest.close()`, `reason(e)`, every call under core's fuel and size limits.
  - `guest.contract`: `read_update(bytes)` checks what `handle` returns.
  - `guest.tree`: `read_tree(bytes)` checks a view into `Described { root: Node, title }`.
  - `guest.events`: `event_for(…)` builds a press's or a change's event.
  - `guest.placeholders`: `fill(node, first, last, offsets, now)` turns text parts into words.
  - `bundles.bundle`: `read(bytes)` opens a `.rkb`.
- **What must not come in:** `bundles.loader` imports `std.http` and `bundles.signing` imports `std.crypto`. Either one needs OpenSSL, which isn't built for Android. The bridge reads the built-in bundle without them: it ships inside the APK unsigned, as the desktop's built-ins ship inside `./main`.
- **The counter:** `../rapidkoi-rust/examples/counter` at `v0.5.0-pre.10`, contract 11. It uses a column, rows, texts (one of parts: `first_name()`), buttons (`primary`, `on_press_if`), a typing box with a placeholder, `.title()`, `.dim()`, spacing, `screen_title`, and asks for its identity, a widget and a notification.
- **Changes:**
  - `platforms/android/bridge/src/` (`lib.la` plus new modules) and its tests.
  - Core: `guest.guest`'s `compile` becomes `public`.
  - `platforms/android/app/` (`ShellState.kt`, `Shell.kt`, `MainActivity.kt`, a new `Screen.kt`, `build.gradle.kts`, and the counter in `assets/apps/`) and its tests.
  - A new `platforms/android/wasmtime.sh` and `scripts/counter-android.sh`.
  - `platforms/android/README.md`, CHANGELOG, DECISIONS.md.
- **Decisions:**
  - DECISION-112: resolved by lughac 0.18.30; DECISION-113: resolved by 0.18.32 and 0.18.33.
  - The owner's choices on 2026-12-02, each a new resolved entry:
    - the counter is built into the APK;
    - the screen crosses as a checked tree in JSON;
    - wasmtime is built once by a script.
  - DECISION-105: the bridge lives in `platforms/android/bridge/`.
  - No open decision applies.

## REQUIREMENTS

### Must Do
**The bridge** (Lugha, `platforms/android/bridge/src/`)
- **`Page`** (`page.la`): one open app, either running (its guest, its state's bytes, and the last screen read) or stopped (core's sentence for why).
- **`App`** (`app.la`): an actor that keeps one app's page. Its constructor opens the page inside the actor's task (lughac 0.18.33), so the guest never crosses threads; each press or change makes the next page there.
- **The exports** (`lib.la`); Kotlin holds the actor as `Held<App>` (a `Long`) and passes the scope it opened:
  - `open_app(s: Scope, fs: Fs, path: string): Held<App>`: starts the app's actor in `s`. It reads the `.rkb` at `path` (Kotlin copies it out of the APK first), refuses one whose contract isn't 11, compiles and opens the guest, sends `Init` and `Opened`, and reads the first view.
  - `press(a: Held<App>, id: i64)`: sends the press message of the pressable box numbered `id` in the last screen.
  - `change(a: Held<App>, id: i64, text: string)`: sends the typing box `id`'s change with `text`.
  - `screen(clock: Clock, a: Held<App>): string`: the page as JSON (below). Parts are filled with no name and in UTC, at `clock`'s time.
  - `close_app(a: Held<App>)`: closes the guest and stops the actor, when its tab closes. Kotlin then releases the handle and closes the scope.
- **Stopping:** every failure from core becomes a stopped page with `reason(e)`'s sentence. That covers a file that can't be read, a bundle that isn't one, another contract, a compile error, a trap, a limit hit, and a view or update that fails its checks. A press or change on a stopped page, or with an `id` the last screen doesn't have, gives back the same page. A stopped page closes its guest.
- **The update's asks, links and timers** are read (as `read_update` checks them) and dropped.
- **The JSON,** written with `std.json` from the checked tree, so Kotlin never sees the guest's bytes:
  - `{"title": …, "root": node}`, or `{"stopped": "<sentence>"}`.
  - A box is `{"k": "box", "axis": …, "gap": …?, "padding": [v, h]?, "align": …?, "background": …?, "corner": …?, "role": …?, "disabled": true?, "press": id?, "color"/"size"/"weight": …?, "kids": [...]}`. `press` appears only when it can be pressed: `on_press_if(false, …)` gives none and `disabled`, drawn faded.
  - A text is `{"k": "text", "text": …, "color"/"size"/"weight": …?}`.
  - A measure is one of Rapidkoi's names or pixels; a colour is a name or `#rrggbbaa`. The SDK's buttons are boxes with these, so Android draws them as the desktop does, with no button of its own.
  - A typing box is `{"k": "field", "id": n, "value": …, "placeholder": …}`.
  - Anything else is `{"k": "none"}`, drawn as nothing.
  - Ids number the pressable boxes and typing boxes in reading order. The bridge maps an id back to its message through the page's last screen.
  - Look fields the counter doesn't use (borders, pictures, gradients) are left out. Kotlin maps the names to Rapidkoi's own theme (`Theme.kt`), as the desktop's `ui/paint.la` does.

**Kotlin** (`platforms/android/app/`)
- **The pin:** the stand-in **Counter** pin (`counter.dafifi.net`) opens a tab that runs `assets/apps/counter.rkb`. Any other host's page stays empty, as now.
- **State:**
  - `ShellState` stays pure, with no Android imports.
  - Each tab gains its screen: none, a parsed screen, or a stopped sentence.
  - A new message: `Shown(tab, screen)`, where a screen is drawn or stopped with its sentence.
  - Tapping a button and typing send `Press(tab, id)` and `Change(tab, id, text)`.
  - `update` returns the state. `MainActivity` turns `Press` and `Change` into bridge calls.
- **The calls** (`Apps.kt`, a ViewModel, so a rotation keeps the apps):
  - After each `update`, `sync(state)` starts a counter tab's app (`openScope`, `open_app`), stops a closed tab's (`close_app`, `releaseHeld`, `closeScope`), and sends again the screen of a tab without one (the activity was remade).
  - Every bridge call runs in order on one background thread, never Android's main thread; after each, `screen` is read and `Shown` posted.
  - A panic, a library that didn't load, or JSON that won't read stops that tab's app; its page says "This app crashed" (core's words for a trap) and the log says why. It isn't started again until the tab closes.
- **The screen** (`Screen.kt`): parses the JSON with `org.json` and draws it with Compose:
  - columns and rows with the gap's spacing token;
  - texts at the token's size, and dim in the theme's dim colour;
  - boxes with their background, corner and padding, pressable with `press`, faded when `disabled`;
  - a text field with its placeholder.
  - A stopped page shows its sentence, centred, in Rapidkoi's text style.
- **Copying the counter out:** at the first open, the counter's asset is copied to `cacheDir/apps/counter.rkb`, and that path goes to `open_app`.

**wasmtime and the counter in the build**
- **`platforms/android/wasmtime.sh`:**
  - Clones wasmtime at `v49.0.3` into `~/.cache/rapidkoi/wasmtime-49.0.3/src`.
  - Builds its C API (`crates/c-api`, release) for `armv7-linux-androideabi` and `aarch64-linux-android` with the NDK r29's clang (API 29), and strips each library.
  - Puts each in `~/.cache/rapidkoi/wasmtime-49.0.3/<abi>/libwasmtime.so`.
  - Run once. It skips an ABI whose library is already there.
- **Gradle:**
  - Sets `LUGHA_LIBS_ARMV7_LINUX_ANDROIDEABI` and `LUGHA_LIBS_AARCH64_LINUX_ANDROID` for lughac's build of the bridge, and packs each `libwasmtime.so` into `jniLibs/<abi>/`.
  - When a library is missing it stops with "wasmtime for <abi> isn't built: run platforms/android/wasmtime.sh". Nothing built is committed.
- **`scripts/counter-android.sh`:** builds the counter from `../rapidkoi-rust` at the pinned tag and packs it unsigned with `./rapidkoi-tools pack` into `platforms/android/app/src/main/assets/apps/counter.rkb`. The `.rkb` is committed, as the desktop's built-ins are, so building the APK never needs cargo for it.

### Must NOT Do
- **Answer asks** (identity, widgets, notifications, storage), follow links, or run timers. Each is a later PRP, after the desktop's answers move into core.
- **Import `bundles.loader`, `bundles.signing` or anything reaching `std.http`, `std.tls` or `std.crypto`** in the bridge. They need OpenSSL for Android, a PRP of its own.
- **Fetch apps** from addresses, or open any `.rkb` but the built-in counter.
- **Keep the count** after the tab closes or the app ends. Saving states comes with storage on Android.
- **Give Kotlin the guest's bytes,** or a handle to anything but an app's actor and its scope.
- **Draw what the counter doesn't use.** Anything else is drawn as nothing until a PRP needs it.
- **Add copy** beyond the counter's own and core's sentences.

## DESIGN
- **One bridge call at a time per app:** calls are queued on one thread, so an app's steps are in order and a press never races a change. The guest's store is used by one call at a time, as on the desktop.
- **An actor per app, in a scope per tab** (revised for review, replacing a new `Held<Page>` per step, which DECISION-113 ruled out: a guest isn't sendable): the actor keeps the page and the guest on its own task. Each tab opening its own scope means one app's panic ends only that tab; closing the scope waits for the actor and answers its failure, which is logged. The guest is closed once, explicitly: when a step stops the page, or by `close_app`.
- **The shell hides when the finger lifts** (revised for review, PRP-079 hid it on the press): the page then stays in one place in Compose's tree, so a press on an app's button lands and a typing box keeps its focus as the shell goes.
- **Security:**
  - The guest gets no host functions: core links none.
  - Core's limits (fuel, memory, tree size and depth, text length) apply as on the desktop.
  - The only path `open_app` reads is the one Kotlin made inside its own `cacheDir`.
  - Texts reach Kotlin through `std.json`'s escaping.
  - No new permission is asked of Android.
- **New dependencies:**
  - wasmtime 49.0.3's C library in the APK (Apache-2.0, as on the desktop). About 10 MB per ABI stripped, which is why it's built and not committed.
  - `org.json:json` for the JVM unit tests only. Android has `org.json` built in, but its JVM stand-in throws.
- **File sizes:** `Shell.kt` is at 421 lines, so the screen goes in `Screen.kt`. The bridge's JSON writer and its paging are their own modules.

## TESTS
- [ ] **Bridge, headless** (`lughac test platforms/android/bridge/test/`), with testkit's `counting()` packed into a bundle in the test's folder:
  - `open_app` gives a running page whose screen has the count.
  - Pressing its button's id twice shows 2.
  - A change with text reaches the app.
  - An unknown id gives the same screen.
  - The actor keeps the count between calls (`test/app.la`), and one that can't start shows why.
- [ ] **Bridge errors:** each gives a stopped page with core's sentence:
  - a missing file;
  - bytes that aren't a bundle;
  - a bundle of contract 10;
  - a module that traps in `handle`;
  - one that runs out of fuel.
- [ ] **The JSON:** texts with quotes and newlines escape. A disabled button has no `press`. Parts are filled. An unsupported node is `none`. Ids follow reading order.
- [ ] **Kotlin** (`./gradlew test`):
  - `Shown` sets a tab's screen, drawn or stopped.
  - Closing a tab drops it.
  - `Press` and `Change` leave the state as it was.
  - Parsing the counter's JSON gives its column, texts, three buttons (Reset disabled) and the field.
  - Parsing `{"stopped": …}` gives the sentence.
- [ ] **The build:** `./build.sh debug` builds both ABIs with wasmtime after `wasmtime.sh`. Without it, Gradle stops with the sentence naming the script.

## ACCEPTANCE
- [ ] `./scripts/check.sh` passes, with the bridge's tests and `(cd platforms/android && ./gradlew --no-daemon test)`.
- [ ] `lughac fmt --check` is clean on the bridge, and every file is at or under 500 lines.
- [ ] DECISIONS.md: DECISION-112 is resolved, and the three choices are recorded.
- [ ] For the owner, by eye on the phone:
  - Tap **Counter**: the counter shows.
  - **Add** counts and **Reset** clears; **Reset** is greyed at 0.
  - Typing a name changes the greeting.
  - Switch tabs and back: the count stays.
  - Close the tab and reopen: back to 0.
  - The shell never freezes while the app works.
