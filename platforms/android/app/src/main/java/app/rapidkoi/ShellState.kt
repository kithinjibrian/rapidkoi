package app.rapidkoi

/**
 * Rapidkoi's shell on Android, as one state and a pure [update], as the
 * desktop's window is. The Compose screens only draw it and send its
 * messages.
 *
 * Each tab's app opens from its address and runs in core (`Apps`), and
 * its tab shows its screen. Your pins are core's too: they arrive as
 * [Msg.Pinned], and pinning or unpinning asks core (PRP-086).
 */

/** A pinned app, in the sidebar's top part: its name, its host, its colour (ARGB), or null when it names none. */
data class Pin(val name: String, val host: String, val colour: Long?)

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

    /** Tab `tab`'s app gave a screen, or stopped. */
    data class Shown(val tab: Int, val screen: Screen) : Msg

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
}

/** The tabs whose app runs in core: every tab with a host, its host by its id. */
fun appTabs(s: ShellState): Map<Int, String> = s.tabs.mapNotNull { t -> t.host?.let { t.id to it } }.toMap()

/** Whether the app at `host` is pinned. */
fun ShellState.isPinned(host: String): Boolean = pins.any { it.host == host }

/** What the long-press menu of the app at `host` offers: Unpin for a pin, else Pin. */
fun holdChoice(s: ShellState, host: String): Msg = if (s.isPinned(host)) Msg.Unpin(host) else Msg.PinApp(host)

/** The tab in front. */
fun ShellState.front(): Tab = tabs.first { it.id == current }

/**
 * Whether the shell takes Back: to close the menu, or to show a hidden
 * shell. Otherwise Back is Android's (and, once apps run, the app's first).
 */
fun handlesBack(s: ShellState): Boolean = s.menu || !s.shown

/** The next state, after `msg`. */
fun update(s: ShellState, msg: Msg): ShellState = when (msg) {
    Msg.NewTab -> {
        val empty = s.tabs.firstOrNull { it.host == null }
        if (empty != null) {
            s.copy(current = empty.id, shown = true, draft = "")
        } else {
            s.copy(tabs = s.tabs + Tab(s.next, null), current = s.next, next = s.next + 1, shown = true, draft = "")
        }
    }
    is Msg.OpenPin -> {
        val open = s.tabs.firstOrNull { it.host == msg.host }
        if (open != null) s.copy(current = open.id, shown = true, draft = "") else opened(s, msg.host)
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
        !s.shown -> s.copy(shown = true)
        else -> s
    }
    Msg.OpenMenu -> s.copy(menu = true)
    Msg.CloseMenu -> s.copy(menu = false)
    // A screen for a tab that has closed meanwhile goes nowhere.
    is Msg.Shown -> s.copy(tabs = s.tabs.map { if (it.id == msg.tab) it.copy(screen = msg.screen) else it })
    // The app answers with a new screen (`Apps`), not the shell.
    is Msg.Press, is Msg.Change, is Msg.Submit, is Msg.LongPress -> s
    is Msg.Pinned -> s.copy(pins = msg.pins)
    is Msg.Hold -> s.copy(holding = msg.host)
    // Core pins or unpins, and the pins it then keeps arrive as `Pinned`.
    Msg.LetGo, is Msg.PinApp, is Msg.Unpin -> s.copy(holding = null)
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
