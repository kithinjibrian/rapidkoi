## FEATURE: Rapidkoi for Android draws the rest of contract 11, but pictures

**Status:** approved 2026-12-03. Asked for by the owner (2026-12-03): "Two PRPs" for All apps on the phone, this one first, so the phone can draw what the built-in apps and everyone's apps use; and "Yes, split": pictures wait for lughac (DECISION-116). App info and Forget are a later PRP. Builds on PRP-082 (the phone draws a screen) and PRP-086.

## OBJECTIVE
On the phone, an app's screen looks and behaves as on the desktop, as contract 11 says (`docs/specs/contract-11.md`, "The screen"), for every node and style but pictures:
- boxes in rows, columns, layers, wraps and fitting rows, scrolling where the app says, sized, grown, bordered, shadowed, with gradients and the looks of their states;
- a box's long-press: its `on_context`, or the menu Rapidkoi draws from its `menu`;
- texts in every size, font and weight, italic, truncated, with times in your zone;
- typing boxes of one or several lines, with Enter's `on_submit`;
- sliders.

A picture is an empty box of its size until pictures come (DECISION-116). The page is the app's, never scrolled by Rapidkoi, as on the desktop (PRP-046).

## CONTEXT
- **Checked 2026-12-03:**
  - The bridge writes a screen as JSON (`platforms/android/bridge/src/screens.la`, 190 lines) with only a box's direction, gap, padding, align, background, corner, role and disabled, and a text's colour, size (named only) and weight; a typing box's value and placeholder. A mix colour is written as its first colour. Pictures, sliders, a box's `on_context` and `menu`, and everything else in a look are dropped. Pressable boxes and typing boxes are numbered in reading order (`targets`), and Kotlin sends the number back.
  - Kotlin (`Screen.kt`, 282 lines) draws rows and columns; layers, wraps and fitting rows are drawn as a column. The whole page scrolls (`verticalScroll`), which the contract forbids (PRP-046: Rapidkoi never scrolls an app's page).
  - Parts are filled in UTC (`json_of`, offsets empty) and with no name. The desktop fills times in your zone from `Clock.local_offset` (`window/zones.la`). The phone has no identity yet, so a name part stays empty, as the contract says for an unset name.
  - Core already reads and checks everything here (`core.guest.nodes`: `Look`, `Context`, `Choice`, `Sliding`, `Typing`, `Picture`): the phone only has to draw it.
  - On the desktop a right-click opens a box's menu (kivuli's `.menu`, PRP-071); the contract also names a long press.
  - Compose (BOM 2024.12.01) has `FlowRow` (with `maxItemsInEachRow`), `Slider`, `DropdownMenu`, `Brush.linearGradient` and `radialGradient`, and `Modifier.shadow`.
- **Changes:**
  - `platforms/android/bridge/src/`: `screens.la` writes every node and style; `looks.la` (new) for a look's JSON, so each file stays under 500 lines; `page.la` and `app.la` for the new targets (submit, slider, long-press, menu item); `lib.la` for the exports.
  - `platforms/android/app/`: `Screen.kt` (the screen read from JSON), `Draw.kt` (new: drawing nodes), `Looks.kt` (new: colours, sizes, fonts, gradients), `ShellState.kt` (new messages), `Apps.kt`, `MainActivity.kt`; their tests.
  - CHANGELOG, `platforms/android/README.md`.
- **Decisions:** DECISION-116 (pictures wait for lughac), DECISION-105. No open decision applies.

## REQUIREMENTS

### Must Do
**The bridge**
- **Every node:** boxes with their whole look; texts with their whole look; typing boxes with `label`, `lines`, whether they're disabled, and `on_submit`; sliders (`min`, `max`, `value`, `step`, `label`, disabled); pictures as an empty box with their look (sizes, corner), their `label` kept for screen readers; an unknown kind as nothing.
- **A look's JSON:** direction, gap, padding, align, grow, the six sizes, background, gradient, colour, border, corner, outline, shadow, opacity, text size (named, points or rem), weight, font, italic, truncate, scroll, place, equal, per_line, and the `pressed`, `focus`, `disabled` and `checked` looks. `hover` is left out: a finger doesn't hover.
- **Colours:** a name, `#rrggbbaa`, or a mix of two as `{"mix": [a, b, t]}`, resolved in Kotlin, since only Kotlin knows the theme's values.
- **A box's facts:** role, label, checked, selected, disabled.
- **Targets**, numbered in reading order as today: a box's press, its long-press (`on_context`), each item of its menu, a typing box's change and submit, a slider's change. Kotlin sends back the number and, for a change, the text or the number in decimal.
- **Exports:** `submit(a, id, text)`, `hold(a, id)` (a long-press's message or an item's pick), and a slider's change through `change`, as the contract sends it.
- **Times in your zone:** `screen` fills a text's times with `clock.local_offset`, as `window/zones.la` does.

**Kotlin**
- **The page** is exactly the content area: Rapidkoi doesn't scroll it. What doesn't fit is cut off.
- **Boxes:**
  - `row`, `column`;
  - `layers`: the first child the base, the rest over it at their `place`;
  - `wrap`: `FlowRow`, `gap` across and down, `per_line`, `equal`;
  - `fit`: as many children as fit at their own widths, the rest hidden from the end;
  - `scroll`: vertical, horizontal or both;
  - `grow` (a weight along the parent), the sizes, `align`, padding, gap;
  - background, gradient (linear by angle, ellipse by centre and radii), border, outline, corner (`small`, `medium`, `large`, `round` or px), shadow (`sm`, `md`, `lg`), opacity;
  - the `pressed`, `focus`, `disabled` and `checked` looks over its own.
- **Long-press:** a box with `on_context` sends its message. A box with `menu` opens Rapidkoi's menu (the sidebar's, from PRP-086) with its items and separators; a disabled item can't be picked. The innermost box answers. A disabled box answers nothing.
- **Texts:** sizes `title`, `heading`, `body`, `small`, points and rem; fonts `body`, `sans`, `serif`, `mono`; italic; truncated to one line with "…", or wrapped.
- **Typing boxes:** several lines when `lines` > 1; Enter sends `on_submit` on one line; disabled without `on_change`; named for screen readers by `label`, else the placeholder.
- **Sliders:** Compose's `Slider` in Rapidkoi's colours, by `step`, sending the whole number when it changes; disabled without `on_change`.
- **Screen readers:** a box's role, label, checked and selected, as Compose semantics.
- **Relative times:** a screen is asked again each minute while its tab is in front, so "5 minutes ago" stays true.

### Must NOT Do
- **Pictures:** an empty box until DECISION-116's lughac release; then their own PRP.
- **Hover**, and the development overflow band ("Bottom overflowed by 42 px"): later.
- **Use my colours**, and a name part filled: the phone has neither settings nor identity yet.
- **Change a check, a limit or the contract.**
- **Add copy:** the only words are the app's.

## DESIGN
- **Only Kotlin knows the theme**, so names, mixes, spacing and sizes are resolved there, as kivuli resolves them on the desktop (`ui/paint.la`'s rules: the same names to the same tokens, from `Theme.kt`).
- **One numbering:** every target an app can be sent is numbered in one walk, so the bridge never sends Kotlin a message, only numbers, as today. A long-press and a menu's items get numbers when the screen is written, so a stale number after the screen changed finds the same node, or none.
- **Security:** no new host function reaches a guest. Kotlin gets what core checked; its texts are drawn as text, never markup. The app's messages stay in core.

## TESTS
- [ ] Bridge `test/screens.la`: each node and look written as the PRP says; mixes as mixes; the targets' order with a menu, a long-press, a submit and a slider; times in a non-UTC zone (a stopped clock with an offset).
- [ ] Bridge `test/page.la`: a submit, a slider's change, a long-press and a menu pick reach the app with their messages; a stale number does nothing.
- [ ] Kotlin `ScreenTest`: the JSON of each node read back; colours resolved (names, raw, mix); sizes and corners from names.
- [ ] Kotlin `ShellStateTest`: the new messages leave the shell as it was (they're the app's).

## ACCEPTANCE
- [ ] `./scripts/check.sh` passes, and the bridge's tests.
- [ ] `./platforms/android/build.sh debug` builds and installs.
- [ ] For the owner, on the phone: Notes and the Counter look as on the desktop (pictures empty); Notes' list scrolls inside its box and the page doesn't; a long-press on a note opens what Notes gives it, if anything.
