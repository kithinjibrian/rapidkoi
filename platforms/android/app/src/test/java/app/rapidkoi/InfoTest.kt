package app.rapidkoi

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** App info in the shell (PRP-090): in All apps' place, Forget's question, Back, and its facts' JSON, with no device. */
class InfoTest {
    private fun ShellState.after(vararg msgs: Msg): ShellState =
        msgs.fold(this) { s, m -> update(s, m) }

    private val address = "rapidkoi://notes.dafifi.net"

    /** Notes open, then All apps in front. */
    private val allApps = ShellState.initial().after(Msg.Type("notes.dafifi.net"), Msg.Go, Msg.AllApps)

    private val facts = AppFacts("Notes", "1.2.0", "", emptyList(), emptyList(), "Nothing saved", forgettable = true)

    @Test
    fun app_info_opens_over_all_apps_and_back_closes_the_question_then_it() {
        val asked = allApps.after(Msg.ShowInfo(address, forget = true))
        assertEquals(Info(address, asking = true), asked.info)
        assertTrue(handlesBack(asked))
        val noQuestion = asked.after(Msg.Back)
        assertEquals(Info(address, asking = false), noQuestion.info)
        val closed = noQuestion.after(Msg.Back)
        assertNull(closed.info)
        // All apps stays, back to its list.
        assertEquals(ALL_APPS, closed.front().host)
    }

    @Test
    fun only_all_apps_opens_it() {
        val notes = ShellState.initial().after(Msg.Type("notes.dafifi.net"), Msg.Go)
        assertNull(notes.after(Msg.ShowInfo(address, forget = false)).info)
    }

    @Test
    fun leaving_all_apps_closes_it() {
        val open = allApps.after(Msg.ShowInfo(address, forget = false))
        assertNull(open.after(Msg.AllApps).info)
        assertNull(open.after(Msg.NewTab).info)
        assertNull(open.after(Msg.OpenApp("notes.dafifi.net")).info)
    }

    @Test
    fun facts_arrive_for_the_app_shown_only() {
        val open = allApps.after(Msg.ShowInfo(address, forget = false))
        assertEquals(facts, open.after(Msg.Facts(address, facts)).info?.facts)
        assertNull(open.after(Msg.Facts("rapidkoi://other.com", facts)).info?.facts)
    }

    @Test
    fun cancel_keeps_the_app_and_forget_closes_its_tabs_and_app_info() {
        val open = allApps.after(Msg.ShowInfo(address, forget = false), Msg.AskForget)
        assertTrue(open.info!!.asking)
        val kept = open.after(Msg.KeepApp)
        assertFalse(kept.info!!.asking)
        assertTrue(kept.tabs.any { it.host == "notes.dafifi.net" })
        val gone = open.after(Msg.Forget(address))
        assertNull(gone.info)
        assertFalse(gone.tabs.any { it.host == "notes.dafifi.net" })
        assertEquals(ALL_APPS, gone.front().host)
    }

    @Test
    fun a_failed_forget_says_so_for_a_while() {
        val said = allApps.after(Msg.Forgot("Notes's data couldn't be removed"))
        assertEquals("Notes's data couldn't be removed", said.notice)
        assertNull(said.after(Msg.NoticeGone).notice)
        assertNull(allApps.after(Msg.Forgot(null)).notice)
    }

    @Test
    fun the_facts_json_is_read_back() {
        val json = """{"name":"Notes","version":"1.2.0","description":"Your notes",
            "publisher":[{"label":"Signed","value":"Signed"}],
            "used":[{"label":"First opened","value":"1 Jan 2000"}],
            "data":"Nothing saved","pinned":false,"forgettable":true}"""
        val f = parseFacts(json)
        assertEquals("Notes", f.name)
        assertEquals(listOf(Fact("Signed", "Signed")), f.publisher)
        assertEquals(listOf(Fact("First opened", "1 Jan 2000")), f.used)
        assertEquals("Nothing saved", f.data)
        assertTrue(f.forgettable)
    }
}
