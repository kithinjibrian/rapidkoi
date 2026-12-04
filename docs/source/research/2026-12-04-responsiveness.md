# Responsiveness: apps that fit any screen without learning its size

2026-12-04. Raised by DECISION-117 (Notes can't open a note on the phone). The question: how does an app lay itself out for a phone, a tablet and a desktop window when the privacy rules say it must never learn the width ("Screen width: Adapt (rules like 'when narrow, stack', applied by Rapidkoi)", DECISIONS.md)?

## 1. What Rapidkoi's screens do today

Checked on the phone (360 dp wide; the app's page is about 304 dp beside the 56 dp dock) with adb, and in the apps' code.

| Screen | Fixed sizes | At phone width |
|---|---|---|
| Notes (`../notes/src/view.rs`) | list 320 wide, note pane grows | The list fills the page; an opened note gets no room and is never seen. |
| Settings (`apps/settings/src/pages.rs`, `lists.rs`) | side 240, content 680, details at least 300 | Read from code, not opened (its pages show personal details): the side alone takes most of the page. Broken as Notes is. |
| All apps (`apps/allapps/src/lib.rs`) | tiles 104 × 116 in a wrapping row | Works: the tiles wrap to one column. "Last used" breaks over two lines. |
| New tab (`apps/newtab/src/lib.rs`) | a wrap of two per line | Its wrap adapts. (Android doesn't show New tab yet.) |
| The desktop frame | the instance strip at 520 (DECISION-043) | A narrow window can't shrink past it. |

The pattern: what's built from wraps works; what's two panes side by side with a fixed width doesn't.

## 2. What contract 11 already has

Wrapping rows (`wrap`, `equal`, `per_line`), fitting rows (`fit`: as many children as fit, the rest never told to the app), `grow`, `min_`/`max_` sizes, `align`, layers, scrolling boxes, and per-state looks (`hover`, `pressed`, `focus`, `disabled`, `checked`). Nothing changes with the page's size, and nothing turns two panes into one.

## 3. How other toolkits do it

Four families (sources at the end):

1. **The app reads the size and branches.** SwiftUI size classes, Compose's window size classes (compact under 600 dp, medium to 840, expanded above), Flutter's `MediaQuery`/`LayoutBuilder`. Ruled out here: the app would learn the size.
2. **Per-size overrides the engine applies.** CSS media and container queries, WinUI's `AdaptiveTrigger` setters, libadwaita's `AdwBreakpoint` setters (`max-width: 400sp` → a box becomes vertical). The app declares the rule; the engine applies it.
3. **The first alternative that fits.** SwiftUI's `ViewThatFits`: the app lists versions, most preferred first, and the engine shows the first that fits.
4. **Named patterns the engine lays out and navigates.** SwiftUI's `NavigationSplitView`, Compose's `ListDetailPaneScaffold` and `NavigationSuiteScaffold`, libadwaita's `AdwNavigationSplitView`: the app gives a list and a detail (or its destinations); the engine shows both, or one with a back step.
5. **Intrinsic layouts, no breakpoints.** CSS grid's `auto-fit`, Every Layout's Switcher and Sidebar, Compose's `FlowRow`. Rapidkoi's wraps and fitting rows are this family.

kivuli has none of 2–4, and no window width (DECISION-043). It doesn't use libadwaita.

## 4. What each would leak

An app can't read the screen, but it sees every message it gets. Whatever differs between sizes in **what can be pressed or typed** leaks the size through the messages that arrive or don't.

- **Intrinsic layouts** leak nothing new: every child stays, only geometry changes. Fitting rows already hide children, a weak signal contract 11 accepted.
- **Per-size overrides** are safe while they're presentational only (direction, gap, size, padding, text size). A `hidden` override is not: a button that exists only on a phone (a back arrow) sends a message only from a phone.
- **First that fits** is safe only if every alternative has the same events, which Rapidkoi would have to check.
- **Named list and detail** is safe if Rapidkoi owns the back step: it's the shell's state, never a message, and the app's selection stays set while the list shows. What's left is weak: on one pane the person goes back before picking again, so picks come slower.

The thresholds must be Rapidkoi's, named and few (narrow below 600 dp of page, as Material and Flutter use), never numbers an app gives, or an app could probe the width with many rules.

## 5. What each needs underneath

- **Desktop:** per-size overrides need the shell to know its page's width; kivuli has none (DECISION-043). A list and detail is better built in kivuli itself, as a widget that collapses to one pane with a back step when it's narrow, as `AdwNavigationSplitView` does: generic (any Lugha program could use it), and kivuli does the measuring, so the shell never holds the width.
- **Android:** Compose gives the page's constraints (`BoxWithConstraints`), and the material3-adaptive list and detail exists; either can draw the new node.
- **The contract:** a new node or style is contract 12 (a DECISIONS entry, the Rust SDK first, then the built-ins and Notes move).

## 6. Recommendation

In order:

1. **A list and detail node** (contract 12): `split(list, detail)`, with the selection the app already keeps. Rapidkoi shows both side by side when there's room, else one, with its own back step that never reaches the app. Fixes Notes and Settings, the two broken screens. Desktop: a kivuli widget first (a request there); Android: Compose.
2. **A `narrow` look, presentational only**, as `pressed` and `focus` are: direction, gap, sizes, padding, text size. No `hidden`. For what wraps can't do (a row of fields that stacks).
3. **Keep intrinsic layout the default**, and one rule now: a fixed width never exceeds its parent's, so a fixed box squeezes instead of pushing its siblings off the page.

Not: telling apps the size or a size class (family 1), or a `hidden` style. "First that fits" can wait until an app needs it.

## Sources

- Compose window size classes: https://developer.android.com/develop/ui/compose/layouts/adaptive/use-window-size-classes
- Compose list and detail: https://developer.android.com/develop/ui/compose/layouts/adaptive/list-detail
- Compose adaptive navigation: https://developer.android.com/develop/ui/compose/layouts/adaptive/build-adaptive-navigation
- Compose flow layouts: https://developer.android.com/develop/ui/compose/layouts/flow
- SwiftUI `ViewThatFits`: https://www.hackingwithswift.com/quick-start/swiftui/how-to-create-an-adaptive-layout-with-viewthatfits
- SwiftUI `NavigationSplitView`: https://www.hackingwithswift.com/quick-start/swiftui/how-to-create-a-two-column-or-three-column-layout-with-navigationsplitview
- SwiftUI size classes: https://www.hackingwithswift.com/quick-start/swiftui/how-to-create-different-layouts-using-size-classes
- Flutter adaptive design: https://docs.flutter.dev/ui/adaptive-responsive/general
- flutter_adaptive_scaffold (discontinued): https://pub.dev/packages/flutter_adaptive_scaffold
- CSS container queries: https://developer.mozilla.org/en-US/docs/Web/CSS/CSS_containment/Container_size_and_style_queries
- CSS `repeat()`: https://developer.mozilla.org/en-US/docs/Web/CSS/repeat
- Every Layout, Switcher: https://every-layout.dev/layouts/switcher/
- Every Layout, Sidebar: https://every-layout.dev/layouts/sidebar/
- libadwaita `AdwBreakpoint`: https://gnome.pages.gitlab.gnome.org/libadwaita/doc/main/class.Breakpoint.html
- libadwaita `AdwNavigationSplitView`: https://gnome.pages.gitlab.gnome.org/libadwaita/doc/main/class.NavigationSplitView.html
- WinUI adaptive layouts: https://learn.microsoft.com/en-us/windows/apps/design/layout/layouts-with-xaml

Apple's own pages need JavaScript to load, so the SwiftUI items cite Hacking with Swift.
