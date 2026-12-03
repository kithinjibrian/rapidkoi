package app.rapidkoi

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Your pins as core sends them, read with no device. */
class PinsTest {
    @Test
    fun pins_come_in_order_with_their_colour_or_none() {
        val json = """[{"name":"Notes","host":"notes.dafifi.net","colour":"#14b8a6"},""" +
            """{"name":"Counting","host":"localhost:8000","colour":""}]"""
        assertEquals(
            listOf(Pin("Notes", "notes.dafifi.net", 0xFF14B8A6), Pin("Counting", "localhost:8000", null)),
            parsePins(json),
        )
        assertEquals(emptyList<Pin>(), parsePins("[]"))
    }

    @Test
    fun only_rrggbb_is_a_colour() {
        assertEquals(0xFFFF7700, pinColour("#FF7700"))
        assertNull(pinColour("#f70"))
        assertNull(pinColour("red"))
        assertNull(pinColour(""))
    }
}
