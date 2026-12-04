package app.rapidkoi

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Reading a screen's pictures, and what's decided before one is decoded, with no device. */
class PicturesTest {
    private val screen = """
        {"root": {"k": "box", "axis": "column", "kids": [
          {"k": "picture", "axis": "column", "p": 0, "src": "asset:add.svg", "fit": "cover", "tint": "accent"},
          {"k": "box", "axis": "row", "kids": [
            {"k": "picture", "axis": "column", "letter": "C"},
            {"k": "picture", "axis": "column", "label": "A cat"},
            {"k": "picture", "axis": "column", "broken": true}
          ]}
        ]}}
    """.trimIndent()

    @Test
    fun a_screens_pictures_read_in_order_with_their_number_letter_fit_colour_or_broken() {
        val s = parseScreen(screen) as Screen.Drawn
        val pics = picturesOf(s.root)
        assertEquals(4, pics.size)
        assertEquals(
            Node.Picture(null, Look(), p = 0, src = "asset:add.svg", cover = true, color = Tint.Named("accent")),
            pics[0],
        )
        assertEquals(Node.Picture(null, Look(), letter = "C"), pics[1])
        assertEquals(Node.Picture("A cat", Look()), pics[2])
        assertEquals(Node.Picture(null, Look(), broken = true), pics[3])
    }

    @Test
    fun a_png_or_jpeg_is_a_bitmap_and_anything_else_an_svg() {
        assertTrue(isBitmap(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D)))
        assertTrue(isBitmap(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())))
        assertFalse(isBitmap("<svg xmlns='http://www.w3.org/2000/svg'/>".toByteArray()))
        assertFalse(isBitmap(byteArrayOf(0x89.toByte())))
    }

    @Test
    fun an_svgs_colour_is_written_as_the_desktop_writes_it() {
        assertEquals("#ff7700", svgColour(Colours.accent))
        assertEquals("rgba(232,232,232,0.549)", svgColour(Colours.dim))
        assertEquals(
            "<path fill=\"#ff7700\" stroke=\"#ff7700\"/>",
            coloured("<path fill=\"currentColor\" stroke=\"currentColor\"/>", Color(0xFFFF7700)),
        )
    }

    @Test
    fun a_big_picture_is_halved_until_it_fits() {
        assertEquals(1, sampleSize(2048, 1000, 2048))
        assertEquals(2, sampleSize(4096, 4096, 2048))
        assertEquals(4, sampleSize(100, 8192, 2048))
    }

    @Test
    fun each_tab_source_and_colour_is_its_own_picture() {
        val plain = pictureKey(1, "asset:add.svg", null)
        assertNotEquals(plain, pictureKey(2, "asset:add.svg", null))
        assertNotEquals(plain, pictureKey(1, "asset:add.svg", Tint.Named("accent")))
        assertTrue(plain.startsWith(tabPrefix(1)))
        assertFalse(pictureKey(11, "a", null).startsWith(tabPrefix(1)))
    }
}
