## FEATURE: Rapidkoi for Android answers apps' `fetch` and `now` asks, with the desktop's checks

**Status:** approved 2026-12-03. Asked for by the owner (2026-12-03): "Fetches and `now`", after PRP-084. Builds on PRP-083 (apps open from their address) and PRP-084 (asks answered in rounds Kotlin drives).

## OBJECTIVE
On the phone, an app reaches the servers it declared, its own host included, and gets each answer as it does on the desktop (`on_answer` with the status, headers and body, or `on_fail` with the desktop's sentence). An app asking for the time gets it. A slow server never freezes the app's tab: the person keeps pressing and typing while a request is out, and its answer shows when it comes.

What an app may reach, and what a request may carry, are checked exactly as on the desktop, so a hostile app can't reach this phone, the local network, or a server it didn't declare.

## CONTEXT
- **Checked 2026-12-03:**
  - The desktop answers `fetch` in `packages/shell/src/net/requests.la` (220 lines): `allowed` (what a page may reach, from its trust, address and manifest, minus what the person switched off in the people file), `ask` (checked by `core.net.network.check_request`, refused past `MAX_IN_FLIGHT`, else sent in a task), `blob_body` (a blob as the body, read in the task), `send` (through `core.net.dialing.dial`: no redirects followed, `REQUEST_TIMEOUT_MS` = 30 s, `MAX_BODY_DOWN` = 8 MB) and `failure` (the sentences). Only `allowed`'s reading of the model and `ask`/`arrive`'s use of the tab are the shell's; the rest needs only core.
  - `now` is answered in `guest/effects.la`: the clock's time, UTC, rounded down to the second.
  - The desktop counts an app's requests and data calls together against `MAX_IN_FLIGHT` (4): `AppPage.in_flight`, used by `requests.la` and `queries.la`.
  - The bridge's `App` keeps data asks in `queue` and drops every other ask (`kept`). Kotlin runs each tab's calls on one thread, and queues a round (`Core.answer`) while `Core.waiting` is true (PRP-084).
  - On Android an opened app is core's `Loaded`: its `manifest` (the servers it declared) and `trust` are there. Android keeps no people file yet, so nothing can be switched off on the phone.
  - lughac: an export may name `Net` and `Clock` and is given them (milestone 300); a call from Kotlin may block, on Kotlin's thread (`open_app` already does).
- **Changes:**
  - `packages/core/src/net/requests.la` (new): the generic part of the shell's `requests.la`. Its test moves to `packages/core/test/requests.la` where it needs no window.
  - `packages/shell/src/net/requests.la` becomes `net/fetches.la` (a module can't share its last name with core's it imports, E0314): it keeps `allowed`'s reading of the model, `ask` and `arrive`, and imports the rest. Its test becomes `test/fetches.la`.
  - `platforms/android/bridge/src/`: `app.la`, `lib.la`, and a new `pending.la` (what an app waits on, split from `app.la`; `asks` is a local's name there, E0311); tests.
  - `platforms/android/app/`: `Apps.kt`.
  - CHANGELOG, `platforms/android/README.md`.
- **Decisions:** DECISION-112 and DECISION-113 (an app is an actor in a scope per tab); PRP-084's rounds. No open decision applies.

## REQUIREMENTS

### Must Do
**Core** (`core.net.requests`, moved from the shell unchanged in behaviour)
- `allowed_for(trust: Option<Trust>, path: string, declared: string[], off: string[]): Allowed`: the desktop's rule. Signed: its host and declared servers, minus `off`. Unsigned: only the `localhost` servers it declares and its own development server.
- `send(r, net, timeout_ms, max_body): Reply`, `failure(host, why, timeout_ms)`, and `blob_body`'s reading of a blob answer.
- Items the shell or bridge use are `public`, with doc comments.

**The shell**
- `allowed(m, p)` calls `allowed_for(p.trust, p.path, servers, person(...).off)`. The desktop behaves exactly as before.

**The bridge**
- **Asks:** a step keeps `fetch` and `now` asks in order with the data asks.
  - `now`: answered in the round with the time, rounded down to the second, as on the desktop.
  - `fetch`: checked at once (`check_request`, against `allowed_for` with nothing switched off). A refused one waits for the round as its refusal, with the desktop's sentence.
  - A checked one waits to be sent. Data calls and requests together are at most `MAX_IN_FLIGHT`; one past that is refused ("This app asked for too much at once").
- **Sending** (export `fetch(net: Net, clock: Clock, a: Held<App>): bool`): takes the app's next request waiting to be sent, if any. With a blob's key, the body is read through `Data`. It sends it on Kotlin's calling thread, never in the app's actor, and hands the reply back to the app, where it waits for the next round. Returns whether it sent one.
- **Counts:** `sending(a: Held<App>): i64`, how many requests wait to be sent, so Kotlin knows how many to start.
- **Rounds:** `answer` takes `clock` (for `now`). A reply that arrives is answered in the next round like any other answer.
- **A closed tab:** a reply for an app that has stopped is dropped.

**Kotlin**
- After each call on a tab, for each request waiting to be sent, `Core.fetch` runs on a thread of a pool shared by the tabs; when it returns, the tab queues a round on its own thread.
- A closed tab's requests finish and their replies are dropped; nothing waits for them.

### Must NOT Do
- **Switches off:** Android keeps no people file yet, so nothing is switched off on the phone; it comes with Settings on Android.
- **Change a check, a limit or a sentence:** the desktop's rules hold on the phone.
- **Cookies, redirects followed, or a request made by anything but an app's ask.**
- **Other asks** (identity, notifications, files, Rapidkoi's own apps' asks): later PRPs. They stay dropped.
- **Add copy** beyond the desktop's sentences.

## DESIGN
- **Sent outside the actor:** a request may take 30 seconds. The app's actor only checks and queues it; the export takes it out and sends it on a Kotlin pool thread, so presses and rounds on the tab go on meanwhile. Up to four of an app's requests are out at once, as on the desktop.
- **Answers in rounds:** a reply goes into the app's queue and is answered in the next round on the tab's thread, like a data answer. So the guest is only ever stepped by its actor, in order, and each round ends with a screen.
- **A tab closed mid-request:** the export finds the app released or stopped. Kotlin catches the panic and drops the reply, as the desktop drops a result for a closed tab.
- **Security** (for the owner's review: a host function a guest reaches on Android):
  - The request is checked by core's `check_request`, unchanged: URL characters, method, header names and values, body size, the host allowed.
  - Sent by core's `dial`: the name is looked up once, every address must be public (else refused, nothing sent), and only those addresses are connected to; TLS checked against the system's roots; no redirects followed; bounded by 30 s and 8 MB.
  - A blob body is the app's own, read through `Data` by its database's name.
  - At most `MAX_IN_FLIGHT` calls and requests per app.
  - Kotlin gets no URL, header or body: only how many requests wait, whether a round waits, and the screen.
  - `now` gives UTC rounded to the second, as on the desktop, so it says nothing about where the person is.

## TESTS
- [ ] Core `test/requests.la`: `allowed_for` for signed (with and without `off`), unsigned local and unsigned file apps; `send` to a loopback server (a GET, a POST, a redirect not followed, a slow server's sentence, a too-large body's sentence); `failure`'s sentences.
- [ ] Shell: `test/fetches.la` (was `test/requests.la`) passes, with only what needs the window left in it.
- [ ] Bridge `test/app.la`:
  - an app fetching from its own host (loopback): `sending` is 1, `fetch` sends it, a round gives the answer, and the screen shows it;
  - a fetch to an undeclared server is refused with the desktop's sentence and nothing is sent;
  - a fourth data call and a fifth ask, a fetch: refused past the limit;
  - `now` answers with the stopped clock's time;
  - a reply arriving after the app closed is dropped without a crash.

## ACCEPTANCE
- [ ] `./scripts/check.sh` passes, and the bridge's tests.
- [ ] `./platforms/android/build.sh debug` builds and installs.
- [ ] For the owner, on the phone: Notes and the Counter work as before. No published app fetches or asks the time yet (checked: the counter and styled examples, Notes), so the bridge's tests carry those; an app that does is the first on-phone check when one is published.
