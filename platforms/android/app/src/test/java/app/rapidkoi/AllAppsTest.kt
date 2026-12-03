package app.rapidkoi

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** All apps in the shell (PRP-089): its button, its tab, and closing when you leave it, with no device. */
class AllAppsTest {
    private fun ShellState.after(vararg msgs: Msg): ShellState =
        msgs.fold(this) { s, m -> update(s, m) }

    /** Notes open in front. */
    private val notes = ShellState.initial().after(Msg.Type("notes.dafifi.net"), Msg.Go)

    @Test
    fun the_button_opens_all_apps_in_a_tab_of_its_own_in_front() {
        val s = notes.after(Msg.AllApps)
        assertEquals(ALL_APPS, s.front().host)
        assertEquals(2, s.tabs.size)
        // Its app runs in core, as any tab's.
        assertEquals(ALL_APPS, appTabs(s)[s.current])
    }

    @Test
    fun pressed_again_it_closes_and_the_tab_you_were_on_comes_back() {
        val s = notes.after(Msg.AllApps, Msg.AllApps)
        assertEquals("notes.dafifi.net", s.front().host)
        assertNull(s.allApps())
        assertNull(s.beforeAllApps)
    }

    @Test
    fun going_to_another_tab_closes_it() {
        val open = notes.after(Msg.AllApps)
        val notesTab = notes.current
        assertNull(open.after(Msg.Switch(notesTab)).allApps())
        assertNull(open.after(Msg.NewTab).allApps())
        assertNull(open.after(Msg.Type("counter.dafifi.net"), Msg.Go).allApps())
    }

    @Test
    fun an_app_it_opens_comes_to_the_front_and_all_apps_closes() {
        val open = notes.after(Msg.AllApps)
        // Already open: its tab comes back.
        val again = open.after(Msg.OpenApp("notes.dafifi.net"))
        assertEquals(listOf("notes.dafifi.net"), again.tabs.map { it.host })
        // Not open: a new tab.
        val counter = open.after(Msg.OpenApp("counter.dafifi.net"))
        assertEquals("counter.dafifi.net", counter.front().host)
        assertEquals(listOf("notes.dafifi.net", "counter.dafifi.net"), counter.tabs.map { it.host })
    }

    @Test
    fun from_an_empty_tab_it_opens_beside_it_and_the_empty_tab_stays() {
        val s = ShellState.initial().after(Msg.AllApps, Msg.OpenApp("notes.dafifi.net"))
        assertEquals(listOf(null, "notes.dafifi.net"), s.tabs.map { it.host })
        assertEquals("notes.dafifi.net", s.front().host)
    }
}
