package app.rapidkoi

/**
 * Rapidkoi's shell on Android, as one state and a pure [update], as the
 * desktop's window is. The Compose screens only draw it and send its
 * messages.
 *
 * Each tab's app opens from its address and runs in core (`Apps`), and
 * its tab shows its screen. Your pins are core's too: they arrive as
 * [Msg.Pinned], and pinning or unpinning asks core (PRP-086).
 *
 * All apps (PRP-089) is Rapidkoi's own app, in a tab the dock doesn't
 * draw: its button opens it and closes it again, and going to any other
 * tab closes it, as on the desktop.
 *
 * App info (PRP-090) opens in All apps' place, for the app All apps named,
 * with Forget's question when its Forget was asked; it closes with All
 * apps.
 *
 * An empty tab runs Rapidkoi's new tab (PRP-091), whose Recent opens an
 * app in its place.
 */

/** All apps' tab's host: no address, so a name of its own, as the desktop's. */
const val ALL_APPS = "builtin:allapps"

/** The app an empty tab runs: Rapidkoi's new tab, by the desktop's name for it. */
const val NEW_TAB = "builtin:newtab"

/** Whether `host` is one of Rapidkoi's own apps, which aren't fetched and have no icon of their own. */
fun builtIn(host: String): Boolean = host == ALL_APPS || host == NEW_TAB


/** A pinned app, in the sidebar's top part: its name, its host, its colour (ARGB), or null when it names none. */
data class Pin(val name: String, val host: String, val colour: Long?)

/** A fact's row in App info: its label and its value, in the desktop's words. */
data class Fact(val label: String, val value: String)

/** What core read about an app for App info, without starting it; texts empty when not known. */
data class AppFacts(
    val name: String,
    val version: String,
    val description: String,
    val publisher: List<Fact>,
    val used: List<Fact>,
    /** What it keeps here, in words; empty when there's no data folder. */
    val data: String,
    /** Whether it can be forgotten: Rapidkoi's own apps can't. */
    val forgettable: Boolean,
)

/** App info, open in All apps' place: for the app at `address`, its facts once read, and Forget's question. */
data class Info(val address: String, val asking: Boolean, val facts: AppFacts? = null)

/**
 * An open tab: an app by its host, or an empty tab (`host` null), and the
 * screen its app last gave, if it runs one.
 */
data class Tab(val id: Int, val host: String?, val screen: Screen? = null)

/** Everything the shell shows. */
data class ShellState(
    val pins: List<Pin>,
    /** The open tabs, in the order they were made. */
    val tabs: List<Tab>,
    /** The id of the tab in front. */
    val current: Int,
    /** The id the next tab gets. */
    val next: Int,
    /** What's typed in the address box. */
    val draft: String,
    /** Whether the sidebar and the address bar are showing. */
    val shown: Boolean,
    /** Whether the menu's sheet is open. */
    val menu: Boolean,
    /** The host whose sidebar circle was long-pressed, its menu open; null when none is. */
    val holding: String? = null,
    /** The tab in front when All apps opened, to go back to when its button closes it. */
    val beforeAllApps: Int? = null,
    /** App info, in All apps' place; null when it's closed. */
    val info: Info? = null,
    /** What went wrong, shown at the bottom of the page for a few seconds; null when nothing did. */
    val notice: String? = null,
) {
    companion object {
        /** A new window: one empty tab, the shell shown, no pins until core's arrive. */
        fun initial(): ShellState = ShellState(
            pins = emptyList(),
            tabs = listOf(Tab(0, null)),
            current = 0,
            next = 1,
            draft = "",
            shown = true,
            menu = false,
        )
    }
}

/** What the person did. */
sealed interface Msg {
    /** +: the empty tab, made if there's none. */
    data object NewTab : Msg

    /** A pin: its app's tab, opened if it isn't. */
    data class OpenPin(val host: String) : Msg

    /** The dock's All apps button: All apps in front, or, while it is, closed. */
    data object AllApps : Msg

    /** An app All apps or the new tab opened: its tab, opened if it isn't. */
    data class OpenApp(val host: String) : Msg

    data class Switch(val id: Int) : Msg

    /** ×: the tab goes. */
    data class Close(val id: Int) : Msg

    /** The address box's text changed. */
    data class Type(val text: String) : Msg

    /** Enter in the address box. */
    data object Go : Msg

    /** A touch in the page. */
    data object TouchPage : Msg

    /** The handle, tapped or swiped up. */
    data object Handle : Msg

    /** Android's Back, when [handlesBack] says the shell takes it. */
    data object Back : Msg

    data object OpenMenu : Msg

    data object CloseMenu : Msg

    /** Tab `tab`'s app, the one at `host`, gave a screen, or stopped. */
    data class Shown(val tab: Int, val host: String, val screen: Screen) : Msg

    /** The box numbered `id` on tab `tab`'s screen was pressed: the app's to answer. */
    data class Press(val tab: Int, val id: Int) : Msg

    /** The typing box or slider numbered `id` on tab `tab`'s screen now holds `text` (a slider's number): the app's to answer. */
    data class Change(val tab: Int, val id: Int, val text: String) : Msg

    /** Enter, numbered `id`, in a typing box on tab `tab`'s screen holding `text`: the app's to answer. */
    data class Submit(val tab: Int, val id: Int, val text: String) : Msg

    /** A box on tab `tab`'s screen long-pressed, or its menu's item picked, numbered `id`: the app's to answer. */
    data class LongPress(val tab: Int, val id: Int) : Msg

    /** Your pins, as core keeps them. */
    data class Pinned(val pins: List<Pin>) : Msg

    /** The app at `host` was long-pressed in the sidebar: its menu opens. */
    data class Hold(val host: String) : Msg

    /** The long-press menu closed with nothing chosen. */
    data object LetGo : Msg

    /** Pin, in the menu of the open app at `host`: core's to do. */
    data class PinApp(val host: String) : Msg

    /** Unpin, in the menu of the pin at `host`: core's to do. */
    data class Unpin(val host: String) : Msg

    /** All apps asked App info for the app at `address`, with Forget's question when `forget`. */
    data class ShowInfo(val address: String, val forget: Boolean) : Msg

    /** App info's facts for the app at `address` arrived. */
    data class Facts(val address: String, val facts: AppFacts) : Msg

    /** App info's Pin to dock (`on`) or Unpin from dock: core's to do; the pins follow. */
    data class InfoPin(val address: String, val on: Boolean) : Msg

    /** Forget this app…: the question. */
    data object AskForget : Msg

    /** Cancel, in Forget's question. */
    data object KeepApp : Msg

    /** Forget, in Forget's question: the app's tabs close, and core forgets it once they've ended. */
    data class Forget(val address: String) : Msg

    /** Core forgot the app: `said` when its data couldn't all be removed. */
    data class Forgot(val said: String?) : Msg

    /** The notice's few seconds are up. */
    data object NoticeGone : Msg
}

/** The apps running in core, by their tab's id: each tab's host, All apps' included, and the new tab in an empty one. */
fun appTabs(s: ShellState): Map<Int, String> = s.tabs.associate { it.id to (it.host ?: NEW_TAB) }

/** Whether the app at `host` is pinned. */
fun ShellState.isPinned(host: String): Boolean = pins.any { it.host == host }

/** What the long-press menu of the app at `host` offers: Unpin for a pin, else Pin. */
fun holdChoice(s: ShellState, host: String): Msg = if (s.isPinned(host)) Msg.Unpin(host) else Msg.PinApp(host)

/** The tab in front. */
fun ShellState.front(): Tab = tabs.first { it.id == current }

/**
 * Whether the shell takes Back: to close the menu, App info or its
 * question, or to show a hidden shell. Otherwise Back is Android's (and, once apps run, the app's first).
 */
fun handlesBack(s: ShellState): Boolean = s.menu || !s.shown || s.info != null

/** All apps' tab, when it's open. */
fun ShellState.allApps(): Tab? = tabs.firstOrNull { it.host == ALL_APPS }

/**
 * The next state, after `msg`. All apps closes once another tab is in
 * front: it's where you find apps, not one you keep open.
 */
fun update(s: ShellState, msg: Msg): ShellState {
    val after = step(s, msg)
    val all = after.allApps() ?: return after
    return if (s.current == all.id && after.current != all.id) {
        closed(after, all.id).copy(beforeAllApps = null, info = null)
    } else {
        after
    }
}

/** The next state, after `msg`, but All apps' closing. */
private fun step(s: ShellState, msg: Msg): ShellState = when (msg) {
    Msg.NewTab -> {
        val empty = s.tabs.firstOrNull { it.host == null }
        if (empty != null) {
            s.copy(current = empty.id, shown = true, draft = "")
        } else {
            s.copy(tabs = s.tabs + Tab(s.next, null), current = s.next, next = s.next + 1, shown = true, draft = "")
        }
    }
    is Msg.OpenPin -> shownApp(s, msg.host)
    is Msg.OpenApp -> shownApp(s, msg.host)
    Msg.AllApps -> {
        val all = s.allApps()
        when {
            all == null -> s.copy(
                tabs = s.tabs + Tab(s.next, ALL_APPS),
                current = s.next,
                next = s.next + 1,
                shown = true,
                draft = "",
                menu = false,
                beforeAllApps = s.current,
            )
            // Pressed while it's in front: it closes, and the tab you were on comes back.
            s.current == all.id -> {
                val gone = closed(s, all.id)
                val back = s.beforeAllApps?.takeIf { id -> gone.tabs.any { it.id == id } }
                (if (back != null) gone.copy(current = back) else gone).copy(beforeAllApps = null, info = null)
            }
            else -> s.copy(current = all.id, shown = true, draft = "")
        }
    }
    is Msg.Switch -> s.copy(current = msg.id, shown = true, draft = "")
    is Msg.Close -> closed(s, msg.id)
    is Msg.Type -> s.copy(draft = msg.text)
    Msg.Go -> hostOf(s.draft)?.let { opened(s, it) } ?: s
    // An empty tab has nothing to make room for, so the shell stays.
    Msg.TouchPage -> if (s.front().host != null) s.copy(shown = false, menu = false) else s
    Msg.Handle -> s.copy(shown = true)
    Msg.Back -> when {
        s.menu -> s.copy(menu = false)
        s.info?.asking == true -> s.copy(info = s.info.copy(asking = false))
        s.info != null -> s.copy(info = null)
        !s.shown -> s.copy(shown = true)
        else -> s
    }
    Msg.OpenMenu -> s.copy(menu = true)
    Msg.CloseMenu -> s.copy(menu = false)
    // A screen for a tab that has closed meanwhile goes nowhere, and so
    // does the new tab's once an app has taken its place.
    is Msg.Shown -> s.copy(
        tabs = s.tabs.map { if (it.id == msg.tab && (it.host ?: NEW_TAB) == msg.host) it.copy(screen = msg.screen) else it },
    )
    // The app answers with a new screen (`Apps`), not the shell.
    is Msg.Press, is Msg.Change, is Msg.Submit, is Msg.LongPress -> s
    is Msg.Pinned -> s.copy(pins = msg.pins)
    is Msg.Hold -> s.copy(holding = msg.host)
    // Core pins or unpins, and the pins it then keeps arrive as `Pinned`.
    Msg.LetGo, is Msg.PinApp, is Msg.Unpin -> s.copy(holding = null)
    // Only while All apps is in front, whose place it takes.
    is Msg.ShowInfo -> if (s.front().host == ALL_APPS) s.copy(info = Info(msg.address, msg.forget)) else s
    // Facts for an App info since closed, or another app's, go nowhere.
    is Msg.Facts -> if (s.info?.address == msg.address) s.copy(info = s.info.copy(facts = msg.facts)) else s
    is Msg.InfoPin -> s
    Msg.AskForget -> s.copy(info = s.info?.copy(asking = true))
    Msg.KeepApp -> s.copy(info = s.info?.copy(asking = false))
    is Msg.Forget -> {
        val host = hostOf(msg.address)
        val gone = s.tabs.filter { it.host != null && it.host == host }.fold(s) { at, t -> closed(at, t.id) }
        gone.copy(info = null)
    }
    is Msg.Forgot -> s.copy(notice = msg.said)
    Msg.NoticeGone -> s.copy(notice = null)
}

/** The app at `host`'s tab in front, opened if it isn't. */
private fun shownApp(s: ShellState, host: String): ShellState {
    val open = s.tabs.firstOrNull { it.host == host }
    return if (open != null) s.copy(current = open.id, shown = true, draft = "") else opened(s, host)
}

/**
 * The app at `host`, in front: in the empty tab's place when an empty tab
 * is in front, as the desktop opens one from there, else in a new tab.
 */
private fun opened(s: ShellState, host: String): ShellState {
    val base = s.copy(shown = true, draft = "", menu = false)
    return if (s.front().host == null) {
        base.copy(tabs = s.tabs.map { if (it.id == s.current) Tab(it.id, host) else it })
    } else {
        base.copy(tabs = s.tabs + Tab(s.next, host), current = s.next, next = s.next + 1)
    }
}

/** Without the tab `id`: its neighbour in front if it was, and an empty tab if none is left. */
private fun closed(s: ShellState, id: Int): ShellState {
    val at = s.tabs.indexOfFirst { it.id == id }
    if (at < 0) return s
    val rest = s.tabs.filter { it.id != id }
    if (rest.isEmpty()) {
        return s.copy(tabs = listOf(Tab(s.next, null)), current = s.next, next = s.next + 1, shown = true)
    }
    val current = if (s.current == id) rest[minOf(at, rest.size - 1)].id else s.current
    return s.copy(tabs = rest, current = current)
}

/**
 * The host an address names: `rapidkoi://host` or a bare host, with a
 * dot, or `localhost`, and an optional port; null for anything else. Core
 * checks addresses fully once it's linked.
 */
fun hostOf(address: String): String? {
    val bare = address.trim().removePrefix("rapidkoi://").trimEnd('/')
    val ok = Regex("[A-Za-z0-9.-]+(:[0-9]{1,5})?").matches(bare)
    val named = bare.substringBefore(':')
    return if (ok && (named.contains('.') || named == "localhost")) bare else null
}
