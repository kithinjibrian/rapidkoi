package app.rapidkoi

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/**
 * Rapidkoi's names in an app's look, resolved in the theme (PRP-087), as
 * the desktop's `ui/paint.la` resolves them: colours, spacing, corners,
 * text sizes, weights, fonts and shadows. Only Kotlin knows the theme, so
 * names and mixes are resolved here, never in core.
 */

/** One of Rapidkoi's colour names in the theme; any other name is text's, as on the desktop. */
fun named(name: String): Color = when (name) {
    "background" -> Colours.page
    "surface" -> Colours.control
    "text_dim" -> Colours.dim
    "accent" -> Colours.accent
    "on_accent" -> Colours.onAccent
    "border" -> Colours.edge
    "danger" -> Colours.danger
    "on_danger" -> Colours.onDanger
    "caution" -> Colours.caution
    else -> Colours.text
}

/** A colour in the theme; a mix moves each channel of the first towards the second's, rounded, as the desktop does. */
fun colourOf(t: Tint): Color = when (t) {
    is Tint.Named -> named(t.name)
    is Tint.Raw -> Color(t.argb)
    is Tint.Mix -> {
        val a = colourOf(t.a)
        val b = colourOf(t.b)
        fun step(p: Float, q: Float): Float = ((p * 255 + (q - p) * 255 * t.t).roundToInt().coerceIn(0, 255)) / 255f
        Color(step(a.red, b.red), step(a.green, b.green), step(a.blue, b.blue), step(a.alpha, b.alpha))
    }
}

/** A colour as the bridge writes it, a name or `#rrggbbaa`, in the theme; null for a malformed one. */
fun colourOf(name: String): Color? =
    if (name.startsWith("#")) rgbaOf(name)?.let { Color(it) } else named(name)

/** A gap or padding: a spacing token, or pixels as dp. */
fun spaceOf(m: Measure): Dp = when (m) {
    is Measure.Px -> m.px.dp
    is Measure.Named -> when (m.name) {
        "xs" -> Sizes.spaceXs
        "sm" -> Sizes.spaceSm
        "md" -> Sizes.spaceMd
        "lg" -> Sizes.spaceLg
        else -> Sizes.spaceXl
    }
}

/** A typing box's padding, down and across: the app's, or Rapidkoi's own (`sm` by `md`) where it names none. */
fun fieldPadding(l: Look): Pair<Dp, Dp> =
    (l.padding?.first?.let(::spaceOf) ?: Sizes.spaceSm) to (l.padding?.second?.let(::spaceOf) ?: Sizes.spaceMd)

/** A typing box's corner: the app's, or Rapidkoi's `medium`. */
fun fieldCorner(l: Look): Dp = l.corner?.let(::cornerOf) ?: Sizes.cornerMedium

/** A corner: `small`, `medium`, `large`, or `round` whatever the box's size. */
fun cornerOf(m: Measure): Dp = when (m) {
    is Measure.Px -> m.px.dp
    is Measure.Named -> when (m.name) {
        "small" -> Sizes.cornerSmall
        "medium" -> Sizes.cornerMedium
        "large" -> Sizes.cornerLarge
        else -> 999.dp
    }
}

/**
 * A text size. Points are the desktop's, at Android's body: the desktop's
 * body is 11 points and Android's [Sizes.body], so a point is that much
 * larger here, as `title` and `heading` are.
 */
fun sizeOf(s: TextSize?): TextUnit = when (s) {
    null -> Sizes.body
    is TextSize.Pt -> (s.pt * Sizes.body.value / DESKTOP_BODY_PT).sp
    is TextSize.Rem -> (Sizes.body.value * s.rem).sp
    is TextSize.Named -> when (s.name) {
        "title" -> Sizes.title
        "heading" -> Sizes.heading
        "small" -> Sizes.small
        else -> Sizes.body
    }
}

/** The desktop's body size in points (`ui/tokens.la`). */
private const val DESKTOP_BODY_PT = 11f

fun weightOf(name: String?): FontWeight = when (name) {
    "bold" -> FontWeight.Bold
    "medium" -> FontWeight.Medium
    else -> FontWeight.Normal
}

fun fontOf(name: String?): FontFamily = when (name) {
    "mono" -> FontFamily.Monospace
    "serif" -> FontFamily.Serif
    "sans" -> FontFamily.SansSerif
    else -> FontFamily.Default
}

/** A shadow's depth: `sm`, `md` or `lg`; none for anything else. */
fun shadowOf(name: String?): Dp = when (name) {
    "sm" -> 2.dp
    "md" -> 6.dp
    "lg" -> 12.dp
    else -> 0.dp
}

/** `l` with every key `over` sets taking its place: a state's look over a box's own. */
fun Look.under(over: Look?): Look = if (over == null) this else copy(
    gap = over.gap ?: gap,
    padding = over.padding ?: padding,
    width = over.width ?: width,
    height = over.height ?: height,
    background = over.background ?: background,
    color = over.color ?: color,
    border = over.border ?: border,
    corner = over.corner ?: corner,
    outline = over.outline ?: outline,
    shadow = over.shadow ?: shadow,
    opacity = over.opacity ?: opacity,
    size = over.size ?: size,
    weight = over.weight ?: weight,
    font = over.font ?: font,
    italic = italic || over.italic,
)
