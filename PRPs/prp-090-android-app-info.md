## FEATURE: Rapidkoi for Android shows App info and forgets apps

**Status:** proposed 2026-12-04. Asked for by the owner (2026-12-04): "What the phone has": App info shows the desktop's left column and App data, while Account and App settings wait until the phone has identity and people; "In All apps' place", as on the desktop. Builds on PRP-089 (All apps on the phone), where App info and Forget did nothing. Pictures are still PRP-088, waiting on lughac (0.18.34 passes no bytes across `--jni`).

## OBJECTIVE
On the phone, All apps' App info opens Rapidkoi's App info for that app, in All apps' place. It shows the app's letter, name and version, its description, **Open** and **Pin to dock** (or **Unpin from dock**), and these sections:
- **Publisher:** Signed, Publisher, Known, Version and Updates, in the shield's words;
- **Used:** First opened and Last opened;
- **App data:** its size.

**Forget this app…** asks the desktop's question, "Forget Notes?", with its sentence. Forget closes the app's tabs, then removes its pin, its data, its kept copy and its place in your apps. App info then closes, back to the list. All apps' own **Forget this app…** opens App info with the question already showing.

Back closes the question, then App info. Leaving All apps closes App info with it.

## CONTEXT
- **Checked 2026-12-04:**
  - **The desktop's App info** is `window/appinfo.la` (304 lines) and `ui/appinfo.la` (262).
    - It reads its facts in a task without starting the app (`read_facts`): the manifest and trust checked as opening would check them (a signed app's kept copy, a local file, or Settings' bundle), the kept copy's facts (`Cached`, in `window/tabs.la`), and the database's size.
    - Its Publisher rows come from the shield's facts (`ui/shield.la`, 348 lines): `facts`, `signature_label`, `known_since`, `checked_words` and `date`, all pure, beside the shield's drawing. The size's words are `ui/settings.la`'s `size`.
  - **The desktop's Forget** (`forget_info`) does several things:
    - closes the app's tabs;
    - removes its kept copy (`core.data.kept.remove`) and its database (`core.data.databases.clear`), with a notice when either fails (`data_not_removed`);
    - removes its saved states, its account and settings, and its next key's generation (people);
    - removes its pin, places, notifications, widgets and its place in your apps.

    The phone keeps none of the saved states, people, places, notifications or widgets yet.
  - **The words:** "Forget {name}?" and "Its windows, pin, data and settings here will be removed. Next time you open it, it won't know you." (`ui/settings.la`).
  - **On the phone:**
    - All apps' `app_info` and `forget_app` asks are dropped (`pending.la`).
    - `Data` opens a database for each call, so clearing it there runs between calls.
    - A tab's app ends on its own thread, so a queued round could call `Data` after a Forget unless Forget waits for it.
    - The phone has no notices.
- **Changes:**
  - **Core** (new, moved from the shell):
    - `data/appfacts.la`: `Facts`, `Cached` and `read_facts`, Settings' bytes taken from `bundles/builtins`;
    - `trust/shieldfacts.la`: the shield's facts and their words, and `size`'s words;
    - `data/forgetting.la`: removing an app's database and kept copy, with the sentence for what couldn't be removed.
  - **Shell:**
    - `window/appinfo.la`, `window/tabs.la`, `ui/shield.la`, `ui/settings.la` and `ui/appinfo.la` use core's.
    - Their tests move with them where the code moved.
  - **Bridge:**
    - `pending.la` and `app.la`: All apps' `app_info` and `forget_app` give Kotlin the app's address and whether to ask Forget at once.
    - `yours.la`: App info's facts as JSON, and Forget's part in your apps and pins.
    - `lib.la`: new exports `asked_info(a)`, `app_info(…)` and `forget(…)`.
  - **Kotlin:**
    - `ShellState.kt`: App info's state and messages.
    - `Info.kt` (new): App info's screen and Forget's question.
    - `Apps.kt`: reading the facts off the screen's thread, and Forget after the app's tabs have ended.
    - `MainActivity.kt`, `strings.xml` (the desktop's words).
  - **Docs:** CHANGELOG, `platforms/android/README.md`.
- **Decisions:** DECISION-084 (what Forget removes), DECISION-094 (All apps), the native-screens rule (screens that grant or verify stay Rapidkoi's own). No open decision applies.

## REQUIREMENTS

### Must Do
**Core**
- **App info's facts, shared:** `read_facts` moves to core unchanged in what it reads and how it checks, without starting or fetching anything and without recording trust. `Cached` moves with it.
- **The shield's facts and words, shared:** signature, publisher, known since, version, updates, the date and the size, in the desktop's words. The desktop's shield, ⚙ and App info look the same as before.
- **Forget's files:** `forget_files(store, database, kept)` removes the database and the kept copy. It returns the sentence when either couldn't be removed, the database's reason first, as `forget_info` does now.

**Bridge**
- **All apps' asks:**
  - `app_info` keeps the app's address for Kotlin.
  - `forget_app` keeps it with Forget's question asked. Rapidkoi's own apps are never forgotten, as on the desktop.
  - Both are taken once, like `opening`.
- **`app_info(…)`** reads an app's facts for its address. It blocks on the disk, so Kotlin runs it off the screen's thread. It gives JSON: name, version, description, the Publisher rows as text, first and last opened as text, the data size as text, whether it's pinned, and whether it can be forgotten.
- **`forget(…)`**:
  - unpins the app;
  - removes it from your apps;
  - clears its database through `Data`, so no call runs at the same time;
  - removes its kept copy.

  It returns the desktop's sentence when the data couldn't be removed, or nothing. The app's trusted key stays, as on the desktop.

**Kotlin**
- **App info's screen**, in All apps' page while All apps is in front: the rows above, in Rapidkoi's theme, the desktop's words and its order. Rows wait until the facts arrive. A letter stands for the icon until pictures come.
- **Open** opens the app as All apps' Open does. **Pin to dock** and **Unpin from dock** change the pin, and the dock follows.
- **Forget:** the question shows over App info with Forget and Cancel, in the desktop's words. Forget closes the app's tabs and waits for them to end, then forgets. App info closes, and All apps hears that your apps changed.
- **When the data couldn't be removed**, the desktop's sentence shows at the bottom of the page for a few seconds.
- **Back** closes the question, then App info. Leaving All apps closes App info.

### Must NOT Do
- **Account, App settings, Widgets and the ⚙ pages** in App info: they wait for identity and people on the phone.
- **The shield's card on the phone:** its facts move to core here, but drawing the card is its own PRP.
- **Pictures:** PRP-088.
- **Change what Forget removes on the desktop**, any check, the contract, or a permission.
- **Add copy:** every word is the desktop's.

## DESIGN
- **One reading, one set of words:** what App info knows and how the shield says it are core's, so the desktop and the phone can't drift. Only titles and buttons live in each platform's strings, copied from the desktop.
- **Forget after the tabs end:** `Apps` stops the app's tabs, waits for their threads, then calls `forget` on the library's thread. A round queued meanwhile finds its app gone.
- **No generation:** the phone has no identity, so an app was never given a key, and the next open is someone new already (DECISION-084).
- **Security:** no new host function. All apps gets no more than before: it names an app by its index, and Rapidkoi decides everything else. App info's facts never reach a guest. Forget removes files only under the data folder, named by core's own naming (`kept_for`, the database's name), never by anything an app sent. This needs your review, as it deletes files.

## TESTS
- [ ] Core `test/appfacts.la`, `test/shieldfacts.la`, `test/forgetting.la`: moved from the shell's tests where they exist. Plus: a kept copy's facts read without recording trust; each signature's words; Forget removing both, and the sentence when each can't be removed.
- [ ] Shell: App info's, the shield's and the ⚙'s existing tests pass unchanged.
- [ ] Bridge:
  - All apps' App info and Forget give the address once, Forget marked;
  - Rapidkoi's own apps aren't forgotten;
  - `app_info` for a kept app gives its rows;
  - `forget` removes the database, the kept copy, the pin and the app from your apps, and keeps the trusted key.
- [ ] Kotlin:
  - App info opens over All apps and closes with Back, after the question;
  - leaving All apps closes it;
  - Forget's question shows, and Cancel keeps the app;
  - Forget closes the app's tabs and App info;
  - the facts JSON is read back.

## ACCEPTANCE
- [ ] `./scripts/check.sh` passes, and the bridge's and Kotlin's tests.
- [ ] `./platforms/android/build.sh debug` builds and installs.
- [ ] For the owner, on the phone: All apps › App info on Notes shows its facts. Pin and Unpin follow in the dock. Forget asks first; then Notes' tab closes, it leaves All apps and the dock, and opening it again starts with no notes.
- [ ] For the owner, on the desktop: App info, the shield and the ⚙ look as before.
