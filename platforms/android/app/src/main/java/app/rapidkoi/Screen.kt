package app.rapidkoi

import org.json.JSONArray
import org.json.JSONObject

/**
 * An app's screen (PRP-082, PRP-087): the JSON the bridge writes from the
 * tree core read and checked, read into [Screen]. Drawing it is `Draw.kt`;
 * resolving Rapidkoi's names in the theme is `Looks.kt`. Every node and
 * style contract 11 has is here, but a picture's bytes (DECISION-116).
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

/** A colour: one of Rapidkoi's names, the app's own (ARGB), or the first moved towards the second by `t`. */
sealed interface Tint {
    data class Named(val name: String) : Tint

    data class Raw(val argb: Long) : Tint

    data class Mix(val a: Tint, val b: Tint, val t: Float) : Tint
}

/** A border or outline: its width in pixels and its colour. */
data class Line(val width: Int, val color: Tint)

/** A gradient over a box's background, through its stops (a colour and its place, 0 to 1). */
sealed interface Fill {
    val stops: List<Pair<Tint, Float>>

    /** Along an angle in degrees: 0 up, 90 right. */
    data class Linear(val degrees: Int, override val stops: List<Pair<Tint, Float>>) : Fill

    /** Out from an ellipse: its centre and radii as fractions of the box. */
    data class Ellipse(
        val x: Float,
        val y: Float,
        val across: Float,
        val down: Float,
        override val stops: List<Pair<Tint, Float>>,
    ) : Fill
}

/** A text size: one of Rapidkoi's names, points, or a multiple of the body size. */
sealed interface TextSize {
    data class Named(val name: String) : TextSize

    data class Pt(val pt: Int) : TextSize

    data class Rem(val rem: Float) : TextSize
}

/** A node's look, every key as contract 11 names it; null or false when the app didn't set it. */
data class Look(
    val axis: String = "column",
    val gap: Measure? = null,
    /** Vertical, then horizontal. */
    val padding: Pair<Measure, Measure>? = null,
    /** Its place across its parent: start, center, end or stretch. */
    val align: String? = null,
    val grow: Boolean = false,
    val width: Int? = null,
    val height: Int? = null,
    val minWidth: Int? = null,
    val maxWidth: Int? = null,
    val minHeight: Int? = null,
    val maxHeight: Int? = null,
    val background: Tint? = null,
    val gradient: Fill? = null,
    val color: Tint? = null,
    val border: Line? = null,
    val corner: Measure? = null,
    val outline: Line? = null,
    val shadow: String? = null,
    val opacity: Float? = null,
    val size: TextSize? = null,
    val weight: String? = null,
    val font: String? = null,
    val italic: Boolean = false,
    val truncate: Boolean = false,
    /** vertical, horizontal or both. */
    val scroll: String? = null,
    /** A layer's place on its base. */
    val place: String? = null,
    val equal: Boolean = false,
    val perLine: Int? = null,
    /** The looks of `pressed`, `focus`, `disabled` and `checked`, drawn over this one. */
    val states: Map<String, Look> = emptyMap(),
)

/** What a screen reader is told about a node. */
data class Facts(
    val role: String? = null,
    val label: String? = null,
    val checked: Boolean? = null,
    val selected: Boolean? = null,
    val disabled: Boolean = false,
)

/** One entry of a box's menu: an item, with its number when it can be picked, or a separator. */
sealed interface Entry {
    data class Item(val label: String, val pick: Int?) : Entry

    data object Separator : Entry
}

/** A part of a screen. The numbers are what the app is sent back (`Msg.Press` and the rest). */
sealed interface Node {
    /** A box of `kids`; `press`, `context` (its long-press) and `menu` when it answers them. */
    data class Box(
        val look: Look,
        val facts: Facts,
        val press: Int?,
        val context: Int?,
        val menu: List<Entry>?,
        val kids: List<Node>,
    ) : Node

    data class Text(val text: String, val look: Look, val facts: Facts) : Node

    /** A typing box; `id` when the app listens to it, `submit` for Enter on one line. */
    data class Field(
        val id: Int?,
        val submit: Int?,
        val value: String,
        val placeholder: String,
        val label: String?,
        val lines: Int,
        val look: Look,
    ) : Node

    /** A slider; `id` when the app listens to it. */
    data class Slider(
        val id: Int?,
        val min: Int,
        val max: Int,
        val value: Int,
        val step: Int,
        val label: String,
        val look: Look,
    ) : Node

    /**
     * A picture in its box: its bytes by number `p` and named `src`, or an
     * app's `letter` when Rapidkoi holds no icon for it, or `broken` when it
     * can't be shown, or none of them yet;
     * `cover` crops to fill the box, and `color` (the JSON's `tint`) tints an SVG.
     */
    data class Picture(
        val label: String?,
        val look: Look,
        val p: Int? = null,
        val src: String? = null,
        val letter: String? = null,
        val broken: Boolean = false,
        val cover: Boolean = false,
        val color: Tint? = null,
    ) : Node

    /** A kind Rapidkoi doesn't draw. */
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
        look = lookOf(o),
        facts = factsOf(o),
        press = o.number("press"),
        context = o.number("context"),
        menu = o.optJSONArray("menu")?.let { a -> objects(a).map(::entryOf) },
        kids = o.optJSONArray("kids")?.let { a -> objects(a).map(::nodeOf) } ?: emptyList(),
    )
    "text" -> Node.Text(o.getString("text"), lookOf(o), factsOf(o))
    "field" -> Node.Field(
        id = o.number("id"),
        submit = o.number("submit"),
        value = o.getString("value"),
        placeholder = o.optString("placeholder", ""),
        label = o.text("label"),
        lines = o.optInt("lines", 1),
        look = lookOf(o),
    )
    "slider" -> Node.Slider(
        id = o.number("id"),
        min = o.getInt("min"),
        max = o.getInt("max"),
        value = o.getInt("value"),
        step = o.optInt("step", 1),
        label = o.getString("label"),
        look = lookOf(o),
    )
    "picture" -> Node.Picture(
        label = o.text("label"),
        look = lookOf(o),
        p = o.number("p"),
        src = o.text("src"),
        letter = o.text("letter"),
        broken = o.optBoolean("broken"),
        cover = o.optString("fit") == "cover",
        color = if (o.has("tint")) tintOf(o.get("tint")) else null,
    )
    else -> Node.None
}

private fun entryOf(o: JSONObject): Entry =
    if (o.optBoolean("separator", false)) Entry.Separator else Entry.Item(o.getString("label"), o.number("pick"))

private fun factsOf(o: JSONObject) = Facts(
    role = o.text("role"),
    label = o.text("label"),
    checked = if (o.has("checked")) o.getBoolean("checked") else null,
    selected = if (o.has("selected")) o.getBoolean("selected") else null,
    disabled = o.optBoolean("disabled", false),
)

/** A look from the keys the bridge writes on a node, or in a state's object. */
fun lookOf(o: JSONObject): Look = Look(
    axis = o.optString("axis", "column"),
    gap = o.opt("gap")?.let(::measureOf),
    padding = o.optJSONArray("padding")?.let { Pair(measureOf(it.get(0)), measureOf(it.get(1))) },
    align = o.text("align"),
    grow = o.optBoolean("grow", false),
    width = o.number("width"),
    height = o.number("height"),
    minWidth = o.number("min_width"),
    maxWidth = o.number("max_width"),
    minHeight = o.number("min_height"),
    maxHeight = o.number("max_height"),
    background = o.opt("background")?.let(::tintOf),
    gradient = o.optJSONObject("gradient")?.let(::fillOf),
    color = o.opt("color")?.let(::tintOf),
    border = o.optJSONObject("border")?.let(::lineOf),
    corner = o.opt("corner")?.let(::measureOf),
    outline = o.optJSONObject("outline")?.let(::lineOf),
    shadow = o.text("shadow"),
    opacity = if (o.has("opacity")) o.getDouble("opacity").toFloat() else null,
    size = o.opt("size")?.let(::textSizeOf),
    weight = o.text("weight"),
    font = o.text("font"),
    italic = o.optBoolean("italic", false),
    truncate = o.optBoolean("truncate", false),
    scroll = o.text("scroll"),
    place = o.text("place"),
    equal = o.optBoolean("equal", false),
    perLine = o.number("per_line"),
    states = o.optJSONObject("states")?.let { s -> s.keys().asSequence().associateWith { lookOf(s.getJSONObject(it)) } }
        ?: emptyMap(),
)

/** A colour as the bridge writes it: a name, `#rrggbbaa`, or `{"mix": [a, b, t]}`; a malformed one is the text colour. */
fun tintOf(v: Any): Tint = when {
    v is JSONObject && v.has("mix") -> v.getJSONArray("mix").let {
        Tint.Mix(tintOf(it.get(0)), tintOf(it.get(1)), it.getDouble(2).toFloat())
    }
    v is String && v.startsWith("#") -> rgbaOf(v)?.let { Tint.Raw(it) } ?: Tint.Named("text")
    else -> Tint.Named(v.toString())
}

/** `#rrggbbaa` as ARGB; null for anything else. */
fun rgbaOf(hex: String): Long? {
    val h = hex.drop(1)
    if (h.length != 8 || h.any { it !in "0123456789abcdefABCDEF" }) return null
    val rgba = h.toLong(16)
    return ((rgba and 0xFF) shl 24) or (rgba shr 8)
}

private fun fillOf(o: JSONObject): Fill {
    val stops = objectsOrArrays(o.getJSONArray("stops")).map { s -> Pair(tintOf(s.get(0)), s.getDouble(1).toFloat()) }
    return if (o.has("linear")) {
        Fill.Linear(o.getInt("linear"), stops)
    } else {
        val e = o.getJSONArray("ellipse")
        Fill.Ellipse(
            e.getDouble(0).toFloat(),
            e.getDouble(1).toFloat(),
            e.getDouble(2).toFloat(),
            e.getDouble(3).toFloat(),
            stops,
        )
    }
}

private fun lineOf(o: JSONObject) = Line(o.getInt("width"), tintOf(o.get("color")))

private fun textSizeOf(v: Any): TextSize = when {
    v is JSONObject && v.has("pt") -> TextSize.Pt(v.getInt("pt"))
    v is JSONObject && v.has("rem") -> TextSize.Rem(v.getDouble("rem").toFloat())
    else -> TextSize.Named(v.toString())
}

private fun measureOf(v: Any): Measure = if (v is Number) Measure.Px(v.toInt()) else Measure.Named(v.toString())

/** A string field, or null when it's missing. */
private fun JSONObject.text(key: String): String? = if (has(key)) getString(key) else null

/** A whole-number field, or null when it's missing. */
private fun JSONObject.number(key: String): Int? = if (has(key)) getInt(key) else null

private fun objects(a: JSONArray): List<JSONObject> = (0 until a.length()).map { a.getJSONObject(it) }

private fun objectsOrArrays(a: JSONArray): List<JSONArray> = (0 until a.length()).map { a.getJSONArray(it) }
