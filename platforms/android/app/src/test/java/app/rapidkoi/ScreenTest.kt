package app.rapidkoi

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Reading the bridge's JSON into a screen, and resolving Rapidkoi's names in the theme, with no device. */
class ScreenTest {
    /** The counter's first screen, as the bridge writes it. */
    private val counter = """
        {"root": {"k": "box", "axis": "column", "gap": "md", "kids": [
          {"k": "text", "axis": "column", "text": "Counter", "size": "title", "weight": "bold"},
          {"k": "text", "axis": "column", "text": "Count: 0"},
          {"k": "box", "axis": "row", "gap": "sm", "kids": [
            {"k": "box", "axis": "column", "padding": ["xs", "md"], "align": "start",
             "background": "accent", "corner": "medium", "role": "button", "press": 0,
             "kids": [{"k": "text", "axis": "column", "text": "Add", "color": "on_accent"}]},
            {"k": "box", "axis": "column", "padding": ["xs", "md"], "align": "start",
             "background": "surface", "corner": "medium", "role": "button", "disabled": true,
             "kids": [{"k": "text", "axis": "column", "text": "Reset", "color": "text"}]}
          ]},
          {"k": "field", "axis": "column", "id": 1, "value": "", "placeholder": "Your name", "lines": 1},
          {"k": "picture", "axis": "column", "label": "A cat", "width": 64, "height": 48}
        ]}, "title": "Counter"}
    """.trimIndent()

    @Test
    fun the_counters_screen_reads_as_its_column() {
        val s = parseScreen(counter) as Screen.Drawn
        assertEquals("Counter", s.title)
        val root = s.root as Node.Box
        assertEquals("column", root.look.axis)
        assertEquals(Measure.Named("md"), root.look.gap)
        val title = root.kids[0] as Node.Text
        assertEquals("Counter", title.text)
        assertEquals(TextSize.Named("title"), title.look.size)
        assertEquals("bold", title.look.weight)
        val buttons = (root.kids[2] as Node.Box).kids.map { it as Node.Box }
        assertEquals(listOf(0, null), buttons.map { it.press })
        // Reset, at 0, can't be pressed.
        assertEquals(true, buttons[1].facts.disabled)
        assertEquals("button", buttons[0].facts.role)
        assertEquals(Tint.Named("accent"), buttons[0].look.background)
        assertEquals(Pair(Measure.Named("xs"), Measure.Named("md")), buttons[0].look.padding)
        assertEquals(Node.Field(1, null, "", "Your name", null, 1, Look()), root.kids[3])
        // A picture with nothing to draw yet is its label and size: an empty box.
        assertEquals(Node.Picture("A cat", Look(width = 64, height = 48)), root.kids[4])
    }

    @Test
    fun a_stopped_page_reads_as_its_sentence() {
        assertEquals(Screen.Stopped("This app crashed"), parseScreen("""{"stopped": "This app crashed"}"""))
    }

    @Test
    fun every_key_of_a_look_reads() {
        val s = parseScreen(
            """
            {"root": {"k": "box", "axis": "wrap", "gap": 6, "grow": true, "width": 120, "max_height": 300,
              "background": {"mix": ["surface", "accent", 0.25]},
              "gradient": {"linear": 90, "stops": [["accent", 0.0], ["#00000000", 1.0]]},
              "border": {"width": 1, "color": "border"}, "outline": {"width": 2, "color": "accent"},
              "corner": "round", "shadow": "md", "opacity": 0.5, "scroll": "vertical",
              "equal": true, "per_line": 3, "states": {"pressed": {"axis": "column", "background": "accent"}},
              "kids": [{"k": "text", "axis": "column", "text": "x", "size": {"pt": 18}, "font": "mono",
                "italic": true, "truncate": true, "place": "bottom_end"}]}}
            """.trimIndent(),
        ) as Screen.Drawn
        val box = s.root as Node.Box
        val l = box.look
        assertEquals(Measure.Px(6), l.gap)
        assertEquals(Triple(true, 120, 300), Triple(l.grow, l.width, l.maxHeight))
        assertEquals(Tint.Mix(Tint.Named("surface"), Tint.Named("accent"), 0.25f), l.background)
        assertEquals(Fill.Linear(90, listOf(Tint.Named("accent") to 0f, Tint.Raw(0x00000000) to 1f)), l.gradient)
        assertEquals(Line(1, Tint.Named("border")), l.border)
        assertEquals(Line(2, Tint.Named("accent")), l.outline)
        assertEquals(listOf("md", "vertical"), listOf(l.shadow, l.scroll))
        assertEquals(0.5f, l.opacity)
        assertEquals(Pair(true, 3), Pair(l.equal, l.perLine))
        assertEquals(Tint.Named("accent"), l.states["pressed"]?.background)
        val t = (box.kids[0] as Node.Text).look
        assertEquals(TextSize.Pt(18), t.size)
        assertEquals(listOf("mono", "bottom_end"), listOf(t.font, t.place))
        assertEquals(Pair(true, true), Pair(t.italic, t.truncate))
    }

    @Test
    fun menus_long_presses_enter_and_sliders_read_with_their_numbers() {
        val s = parseScreen(
            """
            {"root": {"k": "box", "axis": "column", "kids": [
              {"k": "box", "axis": "column", "press": 0, "context": 1, "kids": []},
              {"k": "box", "axis": "column", "menu": [{"label": "Open", "pick": 2}, {"separator": true},
                {"label": "Off", "disabled": true}], "kids": []},
              {"k": "field", "axis": "column", "id": 3, "submit": 4, "value": "", "placeholder": "",
               "label": "Name", "lines": 1},
              {"k": "slider", "axis": "column", "id": 5, "min": 0, "max": 10, "value": 3, "step": 2, "label": "Volume"},
              {"k": "box", "axis": "column", "role": "checkbox", "checked": true, "label": "Done", "kids": []}
            ]}}
            """.trimIndent(),
        ) as Screen.Drawn
        val kids = (s.root as Node.Box).kids
        assertEquals(Pair(0, 1), (kids[0] as Node.Box).let { it.press to it.context })
        assertEquals(listOf(Entry.Item("Open", 2), Entry.Separator, Entry.Item("Off", null)), (kids[1] as Node.Box).menu)
        val field = kids[2] as Node.Field
        assertEquals(listOf(3, 4), listOf(field.id, field.submit))
        assertEquals("Name", field.label)
        assertEquals(Node.Slider(5, 0, 10, 3, 2, "Volume", Look()), kids[3])
        assertEquals(Facts(role = "checkbox", label = "Done", checked = true), (kids[4] as Node.Box).facts)
    }

    @Test
    fun colours_resolve_in_the_theme_and_mix_as_on_the_desktop() {
        assertEquals(Colours.accent, colourOf(Tint.Named("accent")))
        assertEquals(Colours.dim, colourOf("text_dim"))
        // #rrggbbaa, as the bridge writes an app's own colour.
        assertEquals(Color(0x80112233), colourOf("#11223380"))
        assertNull(colourOf("#nonsense"))
        // Halfway from black to white: each channel rounded, as `ui/paint.la` does.
        val grey = colourOf(Tint.Mix(Tint.Raw(0xFF000000), Tint.Raw(0xFFFFFFFF), 0.5f))
        assertEquals(128, (grey.red * 255).toInt())
        assertEquals(Colours.accent, colourOf(Tint.Mix(Tint.Named("accent"), Tint.Named("text"), 0f)))
    }

    @Test
    fun sizes_corners_and_spacing_come_from_their_names() {
        assertEquals(Sizes.title, sizeOf(TextSize.Named("title")))
        assertEquals(Sizes.body, sizeOf(null))
        // A desktop point is Android's body over the desktop's 11.
        assertEquals((22 * Sizes.body.value / 11).sp, sizeOf(TextSize.Pt(22)))
        assertEquals((Sizes.body.value * 2).sp, sizeOf(TextSize.Rem(2f)))
        assertEquals(Sizes.cornerMedium, cornerOf(Measure.Named("medium")))
        assertEquals(999.dp, cornerOf(Measure.Named("round")))
        assertEquals(Sizes.spaceMd, spaceOf(Measure.Named("md")))
        assertEquals(7.dp, spaceOf(Measure.Px(7)))
    }

    @Test
    fun a_states_look_goes_over_the_boxs_own() {
        val own = Look(background = Tint.Named("surface"), color = Tint.Named("text"), corner = Measure.Named("medium"))
        val pressed = own.under(Look(background = Tint.Named("accent")))
        assertEquals(Tint.Named("accent"), pressed.background)
        assertEquals(Tint.Named("text"), pressed.color)
        assertEquals(own, own.under(null))
    }

    @Test
    fun a_typing_box_takes_the_apps_padding_corners_and_focus_look_else_rapidkois() {
        val field = """
            {"root": {"k": "field", "axis": "column", "id": 2, "value": "", "placeholder": "Search", "lines": 1,
              "padding": [10, 44], "corner": "round", "border": {"width": 2, "color": "border"},
              "states": {"focus": {"axis": "column", "border": {"width": 2, "color": "accent"}}}}}
        """.trimIndent()
        val look = ((parseScreen(field) as Screen.Drawn).root as Node.Field).look
        assertEquals(10.dp to 44.dp, fieldPadding(look))
        assertEquals(999.dp, fieldCorner(look))
        assertEquals(Line(2, Tint.Named("accent")), look.under(look.states["focus"]).border)
        // A typing box naming none of them is Rapidkoi's own.
        assertEquals(Sizes.spaceSm to Sizes.spaceMd, fieldPadding(Look()))
        assertEquals(Sizes.cornerMedium, fieldCorner(Look()))
    }
}
