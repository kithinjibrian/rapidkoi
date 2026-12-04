## FEATURE: Rapidkoi for Android shows pictures from servers and from an app's storage

**Status:** approved 2026-12-04. Asked for by the owner (2026-12-04): "start pictures", after PRP-088 left a server's picture and a stored one (`blob:`) as empty boxes on the phone. Builds on PRP-085 (requests sent outside the app), PRP-084 (an app's data) and PRP-088 (pictures' bytes to Kotlin).

## OBJECTIVE
On the phone, an app's pictures from its servers and from its own storage show, as on the desktop: an empty box while one comes, the picture once it has, and Rapidkoi's broken-picture mark when it can't be shown. The app hears `on_load` or `on_fail`, with the desktop's sentence. A screen naming a server the app may not reach stops the app, as on the desktop.

## CONTEXT
- **Checked 2026-12-04:**
  - The desktop's rules are the shell's `net/downloads.la` (355 lines) and `window/downloaded.la` (`Kept`: `Coming`, `Here(bytes, decoded size, last shown)`, `Gone`):
    - After each update, a page's pictures are checked. A server's must pass the app's request rules (`check_request` with `net.fetches.allowed`), or the app stops (`cant_have`). One switched off by the person only fails.
    - At most `MAX_DOWNLOADS` (6) come at once, in screen order. A server's is a plain GET with no headers, `PICTURE_TIMEOUT_MS` (30 s), at most `MAX_PICTURE` (10 MB). A `blob:` is read from the app's own database (`blob_reply`).
    - A result is checked by its header (`imagesize`): PNG or JPEG only, at most `MAX_IMAGE_PX` a side and `MAX_IMAGE_PIXELS`, and everything kept at most `MAX_DECODED` decoded (`checked`). Pictures off screen go, least recently shown first, past that (`evicted`).
    - The app is told through the picture's `on_load`, or `on_fail` with the sentence (`told`). A failed picture is tried again when the screen names it again.
    - Pure and on core's types: `Kept`, `checked`, `evicted`, `decoded`, `stamp`, `blob_reply`. On the shell's `Model`: `fetch_page`, `arrive`, `told`.
  - The bridge (`bridge/src/pictures.la`) draws a server's or a stored picture as `Waiting`, and checks only the bundle's and icons (`page.la`, `check_pictures`). An app's requests are queued (`pending.la`, `Unsent`), taken by Kotlin on its request threads (`fetch`), and their replies wait for a round. Its data calls run in the round through `Data`.
  - `bridge/src/app.la` is 469 lines.
  - Kotlin decodes any picture whose bytes core numbers (`Pictures.kt`, `decode`), at most 2048 px a side.
- **Changes:**
  - **Core:** `net/downloaded.la` (new; `downloads` would clash with the shell's module where a test imports both): `Kept` and the pure rules above, moved from the shell.
  - **Shell:** `net/downloads.la` keeps `fetch_page`, `arrive` and `told`, on core's; `window/downloaded.la` goes. The desktop doesn't change.
  - **Bridge:**
    - `downloads.la` (new): what a screen's pictures need: the downloads to start, the blobs to read, the refusal that stops the app, and what arrives, kept or failed. Pure, on core's.
    - `app.la`: the actor keeps its pictures, checks each new screen, and tells the app. A picture's download goes out as a request does: taken by Kotlin's `fetch`, its result waiting for a round. A blob is read in the round through `Data`. Sending moves to `outgoing.la` (new; `sending` is an export's name in `lib.la`), so `app.la` stays under 500 lines.
    - `pictures.la`: a picture that's here is numbered; one that failed is `Broken`.
  - **Kotlin:** `Screen.kt` reads `broken`; `Pictures.kt` draws the mark for it.
  - **Tests and docs:** each part's tests, CHANGELOG, `platforms/android/README.md`.
- **Decisions:** DECISION-116 (bytes to Kotlin). No open decision applies.

## REQUIREMENTS

### Must Do
**Core**
- `Kept`, `checked`, `evicted`, `decoded`, `stamp` and `blob_reply` move to core's `net/downloaded.la`, unchanged. The desktop's tests prove it.

**Bridge**
- **Checked with each screen:** a server's picture must pass the app's request rules, or the app stops with the desktop's sentence. The phone has no switches yet, so no host is off.
- **Downloads:** at most `MAX_DOWNLOADS` at once, in screen order. A plain GET with no headers, 30 s and 10 MB at most, sent on Kotlin's request threads (`fetch`), outside the app. It counts with the app's requests in `sending`, but not against `MAX_IN_FLIGHT`, as on the desktop.
- **Stored pictures:** a `blob:` is read from the app's own database in the round. An app with no database gets "This app keeps no files here".
- **Arriving:** a result is checked as on the desktop (`checked`). Dropped if the screen no longer names it or the app stopped. Otherwise kept, or failed with the sentence, and the app is told (`on_load`, `on_fail`). Off-screen pictures are evicted past `MAX_DECODED`.
- **Drawn:** a picture that's here is numbered with its bytes, as a bundle's is; one coming waits; one failed is `Broken`.

**Kotlin**
- A `broken` picture draws Rapidkoi's broken-picture mark, as one that can't be decoded does.

### Must NOT Do
- **Change the desktop's behaviour, the contract, or a cap.**
- **Send headers, cookies or the person's anything** with a picture's GET.
- **Decode in core:** core checks headers only; Kotlin decodes, off the screen's thread, as now.
- **Switches for hosts:** the phone has no people file yet.
- **Add copy:** the sentences are the desktop's.

## DESIGN
- **One set of rules:** the pure picture rules move to core, as recent places did (PRP-091). The bridge's `downloads.la` does what the shell's `fetch_page` and `arrive` do, on the actor's state instead of the `Model`.
- **Through the request path:** a picture's download is an `Outgoing` with its source instead of a `msg`. Kotlin's `fetch` loop sends it unchanged. Its result goes to the picture's arrival, not to the app's answers.
- **Security:** no new host function, and nothing new reaches the app: `on_load` and `on_fail` are contract 11's. A picture reaches only a server the app may already reach, GET only, no headers, capped in time and size, and checked by its header before Kotlin decodes it. Bytes from a server are hostile: `imagesize` reads only their header, and Kotlin's decoder samples them down. This needs your review, as fetching for a guest.

## TESTS
- [x] Core `test/downloaded.la` (moved from the shell's where they exist): `checked` for PNG, JPEG, WebP, other bytes, a non-200, too large, too many pixels, over `MAX_DECODED`; `evicted` drops off-screen pictures oldest first; `blob_reply` for a blob, a missing one, and one over 10 MB.
- [x] Shell: the existing picture tests pass unchanged.
- [x] Bridge `test/downloads.la` (new): a screen's server pictures become at most 6 downloads, in order; one from a server the app may not reach stops it; a blob is read in the round, or refused without a database; a result arriving is kept and the app hears `on_load`; a bad one fails with the sentence and `on_fail`; one no longer on screen is dropped; a kept picture is numbered and a failed one broken; a failed one is tried again when named again.
- [x] Bridge `test/app.la`: a picture from a local test server shows after `fetch` and a round.
- [x] Kotlin `PicturesTest`: a `broken` picture reads as broken.

## ACCEPTANCE
- [ ] `./scripts/check.sh` passes, and the bridge's and Kotlin's tests.
- [ ] `./platforms/android/build.sh debug` builds and installs.
- [ ] For the owner, on the phone: Notes' attached pictures are stored ones (`blob:`), but its note can't be seen at phone width until DECISION-117; no published app shows a server's picture yet. So the phone check is a stand-in app served from this computer (`./rapidkoi-tools serve`, over `adb reverse`), showing one server picture, one stored picture and one broken address: the first two draw after a moment, the third shows the broken mark.
