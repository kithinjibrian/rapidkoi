package app.rapidkoi

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Reading the bridge's JSON into a screen, with no device. */
class ScreenTest {
    /** The counter's first screen, as the bridge writes it. */
    private val counter = """
        {"root": {"k": "box", "axis": "column", "gap": "md", "kids": [
          {"k": "text", "text": "Counter", "size": "title", "weight": "bold"},
          {"k": "text", "text": "Count: 0"},
          {"k": "box", "axis": "row", "gap": "sm", "kids": [
            {"k": "box", "axis": "column", "padding": ["xs", "md"], "align": "start",
             "background": "accent", "corner": "medium", "role": "button", "press": 0,
             "kids": [{"k": "text", "text": "Add", "color": "on_accent"}]},
            {"k": "box", "axis": "column", "padding": ["xs", "md"], "align": "start",
             "background": "surface", "corner": "medium", "role": "button", "disabled": true,
             "kids": [{"k": "text", "text": "Reset", "color": "text"}]},
            {"k": "box", "axis": "column", "background": "surface", "role": "button", "press": 1,
             "kids": [{"k": "text", "text": "Notify me", "color": "text"}]}
          ]},
          {"k": "field", "id": 2, "value": "", "placeholder": "Your name"},
          {"k": "text", "text": "Hello, !"},
          {"k": "text", "text": "Not signed in", "color": "text_dim"},
          {"k": "picture"}
        ]}, "title": "Counter"}
    """.trimIndent()

    @Test
    fun the_counters_screen_reads_as_its_column() {
        val s = parseScreen(counter) as Screen.Drawn
        assertEquals("Counter", s.title)
        val root = s.root as Node.Box
        assertEquals("column", root.axis)
        assertEquals(Measure.Named("md"), root.gap)
        assertEquals(Node.Text("Counter", "title", "bold", null), root.kids[0])
        val buttons = (root.kids[2] as Node.Box).kids.map { it as Node.Box }
        assertEquals(listOf(0, null, 1), buttons.map { it.press })
        // Reset, at 0, can't be pressed.
        assertEquals(true, buttons[1].disabled)
        assertEquals("accent", buttons[0].background)
        assertEquals(Pair(Measure.Named("xs"), Measure.Named("md")), buttons[0].padding)
        assertEquals(Node.Field(2, "", "Your name"), root.kids[3])
        assertEquals("text_dim", (root.kids[5] as Node.Text).color)
        // What Android doesn't draw yet is nothing.
        assertEquals(Node.None, root.kids[6])
    }

    @Test
    fun a_stopped_page_reads_as_its_sentence() {
        assertEquals(Screen.Stopped("This app crashed"), parseScreen("""{"stopped": "This app crashed"}"""))
    }

    @Test
    fun sizes_in_pixels_and_a_screen_without_a_title_read() {
        val s = parseScreen("""{"root": {"k": "box", "axis": "row", "gap": 6, "kids": []}}""") as Screen.Drawn
        assertNull(s.title)
        assertEquals(Measure.Px(6), (s.root as Node.Box).gap)
    }

    @Test
    fun colours_read_as_the_theme_names_or_their_own() {
        assertEquals(Colours.accent, colourOf("accent"))
        assertEquals(Colours.dim, colourOf("text_dim"))
        // #rrggbbaa, as the bridge writes an app's own colour.
        assertEquals(Color(0x80112233), colourOf("#11223380"))
        assertNull(colourOf("#nonsense"))
    }
}
