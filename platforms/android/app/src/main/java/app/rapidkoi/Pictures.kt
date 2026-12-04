package app.rapidkoi

import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import com.caverock.androidsvg.PreserveAspectRatio
import com.caverock.androidsvg.RenderOptions
import com.caverock.androidsvg.SVG
import com.caverock.androidsvg.SVGParseException
import kotlin.math.roundToInt

/*
 * Apps' pictures and icons (PRP-088): their bytes come from core (a
 * picture from the app's bundle, an app's icon), are decoded once, off the
 * screen's thread, and drawn here. A PNG or JPEG is a bitmap; anything
 * else is an SVG, as the bundle's rules allow no other, drawn by AndroidSVG
 * at its box's size, with no file or network reachable from it.
 */

/** A picture decoded once, for the screen to draw. */
sealed interface Drawing {
    class Bitmap(val image: ImageBitmap) : Drawing

    class Vector(val svg: SVG) : Drawing

    /** It couldn't be decoded: Rapidkoi's broken-picture mark. */
    data object Broken : Drawing
}

/**
 * The decoded pictures, by key ([pictureKey], [iconKey]): written on the
 * main thread only, so the screen redraws when one arrives.
 */
class Decoded {
    val drawings = mutableStateMapOf<String, Drawing>()
    private val main = Handler(Looper.getMainLooper())

    /** From any thread: `d` under `key`. */
    fun put(key: String, d: Drawing) {
        main.post { drawings[key] = d }
    }

    /** From any thread: nothing under `key`. */
    fun remove(key: String) {
        main.post { drawings.remove(key) }
    }

    /** From any thread: of the keys starting with `prefix`, only those in `keep` stay. */
    fun keepOnly(prefix: String, keep: Set<String>) {
        main.post { drawings.keys.filter { it.startsWith(prefix) && it !in keep }.forEach { drawings.remove(it) } }
    }
}

/** The decoded pictures, as the activity provides them from [Apps]. */
val LocalDecoded = staticCompositionLocalOf<Decoded> { error("no pictures provided") }

/** Tab `tab`'s pictures' keys start with this. */
fun tabPrefix(tab: Int): String = "$tab\u0000"

/** A picture's key on tab `tab`: its source and colour, so each is decoded once. */
fun pictureKey(tab: Int, src: String, color: Tint?): String = "${tabPrefix(tab)}$src\u0000${color ?: ""}"

/** The icon's key of the app at `host`. */
fun iconKey(host: String): String = "icon\u0000$host"

/** Every picture in `n`, in reading order. */
fun picturesOf(n: Node): List<Node.Picture> = when (n) {
    is Node.Picture -> listOf(n)
    is Node.Box -> n.kids.flatMap(::picturesOf)
    else -> emptyList()
}

/** Whether `b` starts as a PNG or a JPEG does. */
fun isBitmap(b: ByteArray): Boolean {
    val png = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte())
    val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())
    return b.size >= png.size && b.copyOf(png.size).contentEquals(png) ||
        b.size >= jpeg.size && b.copyOf(jpeg.size).contentEquals(jpeg)
}

/** A colour as an SVG writes it, as the desktop does: `#rrggbb`, or `rgba(…)` when it's see-through. */
fun svgColour(c: Color): String {
    fun channel(x: Float): Int = (x * 255).roundToInt().coerceIn(0, 255)
    val (r, g, b, a) = listOf(c.red, c.green, c.blue, c.alpha).map(::channel)
    if (a >= 255) return "#%02x%02x%02x".format(r, g, b)
    // Three decimals are enough to tell all 256 steps apart.
    val thousandths = (a * 1000 + 127) / 255
    return "rgba($r,$g,$b,0.%03d)".format(thousandths)
}

/** An SVG's text drawn in `c`: `currentColor` is `c`, as on the desktop. */
fun coloured(svg: String, c: Color): String = svg.replace("currentColor", svgColour(c))

/** The halving that brings a `w` by `h` picture within `max` pixels a side. */
fun sampleSize(w: Int, h: Int, max: Int): Int {
    var s = 1
    while (w / s > max || h / s > max) s *= 2
    return s
}

/** The longest side a bitmap is decoded at: more than any phone's box needs. */
private const val MAX_SIDE = 2048

/** Decodes `bytes`, an SVG in `colour` when it has one. Off the screen's thread: it can take a while. */
fun decode(bytes: ByteArray, colour: Color?): Drawing = try {
    if (isBitmap(bytes)) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, MAX_SIDE) }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.let { Drawing.Bitmap(it.asImageBitmap()) } ?: Drawing.Broken
    } else {
        val text = bytes.toString(Charsets.UTF_8)
        val svg = SVG.getFromString(if (colour != null) coloured(text, colour) else text)
        // Drawn at its box's size: one with no viewBox scales by its own
        // size, and its own width and height give way to the box's, or it
        // would be drawn at them and cropped.
        if (svg.documentViewBox == null && svg.documentWidth > 0 && svg.documentHeight > 0) {
            svg.setDocumentViewBox(0f, 0f, svg.documentWidth, svg.documentHeight)
        }
        if (svg.documentViewBox != null) {
            svg.setDocumentWidth("100%")
            svg.setDocumentHeight("100%")
        }
        Drawing.Vector(svg)
    }
} catch (e: SVGParseException) {
    Drawing.Broken
} catch (e: IllegalArgumentException) {
    Drawing.Broken
}

/** A decoded picture filling its box: all of it inside (contain), or the whole box, cropped (`cover`). */
@Composable
fun DrawingView(d: Drawing, cover: Boolean, modifier: Modifier = Modifier) {
    when (d) {
        is Drawing.Bitmap -> Image(
            d.image,
            contentDescription = null,
            contentScale = if (cover) ContentScale.Crop else ContentScale.Fit,
            modifier = modifier.fillMaxSize(),
        )
        is Drawing.Vector -> Canvas(modifier.fillMaxSize().clipToBounds()) {
            val fit = if (cover) PreserveAspectRatio.FULLSCREEN else PreserveAspectRatio.LETTERBOX
            drawIntoCanvas { c ->
                d.svg.renderToCanvas(
                    c.nativeCanvas,
                    RenderOptions().viewPort(0f, 0f, size.width, size.height).preserveAspectRatio(fit),
                )
            }
        }
        Drawing.Broken -> Icon(
            painterResource(R.drawable.ic_broken_picture),
            contentDescription = null,
            tint = Colours.dim,
            modifier = modifier.fillMaxSize(),
        )
    }
}

/**
 * What a screen's picture shows in its box: its drawing, an app's letter
 * mark, Rapidkoi's broken-picture mark when it can't be shown, or nothing
 * while it comes, so nothing moves when it arrives.
 */
@Composable
fun PictureContent(n: Node.Picture, d: Drawing?) {
    when {
        n.letter != null -> LetterMark(n.letter)
        n.broken -> DrawingView(Drawing.Broken, n.cover)
        d != null -> DrawingView(d, n.cover)
    }
}

/**
 * Rapidkoi's mark for an app without an icon, as the desktop draws it:
 * its letter in white on a rounded square of a publisher colour chosen by
 * the letter, so an app keeps its colour.
 */
@Composable
fun LetterMark(letter: String) {
    val first = letter.toByteArray().firstOrNull()?.toInt()?.and(0xFF) ?: 0
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            // The desktop's 18 of 64.
            .background(Colours.publishers[first % Colours.publishers.size], RoundedCornerShape(percent = 28)),
        contentAlignment = Alignment.Center,
    ) {
        // The desktop's 30 of 64.
        val size = with(LocalDensity.current) { (minOf(maxWidth, maxHeight) * 0.47f).toSp() }
        Text(letter, color = Color.White, fontWeight = FontWeight.Bold, fontSize = size)
    }
}
