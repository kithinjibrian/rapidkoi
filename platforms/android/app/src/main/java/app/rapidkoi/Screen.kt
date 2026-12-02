package app.rapidkoi

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import org.json.JSONObject

/**
 * An app's screen (PRP-082): the JSON the bridge writes from the tree core
 * read and checked, read into [Screen] and drawn with Compose in
 * Rapidkoi's theme. Only what the bridge writes is drawn; any other node
 * is nothing.
 */

/** What an app's page shows: its screen, or why it stopped, in core's words. */
sealed interface Screen {
    data class Drawn(val title: String?, val root: Node) : Screen

    data class Stopped(val why: String) : Screen
}

/** A spacing, padding or corner: one of Rapidkoi's names, or pixels. */
sealed interface Measure {
    data class Named(val name: String) : Measure

    data class Px(val px: Int) : Measure
}

/** A part of a screen. Colours are Rapidkoi's names or `#rrggbbaa`. */
sealed interface Node {
    /** A box of `kids` along `axis`; `press` its id when it can be pressed. */
    data class Box(
        val axis: String,
        val gap: Measure?,
        /** Vertical, then horizontal. */
        val padding: Pair<Measure, Measure>?,
        /** Its place in its parent: start, center, end, or stretch (the default). */
        val align: String?,
        val background: String?,
        val corner: Measure?,
        val role: String?,
        val disabled: Boolean,
        val press: Int?,
        /** Its texts' colour, unless a text gives its own. */
        val color: String?,
        val kids: List<Node>,
    ) : Node

    data class Text(val text: String, val size: String?, val weight: String?, val color: String?) : Node

    /** A typing box; `id` when the app listens to it. */
    data class Field(val id: Int?, val value: String, val placeholder: String) : Node

    /** Anything Android doesn't draw yet. */
    data object None : Node
}

/** The bridge's JSON as a screen. */
fun parseScreen(json: String): Screen {
    val o = JSONObject(json)
    if (o.has("stopped")) return Screen.Stopped(o.getString("stopped"))
    return Screen.Drawn(o.text("title"), nodeOf(o.getJSONObject("root")))
}

private fun nodeOf(o: JSONObject): Node = when (o.optString("k")) {
    "box" -> Node.Box(
        axis = o.optString("axis", "column"),
        gap = o.opt("gap")?.let(::measureOf),
        padding = o.optJSONArray("padding")?.let { Pair(measureOf(it.get(0)), measureOf(it.get(1))) },
        align = o.text("align"),
        background = o.text("background"),
        corner = o.opt("corner")?.let(::measureOf),
        role = o.text("role"),
        disabled = o.optBoolean("disabled", false),
        press = if (o.has("press")) o.getInt("press") else null,
        color = o.text("color"),
        kids = o.optJSONArray("kids")?.let { kids -> (0 until kids.length()).map { nodeOf(kids.getJSONObject(it)) } }
            ?: emptyList(),
    )
    "text" -> Node.Text(o.getString("text"), o.text("size"), o.text("weight"), o.text("color"))
    "field" -> Node.Field(if (o.has("id")) o.getInt("id") else null, o.getString("value"), o.getString("placeholder"))
    else -> Node.None
}

/** A string field, or null when it's missing. */
private fun JSONObject.text(key: String): String? = if (has(key)) getString(key) else null

private fun measureOf(v: Any): Measure = if (v is Number) Measure.Px(v.toInt()) else Measure.Named(v.toString())

/** One of Rapidkoi's colour names in the theme (any other name is text's, as on the desktop), or `#rrggbbaa`; null for a malformed one. */
fun colourOf(name: String): Color? {
    if (name.startsWith("#")) {
        val hex = name.drop(1)
        if (hex.length != 8 || hex.any { it !in "0123456789abcdefABCDEF" }) return null
        val rgba = hex.toLong(16)
        return Color(((rgba and 0xFF) shl 24) or (rgba shr 8))
    }
    return when (name) {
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
}

private fun spaceOf(m: Measure): Dp = when (m) {
    is Measure.Px -> m.px.dp
    is Measure.Named -> when (m.name) {
        "xs" -> Sizes.spaceXs
        "sm" -> Sizes.spaceSm
        "md" -> Sizes.spaceMd
        "lg" -> Sizes.spaceLg
        else -> Sizes.spaceXl
    }
}

private fun cornerOf(m: Measure): Dp = when (m) {
    is Measure.Px -> m.px.dp
    is Measure.Named -> when (m.name) {
        "small" -> Sizes.cornerSmall
        "medium" -> Sizes.cornerMedium
        "large" -> Sizes.cornerLarge
        // Round, whatever the box's size.
        else -> 999.dp
    }
}

private fun sizeOf(name: String?): TextUnit = when (name) {
    "title" -> Sizes.title
    "heading" -> Sizes.heading
    "small" -> Sizes.small
    else -> Sizes.body
}

private fun weightOf(name: String?): FontWeight = when (name) {
    "bold" -> FontWeight.Bold
    "medium" -> FontWeight.Medium
    else -> FontWeight.Normal
}

/** Tab `tab`'s screen, scrolling when it's taller than the page; or why its app stopped, centred. */
@Composable
fun AppScreen(tab: Int, screen: Screen, send: (Msg) -> Unit, modifier: Modifier) {
    when (screen) {
        is Screen.Stopped -> Box(modifier.padding(Sizes.spaceLg), contentAlignment = Alignment.Center) {
            Text(screen.why, color = Colours.text, fontSize = Sizes.body, textAlign = TextAlign.Center)
        }
        is Screen.Drawn -> Column(modifier.verticalScroll(rememberScrollState()).padding(Sizes.spaceLg)) {
            Draw(tab, screen.root, send, Colours.text, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun Draw(tab: Int, n: Node, send: (Msg) -> Unit, color: Color, modifier: Modifier) {
    when (n) {
        is Node.Box -> Boxed(tab, n, send, color, modifier)
        is Node.Text -> Text(
            n.text,
            modifier,
            color = n.color?.let(::colourOf) ?: color,
            fontSize = sizeOf(n.size),
            fontWeight = weightOf(n.weight),
        )
        is Node.Field -> Typing(tab, n, send, modifier)
        Node.None -> Unit
    }
}

@Composable
private fun Boxed(tab: Int, n: Node.Box, send: (Msg) -> Unit, color: Color, modifier: Modifier) {
    val shape = RoundedCornerShape(n.corner?.let(::cornerOf) ?: 0.dp)
    // The same chain whatever the box's state: when a press comes and goes
    // (Reset leaving 0), a chain changing shape left the background undrawn.
    val m = modifier
        .background(n.background?.let(::colourOf) ?: Color.Transparent, shape)
        .clickable(enabled = n.press != null, role = Role.Button) { n.press?.let { send(Msg.Press(tab, it)) } }
        // A box that can't be pressed now, such as Reset at 0, shows it.
        .alpha(if (n.disabled) 0.5f else 1f)
        .padding(
            vertical = n.padding?.let { spaceOf(it.first) } ?: 0.dp,
            horizontal = n.padding?.let { spaceOf(it.second) } ?: 0.dp,
        )
    val gap = n.gap?.let(::spaceOf) ?: 0.dp
    val inner = n.color?.let(::colourOf) ?: color
    if (n.axis == "row") {
        Row(m, horizontalArrangement = Arrangement.spacedBy(gap)) {
            for (k in n.kids) Draw(tab, k, send, inner, placed(k))
        }
    } else {
        // Layers, wrapping and fitting rows aren't drawn as such yet: a column.
        Column(m, verticalArrangement = Arrangement.spacedBy(gap)) {
            for (k in n.kids) Draw(tab, k, send, inner, placed(k))
        }
    }
}

/** A child's place across a column: a box fills it unless it says where it sits; a typing box fills it. */
private fun ColumnScope.placed(k: Node): Modifier = when {
    k is Node.Box -> when (k.align) {
        "start" -> Modifier.align(Alignment.Start)
        "center" -> Modifier.align(Alignment.CenterHorizontally)
        "end" -> Modifier.align(Alignment.End)
        else -> Modifier.fillMaxWidth()
    }
    k is Node.Field -> Modifier.fillMaxWidth()
    else -> Modifier
}

/** A child's place across a row. */
private fun RowScope.placed(k: Node): Modifier = when ((k as? Node.Box)?.align) {
    "center" -> Modifier.align(Alignment.CenterVertically)
    "end" -> Modifier.align(Alignment.Bottom)
    else -> Modifier
}

/** A typing box: what's typed is kept here as it's typed, and sent to the app. */
@Composable
private fun Typing(tab: Int, n: Node.Field, send: (Msg) -> Unit, modifier: Modifier) {
    var text by remember(tab, n.id) { mutableStateOf(n.value) }
    BasicTextField(
        value = text,
        onValueChange = { typed ->
            text = typed
            n.id?.let { send(Msg.Change(tab, it, typed)) }
        },
        enabled = n.id != null,
        singleLine = true,
        textStyle = TextStyle(color = Colours.text, fontSize = Sizes.body),
        cursorBrush = SolidColor(Colours.accent),
        modifier = modifier,
        decorationBox = { field ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(Sizes.touch)
                    .background(Colours.control, RoundedCornerShape(Sizes.cornerMedium))
                    .padding(horizontal = Sizes.spaceMd),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (text.isEmpty()) Text(n.placeholder, color = Colours.faint, fontSize = Sizes.body)
                field()
            }
        },
    )
}
