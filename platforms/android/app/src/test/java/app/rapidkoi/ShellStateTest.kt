package app.rapidkoi

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The shell's state and its show-and-hide rule, with no device. */
class ShellStateTest {
    private fun ShellState.after(vararg msgs: Msg): ShellState =
        msgs.fold(this) { s, m -> update(s, m) }

    private val start = ShellState.initial()

    /** Core's pins arrived: Notes with its colour, Counter with none. */
    private val pinned = start.after(
        Msg.Pinned(listOf(Pin("Notes", "notes.dafifi.net", 0xFF14B8A6), Pin("Counter", "counter.dafifi.net", null))),
    )

    @Test
    fun a_new_state_is_an_empty_tab_with_the_shell_shown() {
        assertEquals(1, start.tabs.size)
        assertNull(start.front().host)
        assertTrue(start.shown)
        assertFalse(start.menu)
    }

    @Test
    fun going_to_an_address_opens_its_app_in_front_with_the_shell_shown() {
        val s = start.after(Msg.Type("notes.dafifi.net"), Msg.Go)
        assertEquals("notes.dafifi.net", s.front().host)
        assertEquals(1, s.tabs.size)
        assertTrue(s.shown)
        assertEquals("", s.draft)
        // A rapidkoi:// address is the same app.
        val r = start.after(Msg.Type("rapidkoi://notes.dafifi.net/"), Msg.Go)
        assertEquals("notes.dafifi.net", r.front().host)
    }

    @Test
    fun an_address_that_isnt_one_stays_in_the_box() {
        val s = start.after(Msg.Type("not an address"), Msg.Go)
        assertEquals("not an address", s.draft)
        assertNull(s.front().host)
    }

    @Test
    fun touching_an_apps_page_hides_the_shell_but_an_empty_tabs_doesnt() {
        assertFalse(start.after(Msg.Type("notes.dafifi.net"), Msg.Go, Msg.TouchPage).shown)
        assertTrue(start.after(Msg.TouchPage).shown)
    }

    @Test
    fun the_handle_shows_the_shell() {
        val hidden = start.after(Msg.Type("notes.dafifi.net"), Msg.Go, Msg.TouchPage)
        assertTrue(hidden.after(Msg.Handle).shown)
    }

    @Test
    fun back_closes_the_menu_then_shows_the_shell_then_is_androids() {
        val hidden = start.after(Msg.Type("notes.dafifi.net"), Msg.Go, Msg.TouchPage, Msg.OpenMenu)
        assertTrue(handlesBack(hidden))
        val closed = hidden.after(Msg.Back)
        assertFalse(closed.menu)
        assertFalse(closed.shown)
        assertTrue(handlesBack(closed))
        val shown = closed.after(Msg.Back)
        assertTrue(shown.shown)
        assertFalse(handlesBack(shown))
    }

    @Test
    fun switching_apps_shows_the_shell() {
        val two = start.after(Msg.Type("notes.dafifi.net"), Msg.Go, Msg.NewTab, Msg.Type("chat.example"), Msg.Go)
        val first = two.tabs.first().id
        val s = two.after(Msg.TouchPage, Msg.Switch(first))
        assertEquals(first, s.current)
        assertTrue(s.shown)
    }

    @Test
    fun closing_the_tab_in_front_puts_its_neighbour_in_front_and_the_last_leaves_an_empty_tab() {
        val two = start.after(Msg.Type("notes.dafifi.net"), Msg.Go, Msg.NewTab, Msg.Type("chat.example"), Msg.Go)
        val (a, b) = two.tabs.map { it.id }
        val one = two.after(Msg.Close(b))
        assertEquals(listOf(a), one.tabs.map { it.id })
        assertEquals(a, one.current)
        val none = one.after(Msg.Close(a))
        assertEquals(1, none.tabs.size)
        assertNull(none.front().host)
        assertTrue(none.shown)
    }

    @Test
    fun plus_goes_to_the_one_empty_tab() {
        val s = start.after(Msg.NewTab)
        assertEquals(1, s.tabs.size)
        val app = start.after(Msg.Type("notes.dafifi.net"), Msg.Go, Msg.NewTab)
        assertEquals(2, app.tabs.size)
        assertNull(app.front().host)
    }

    @Test
    fun a_pinned_app_opens_its_tab_or_switches_to_it() {
        val pin = pinned.pins.first()
        val opened = pinned.after(Msg.OpenPin(pin.host))
        assertEquals(pin.host, opened.front().host)
        assertEquals(1, opened.tabs.size)
        val again = opened.after(Msg.NewTab, Msg.OpenPin(pin.host))
        assertEquals(2, again.tabs.size)
        assertEquals(pin.host, again.front().host)
    }

    @Test
    fun a_tab_shows_the_screen_its_app_gave_and_drops_it_when_closed() {
        val counter = start.after(Msg.OpenPin("counter.dafifi.net"))
        val id = counter.front().id
        assertNull(counter.front().screen)
        val drawn = Screen.Drawn("Counter", Node.Text("Count: 0", Look(), Facts()))
        val shown = counter.after(Msg.Shown(id, "counter.dafifi.net", drawn))
        assertEquals(drawn, shown.front().screen)
        val stopped = shown.after(Msg.Shown(id, "counter.dafifi.net", Screen.Stopped("This app crashed")))
        assertEquals(Screen.Stopped("This app crashed"), stopped.front().screen)
        // A screen for a tab that has closed is dropped.
        val closed = shown.after(Msg.Close(id))
        assertEquals(closed, closed.after(Msg.Shown(id, "counter.dafifi.net", drawn)))
        assertTrue(closed.tabs.none { it.id == id })
    }

    @Test
    fun the_new_tab_s_screen_shows_in_an_empty_tab_and_never_on_the_app_that_took_its_place() {
        val drawn = Screen.Drawn(null, Node.Text("RECENT", Look(), Facts()))
        val fresh = start.after(Msg.Shown(start.current, NEW_TAB, drawn))
        assertEquals(drawn, fresh.front().screen)
        val notes = fresh.after(Msg.OpenApp("notes.dafifi.net"))
        assertNull(notes.front().screen)
        // Its last screen, sent before it stopped, arrives late.
        assertEquals(notes, notes.after(Msg.Shown(start.current, NEW_TAB, drawn)))
    }

    @Test
    fun presses_and_changes_are_the_apps_and_leave_the_shell_as_it_was() {
        val counter = start.after(Msg.OpenPin("counter.dafifi.net"))
        val id = counter.front().id
        assertEquals(counter, counter.after(Msg.Press(id, 0), Msg.Change(id, 1, "Ada"), Msg.Submit(id, 2, "Ada"), Msg.LongPress(id, 3)))
    }

    @Test
    fun every_tab_runs_its_app_and_an_empty_tab_the_new_tab() {
        val two = start.after(Msg.Type("notes.dafifi.net"), Msg.Go, Msg.NewTab, Msg.Type("counter.dafifi.net"), Msg.Go, Msg.NewTab)
        val (notes, counter, empty) = two.tabs.map { it.id }
        assertEquals(mapOf(notes to "notes.dafifi.net", counter to "counter.dafifi.net", empty to NEW_TAB), appTabs(two))
        assertEquals(mapOf(start.current to NEW_TAB), appTabs(start))
    }

    @Test
    fun a_place_opened_from_the_new_tab_takes_its_place_or_shows_its_tab() {
        val notes = start.after(Msg.OpenPin("notes.dafifi.net"))
        val fresh = notes.after(Msg.NewTab)
        // Not open: it opens in the new tab's place.
        val counter = fresh.after(Msg.OpenApp("counter.dafifi.net"))
        assertEquals(listOf("notes.dafifi.net", "counter.dafifi.net"), counter.tabs.map { it.host })
        assertEquals(fresh.current, counter.current)
        // Open already: its tab comes to the front, and the new tab stays.
        val back = counter.after(Msg.NewTab, Msg.OpenApp("notes.dafifi.net"))
        assertEquals(notes.current, back.current)
        assertEquals(listOf("notes.dafifi.net", "counter.dafifi.net", null), back.tabs.map { it.host })
    }

    @Test
    fun there_are_no_pins_until_cores_arrive_and_then_they_are_cores() {
        assertEquals(emptyList<Pin>(), start.pins)
        assertEquals(listOf("notes.dafifi.net", "counter.dafifi.net"), pinned.pins.map { it.host })
        assertTrue(pinned.isPinned("notes.dafifi.net"))
        assertFalse(pinned.isPinned("chat.example"))
        // A later list replaces it whole.
        assertEquals(emptyList<Pin>(), pinned.after(Msg.Pinned(emptyList())).pins)
    }

    @Test
    fun a_long_press_offers_pin_for_an_open_app_and_unpin_for_a_pin() {
        val open = pinned.after(Msg.Type("chat.example"), Msg.Go)
        assertEquals(Msg.PinApp("chat.example"), holdChoice(open, "chat.example"))
        assertEquals(Msg.Unpin("notes.dafifi.net"), holdChoice(open, "notes.dafifi.net"))
    }

    @Test
    fun the_long_press_menu_opens_and_closes_and_leaves_the_pins_to_core() {
        val held = pinned.after(Msg.Hold("notes.dafifi.net"))
        assertEquals("notes.dafifi.net", held.holding)
        for (m in listOf(Msg.LetGo, Msg.Unpin("notes.dafifi.net"), Msg.PinApp("chat.example"))) {
            val after = held.after(m)
            assertNull(after.holding)
            // Core changes the pins; they arrive as `Pinned`.
            assertEquals(pinned.pins, after.pins)
        }
    }
}
