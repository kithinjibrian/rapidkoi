## FEATURE: Rapidkoi for Android shows apps' pictures from their bundles, and apps' icons

**Status:** approved 2026-12-04; built with three changes from the plan, recorded below: an `icon:` with no icon is the app's letter, as on the desktop; Kotlin tells an SVG by its first bytes, not a flag; the picture's colour is `tint` in the JSON, since `color` is the look's text colour. Asked for by the owner (2026-12-04: "let's do pictures"), after DECISION-116 (lughac passes bytes across `--jni`), now in lughac 0.18.35. In discovery the owner chose:
- **What it covers:** the bundle's pictures, `icon:`, and apps' icons. `blob:` and http pictures get their own PRP.
- **SVG:** drawn with AndroidSVG.

## OBJECTIVE
On the phone, an app's screen shows its pictures from its bundle (`asset:NAME`): PNG, JPEG and SVG, in their box, fit as the app asks, and an SVG in its `color` when it has one. Rapidkoi's own apps show other apps' icons (`icon:`), so All apps shows each app's icon. The dock and App info show an app's icon where they now show its letter. An app with no icon keeps its letter.

A picture from a server or the app's storage stays an empty box of its size, as today.

## CONTEXT
- **Checked 2026-12-04:**
  - **On the desktop:**
    - `net/downloads.la`'s `fetch_page` checks a screen's pictures after every update. An app that isn't Rapidkoi's own and names an `icon:` stops with "Only Rapidkoi's own apps can show other apps' icons". A missing asset, or a `color` on an asset that isn't an SVG, stops the app (`check_asset`).
    - `ui/content.la`'s `shown_of` fills each picture: `icon:PLACE` is that app's icon, and `asset:NAME` is the bundle's bytes.
    - `ui/pictured.la` draws the picture. A `color` is written into the SVG's text in place of `currentColor`.
    - The dock, App info and the cards draw `face.icon`, or the app's initial when it has none (`ui/frame.la`'s `icon_of`).
  - **The bundle's rules** (`core/bundles/rules.la`): every asset is a PNG, JPEG or SVG (at most `MAX_SVG` bytes, UTF-8), and an icon is a square PNG or an SVG. Both are checked when the bundle opens, on the phone too.
  - **On the phone:**
    - `bridge/src/screens.la` writes a picture as its look and label, an empty box.
    - The dock (`Dock.kt`) and App info (`Info.kt`) draw letters.
    - Your apps (`yours.la`) and pins already hold each app's icon bytes.
  - **lughac 0.18.35:** an export returns `Option<u8[]>` as Kotlin's `ByteArray?`, a copy.
  - **AndroidSVG** (`com.caverock:androidsvg-aar` 1.4, Apache-2.0):
    - It parses an SVG from a stream and renders it to a `Picture` or a `Canvas`, at any size.
    - It is pure Java and opens no network.
    - It reads external images only through a resolver we don't set.
- **Changes:**
  - **Core:**
    - `guest/pictures.la` gains the screen's picture checks moved from the shell's `fetch_page`: `icon:` for Rapidkoi's own apps only, and `check_asset`. They keep the same sentences.
    - Tests: `test/pictures.la`.
  - **Shell:** `net/downloads.la` uses core's checks. It behaves as before.
  - **Bridge:**
    - `app.la` runs the checks after every update and stops the app with the sentence, as the desktop does. It keeps the bytes of the last screen's pictures.
    - `pictures.la` (new) decides what each picture is drawn as; `screens.la` writes its number (`"p"`) and source, or the app's `"letter"`.
    - `lib.la` gains two exports: `picture(a, n): Option<u8[]>` and `icon(y, place): Option<u8[]>`; `yours.la` finds an app's name and icon by its place.
    - The bridge's `lugha.toml` and README: lughac 0.18.35.
  - **Kotlin:**
    - `Pictures.kt` (new): decodes a picture once per screen and source, as a bitmap, or as an SVG with AndroidSVG with its colour written in.
    - `Draw.kt` draws pictures; `Dock.kt` and `Info.kt` draw icons.
    - `libs.versions.toml` and `app/build.gradle.kts` add AndroidSVG.
  - **Docs:** CHANGELOG and `platforms/android/README.md`.
- **Decisions:**
  - DECISION-116 (bytes across `--jni`, done in lughac 0.18.35).
  - DECISION-105 (Android).
  - The desktop's picture rules (contract 11).

  No open decision applies.

## REQUIREMENTS

### Must Do
**Core and the shell**
- **The screen's picture checks are core's:** the `icon:` rule and `check_asset` move from `fetch_page` into `core.guest.pictures`, with the same sentences. The desktop stops apps exactly as before.

**Bridge**
- **After every update**, the app's screen is checked as on the desktop:
  - an app that isn't Rapidkoi's own and names `icon:` stops;
  - a missing asset stops the app;
  - so does a `color` on an asset that isn't an SVG.

  A stopped app shows its sentence, as any stop does.
- **Each picture is filled as on the desktop:**
  - `asset:NAME` is the bundle's bytes.
  - `icon:PLACE` is the icon of that app in your pins or apps. When Rapidkoi holds none, it's the app's letter on a publisher colour, as the desktop draws it.
  - `blob:` and http pictures stay empty boxes.
- **The screen's JSON** gives each filled picture a number, `"p"`, in reading order, and its source, `"src"`. It writes the picture's `fit` and its colour as `tint` (`color` is the look's text colour). A source shown twice has one number.
- **`picture(a, n)`** gives the bytes of picture `n` of the last screen given, or `null` past the end.
- **`icon(y, place)`** gives the icon of the app at that place (a host) in your pins or apps. It is `null` when there's none.

**Kotlin**
- **A picture is drawn in its box** as its look sizes it, fit `contain` or `cover`.
  - An SVG is drawn at the box's size.
  - Its `color` is resolved as any colour is, and written into the SVG's text in place of `currentColor`, as on the desktop.
  - One that can't be decoded is drawn as Rapidkoi's broken-picture mark, and the app runs on.
- **A picture is asked for and decoded once per screen and source,** not on every frame. The decoding runs off the screen's thread, and the box stays empty until it's done.
- **Icons:**
  - The dock draws each app's icon in place of its letter, still in its ring.
  - App info's header draws the icon in place of the letter.
  - An app with no icon keeps its letter.

### Must NOT Do
- **`blob:` and http pictures:** their own PRP. Their downloads, caps, eviction, `on_load` and `on_fail` are in the shell and move to core first.
- **`on_load` and `on_fail` for bundle pictures:** the desktop sends neither for them.
- **Let a guest name a file or reach the network through a picture:** a picture's bytes come only from the bundle core opened and checked, or from Rapidkoi's own icons.
- **Change the contract, the bundle's rules, or how the desktop draws.**
- **Add copy.**

## DESIGN
- **Checks in one place:** the picture checks become core's, so the desktop and the phone stop an app for the same reasons, in the same words.
- **Bytes by number, not in the JSON:** the screen's JSON stays small, and Kotlin asks only for pictures it hasn't decoded. The bridge keeps the last screen's pictures, so the numbers always match the screen Kotlin has.
- **Decoding:**
  - Kotlin tells a PNG or JPEG by its first bytes; the bundle's rules allow nothing else but SVG.
  - A PNG or JPEG goes through `BitmapFactory`, with `inSampleSize` set from its header so a large picture isn't decoded at full size. The bundle's rules already cap pixels.
  - An SVG goes through AndroidSVG, rendered to the box's size in pixels.
- **New dependency:** `com.caverock:androidsvg-aar:1.4`, because Android can't draw an SVG from bytes. Compose's vector pictures are compiled into the app, and the bundles' icons and pictures are mostly SVG.
  - It is Apache-2.0, about 100 KB, pure Java, and opens no network.
  - It was last released in 2020. It is pinned, and its version is in `libs.versions.toml`.
- **Security:** this needs your review.
  - Pictures are guest-chosen bytes, parsed by AndroidSVG and `BitmapFactory`, both memory-safe Java or Android's own.
  - The SVG has already passed the bundle's rules: UTF-8, at most `MAX_SVG`.
  - No external resources are resolved: AndroidSVG gets no file resolver.
  - A guest gets nothing back: the bytes go only to Kotlin.
  - `icon:` stays Rapidkoi's own apps' alone, so no other app learns which apps you have.
  - No new host function.

## TESTS
- [ ] **Core** `test/pictures.la`:
  - `icon:` from an app that isn't Rapidkoi's own is refused with its sentence, and allowed for Rapidkoi's own;
  - a missing asset is refused;
  - a `color` on a PNG asset is refused;
  - a `color` on an SVG asset is allowed.
- [ ] **Shell:** the existing downloads tests pass unchanged.
- [ ] **Bridge:**
  - a screen with an asset picture gives `"p"` and its bytes through `picture`;
  - the same source twice has one number;
  - `picture` past the end is `None`;
  - an `icon:` in All apps gives the app's icon;
  - an app naming `icon:` stops;
  - a missing asset stops the app;
  - an app's face is found by its place, its icon first, from your pins or apps.
- [ ] **Kotlin:**
  - a picture node's `p`, `src`, `letter`, `fit` and `tint` are read from the JSON;
  - a PNG or JPEG is told from an SVG by its first bytes;
  - `currentColor` is replaced in an SVG's text;
  - bytes that can't be decoded give the broken mark.

## ACCEPTANCE
- [ ] `./scripts/check.sh` passes, and the bridge's and Kotlin's tests.
- [ ] `./platforms/android/build.sh debug` builds and installs.
- [ ] **For the owner, on the phone:**
  - Notes shows its pictures (add, search and trash), in their colours.
  - All apps shows every app's icon.
  - The dock and App info show icons; the counter, with a PNG icon, too.
- [ ] **For the owner, on the desktop:** pictures, and an app stopped for `icon:` or a missing asset, behave as before.
