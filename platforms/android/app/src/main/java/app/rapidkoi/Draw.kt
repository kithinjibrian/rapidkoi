package app.rapidkoi

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * An app's screen drawn with Compose in Rapidkoi's theme (PRP-082,
 * PRP-087), as contract 11 says and the desktop draws it. Rapidkoi never
 * scrolls the page: what the app marks `scroll` scrolls, and what doesn't
 * fit is cut off.
 */

/**
 * Tab `tab`'s screen, filling the page exactly and cut to it, as on the
 * desktop: the app keeps its own margins. Or why its app stopped, centred.
 */
@Composable
fun AppScreen(tab: Int, screen: Screen, send: (Msg) -> Unit, modifier: Modifier) {
    when (screen) {
        is Screen.Stopped -> Box(modifier.padding(Sizes.spaceLg), contentAlignment = Alignment.Center) {
            Text(screen.why, color = Colours.text, fontSize = Sizes.body, textAlign = TextAlign.Center)
        }
        is Screen.Drawn -> Box(modifier.clipToBounds()) {
            Draw(tab, screen.root, send, Colours.text, Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun Draw(tab: Int, n: Node, send: (Msg) -> Unit, color: Color, modifier: Modifier) {
    when (n) {
        is Node.Box -> Boxed(tab, n, send, color, modifier)
        is Node.Text -> Words(n, color, modifier)
        is Node.Field -> Typing(tab, n, send, modifier)
        is Node.Slider -> Sliding(tab, n, send, modifier)
        is Node.Picture -> Pictured(tab, n, modifier)
        Node.None -> Unit
    }
}

/**
 * A picture in its box, which its look sizes, rounds and borders whether
 * it's drawn yet or not: its bytes decoded on the app's thread, by key.
 */
@Composable
private fun Pictured(tab: Int, n: Node.Picture, modifier: Modifier) {
    val shape = RoundedCornerShape(n.look.corner?.let(::cornerOf) ?: 0.dp)
    var m = sized(n.look, modifier).clip(shape).background(n.look.background?.let(::colourOf) ?: Color.Transparent)
    n.look.border?.let { b -> m = m.border(BorderStroke(b.width.dp, colourOf(b.color)), shape) }
    val drawn = n.src?.let { LocalDecoded.current.drawings[pictureKey(tab, it, n.color)] }
    Box(m.semantics { n.label?.let { contentDescription = it } }) { PictureContent(n, drawn) }
}

/** A node's sizes and opacity. */
private fun sized(l: Look, m: Modifier): Modifier {
    var out = m
    l.width?.let { out = out.width(it.dp) }
    l.height?.let { out = out.height(it.dp) }
    if (l.minWidth != null || l.maxWidth != null) {
        out = out.widthIn(l.minWidth?.dp ?: Dp.Unspecified, l.maxWidth?.dp ?: Dp.Unspecified)
    }
    if (l.minHeight != null || l.maxHeight != null) {
        out = out.heightIn(l.minHeight?.dp ?: Dp.Unspecified, l.maxHeight?.dp ?: Dp.Unspecified)
    }
    l.opacity?.let { out = out.alpha(it) }
    return out
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Boxed(tab: Int, n: Node.Box, send: (Msg) -> Unit, color: Color, modifier: Modifier) {
    val touches = remember { MutableInteractionSource() }
    val pressed by touches.collectIsPressedAsState()
    val focused by touches.collectIsFocusedAsState()
    var menuOpen by remember(tab, n.menu) { mutableStateOf(false) }
    // A state's look goes over the box's own: disabled, then checked,
    // focus and pressed, the last on top.
    val look = n.look
        .under(n.look.states["disabled"].takeIf { n.facts.disabled })
        .under(n.look.states["checked"].takeIf { n.facts.checked == true })
        .under(n.look.states["focus"].takeIf { focused })
        .under(n.look.states["pressed"].takeIf { pressed })
    val shape = RoundedCornerShape(look.corner?.let(::cornerOf) ?: 0.dp)
    val holds = n.context != null || n.menu != null
    // Its place in its parent goes on the outer box below, its parent's
    // child; the rest, here, fills that box.
    var m = sized(look, Modifier)
    shadowOf(look.shadow).takeIf { it > 0.dp }?.let { m = m.shadow(it, shape) }
    look.outline?.let { o -> m = m.drawBehind { outline(o, look) } }
    m = m.clip(shape).background(look.background?.let(::colourOf) ?: Color.Transparent)
    look.gradient?.let { g -> m = m.drawBehind { gradient(g) } }
    look.border?.let { b -> m = m.border(BorderStroke(b.width.dp, colourOf(b.color)), shape) }
    // Only a box that can be pressed takes touches: a disabled clickable
    // still swallows them, so a card's inner boxes kept its press from it.
    val interactive = n.press != null || holds
    if (interactive) {
        m = m.combinedClickable(
            interactionSource = touches,
            indication = null,
            role = if (n.press != null) Role.Button else null,
            onClick = { n.press?.let { send(Msg.Press(tab, it)) } },
            onLongClick = when {
                n.context != null -> { { send(Msg.LongPress(tab, n.context)) } }
                n.menu != null -> { { menuOpen = true } }
                else -> null
            },
        )
    }
    m = m.semantics { told(n.facts) }
    // A box that can't be pressed now, such as Reset at 0, shows it.
    if (n.facts.disabled && n.look.states["disabled"] == null) m = m.alpha(0.5f)
    when (look.scroll) {
        "vertical" -> m = m.verticalScroll(rememberScrollState())
        "horizontal" -> m = m.horizontalScroll(rememberScrollState())
        "both" -> m = m.verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState())
    }
    m = m.padding(
        vertical = look.padding?.let { spaceOf(it.first) } ?: 0.dp,
        horizontal = look.padding?.let { spaceOf(it.second) } ?: 0.dp,
    )
    val gap = look.gap?.let(::spaceOf) ?: 0.dp
    val inner = look.color?.let(::colourOf) ?: color
    // Made again when a press comes or goes (Reset leaving 0): a chain
    // changing shape in place left the background undrawn.
    key(interactive) {
        Box(modifier, propagateMinConstraints = true) {
            when (n.look.axis) {
                "row" -> Row(m, horizontalArrangement = Arrangement.spacedBy(gap)) {
                    for (k in n.kids) Draw(tab, k, send, inner, placed(k))
                }
                "layers" -> Box(m) {
                    n.kids.forEachIndexed { i, k -> Draw(tab, k, send, inner, if (i == 0) Modifier else layered(k)) }
                }
                "wrap" -> Wrap(gap, n.look.perLine, n.look.equal, fit = false, m) {
                    for (k in n.kids) Draw(tab, k, send, inner, Modifier)
                }
                "fit" -> Wrap(gap, null, false, fit = true, m) {
                    for (k in n.kids) Draw(tab, k, send, inner, Modifier)
                }
                else -> Column(m, verticalArrangement = Arrangement.spacedBy(gap)) {
                    for (k in n.kids) Draw(tab, k, send, inner, placed(k))
                }
            }
            n.menu?.let { entries -> Menu(entries, menuOpen, { menuOpen = false }) { send(Msg.LongPress(tab, it)) } }
        }
    }
}

/** A box's menu, in the sidebar menu's colours: picking an item sends its number; a disabled one can't be picked. */
@Composable
private fun Menu(entries: List<Entry>, open: Boolean, close: () -> Unit, pick: (Int) -> Unit) {
    DropdownMenu(
        expanded = open,
        onDismissRequest = close,
        containerColor = Colours.frame,
        shape = RoundedCornerShape(Sizes.cornerLarge),
        border = BorderStroke(1.dp, Colours.edge),
    ) {
        for (e in entries) {
            when (e) {
                Entry.Separator -> HorizontalDivider(color = Colours.edge)
                is Entry.Item -> DropdownMenuItem(
                    text = {
                        Text(e.label, color = if (e.pick != null) Colours.text else Colours.faint, fontSize = Sizes.body)
                    },
                    enabled = e.pick != null,
                    onClick = {
                        close()
                        e.pick?.let(pick)
                    },
                )
            }
        }
    }
}

/** What a screen reader hears of a node: its role, label, checked and selected. */
private fun androidx.compose.ui.semantics.SemanticsPropertyReceiver.told(f: Facts) {
    when (f.role) {
        "button" -> role = Role.Button
        "checkbox" -> role = Role.Checkbox
        "switch" -> role = Role.Switch
        "tab" -> role = Role.Tab
        "heading" -> heading()
    }
    f.label?.let { contentDescription = it }
    f.checked?.let { stateDescription = if (it) "checked" else "not checked" }
    f.selected?.let { selected = it }
}

/** A child's place across a column: a box fills it unless it says where it sits; a typing box fills it. `grow` takes the spare height. */
private fun ColumnScope.placed(k: Node): Modifier {
    val l = lookOf(k)
    val across = when (l?.align) {
        "start" -> Modifier.align(Alignment.Start)
        "center" -> Modifier.align(Alignment.CenterHorizontally)
        "end" -> Modifier.align(Alignment.End)
        "stretch" -> Modifier.fillMaxWidth()
        else -> if (k is Node.Box || k is Node.Field || k is Node.Slider) Modifier.fillMaxWidth() else Modifier
    }
    return if (l?.grow == true) across.weight(1f) else across
}

/** A child's place across a row; `grow` takes the spare width. */
private fun RowScope.placed(k: Node): Modifier {
    val l = lookOf(k)
    val across = when (l?.align) {
        "center" -> Modifier.align(Alignment.CenterVertically)
        "end" -> Modifier.align(Alignment.Bottom)
        else -> Modifier
    }
    return if (l?.grow == true) across.weight(1f) else across
}

/** A layer's place on its base; covering it without one. */
private fun BoxScope.layered(k: Node): Modifier = when (lookOf(k)?.place) {
    "top_start" -> Modifier.align(Alignment.TopStart)
    "top" -> Modifier.align(Alignment.TopCenter)
    "top_end" -> Modifier.align(Alignment.TopEnd)
    "start" -> Modifier.align(Alignment.CenterStart)
    "center" -> Modifier.align(Alignment.Center)
    "end" -> Modifier.align(Alignment.CenterEnd)
    "bottom_start" -> Modifier.align(Alignment.BottomStart)
    "bottom" -> Modifier.align(Alignment.BottomCenter)
    "bottom_end" -> Modifier.align(Alignment.BottomEnd)
    else -> Modifier.matchParentSize()
}

private fun lookOf(k: Node): Look? = when (k) {
    is Node.Box -> k.look
    is Node.Text -> k.look
    is Node.Field -> k.look
    is Node.Slider -> k.look
    is Node.Picture -> k.look
    Node.None -> null
}

/**
 * Children side by side, a new line when one is full (`wrap`): at most
 * `perLine` on a line, and with `equal` each as wide as the widest. With
 * `fit`, one line of as many as fit from the start; the rest are hidden.
 */
@Composable
private fun Wrap(gap: Dp, perLine: Int?, equal: Boolean, fit: Boolean, modifier: Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { kids, c ->
        val g = gap.roundToPx()
        val loose = c.copy(minWidth = 0, minHeight = 0)
        val widest = if (equal) kids.maxOfOrNull { it.maxIntrinsicWidth(loose.maxHeight) }?.coerceAtMost(c.maxWidth) else null
        val placed = kids.map { k ->
            if (widest != null) k.measure(loose.copy(minWidth = widest, maxWidth = widest)) else k.measure(loose)
        }
        val lines = mutableListOf(mutableListOf<Int>())
        var x = 0
        for ((i, p) in placed.withIndex()) {
            val line = lines.last()
            val full = line.isNotEmpty() && (x + g + p.width > c.maxWidth || (perLine != null && line.size >= perLine))
            if (full) {
                if (fit) break
                lines.add(mutableListOf())
                x = 0
            } else if (fit && line.isEmpty() && p.width > c.maxWidth) {
                break
            }
            x += (if (lines.last().isEmpty()) 0 else g) + p.width
            lines.last().add(i)
        }
        val heights = lines.map { l -> l.maxOfOrNull { placed[it].height } ?: 0 }
        val width = if (c.hasBoundedWidth) c.maxWidth else lines.maxOf { l -> l.sumOf { placed[it].width } + g * (l.size - 1).coerceAtLeast(0) }
        val height = (heights.sum() + g * (lines.size - 1).coerceAtLeast(0)).coerceIn(c.minHeight, c.maxHeight)
        layout(width.coerceAtLeast(c.minWidth), height) {
            var y = 0
            for ((li, l) in lines.withIndex()) {
                var at = 0
                for (i in l) {
                    placed[i].placeRelative(at, y)
                    at += placed[i].width + g
                }
                y += heights[li] + g
            }
        }
    }
}

/** A gradient over the box's background: along an angle (0 up, 90 right), or out from an ellipse. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.gradient(f: Fill) {
    val stops = f.stops.map { (t, at) -> at to colourOf(t) }.toTypedArray()
    when (f) {
        is Fill.Linear -> {
            val r = f.degrees * PI / 180
            val dx = sin(r).toFloat()
            val dy = -cos(r).toFloat()
            // Long enough that the line's ends meet the box's corners.
            val half = (abs(dx) * size.width + abs(dy) * size.height) / 2
            val mid = Offset(size.width / 2, size.height / 2)
            drawRect(Brush.linearGradient(*stops, start = mid - Offset(dx, dy) * half, end = mid + Offset(dx, dy) * half))
        }
        is Fill.Ellipse -> {
            val centre = Offset(f.x * size.width, f.y * size.height)
            val across = (f.across * size.width).coerceAtLeast(1f)
            val down = (f.down * size.height).coerceAtLeast(1f)
            // A circle of the across radius, squeezed to the down one.
            scale(1f, down / across, pivot = centre) {
                drawRect(
                    Brush.radialGradient(*stops, center = centre, radius = across),
                    topLeft = Offset(0f, (centre.y - (centre.y) * across / down)),
                    size = androidx.compose.ui.geometry.Size(size.width, size.height * across / down),
                )
            }
        }
    }
}

/** An outline: a line just outside the box's edge, its corner following the box's. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.outline(o: Line, l: Look) {
    val w = o.width.dp.toPx()
    val r = (l.corner?.let(::cornerOf) ?: 0.dp).toPx() + w / 2
    drawRoundRect(
        colourOf(o.color),
        topLeft = Offset(-w / 2, -w / 2),
        size = androidx.compose.ui.geometry.Size(size.width + w, size.height + w),
        cornerRadius = CornerRadius(r.coerceAtMost(size.minDimension), r.coerceAtMost(size.minDimension)),
        style = Stroke(w),
    )
}

/** A text: its size, weight, font, italic, colour, and one line cut with "…" when truncated. */
@Composable
private fun Words(n: Node.Text, color: Color, modifier: Modifier) {
    val l = n.look
    Text(
        n.text,
        sized(l, modifier).semantics { told(n.facts) },
        color = l.color?.let(::colourOf) ?: color,
        fontSize = sizeOf(l.size),
        fontWeight = weightOf(l.weight),
        fontFamily = fontOf(l.font),
        fontStyle = if (l.italic) FontStyle.Italic else FontStyle.Normal,
        maxLines = if (l.truncate) 1 else Int.MAX_VALUE,
        overflow = if (l.truncate) TextOverflow.Ellipsis else TextOverflow.Clip,
    )
}

/**
 * A typing box: what's typed is kept here as it's typed, and sent to the
 * app; Enter sends `submit` on one line. Drawn in the app's style (its
 * padding, background, border, corners and text colour, and its focus
 * look while typing), Rapidkoi's own where it names none.
 */
@Composable
private fun Typing(tab: Int, n: Node.Field, send: (Msg) -> Unit, modifier: Modifier) {
    var text by remember(tab, n.id) { mutableStateOf(n.value) }
    val touches = remember { MutableInteractionSource() }
    val focused by touches.collectIsFocusedAsState()
    val look = n.look.under(n.look.states["focus"].takeIf { focused })
    val one = n.lines <= 1
    val shape = RoundedCornerShape(fieldCorner(look))
    val (down, across) = fieldPadding(look)
    var frame = Modifier
        .fillMaxWidth()
        .heightIn(min = Sizes.touch)
        .clip(shape)
        .background(look.background?.let(::colourOf) ?: Colours.control)
    look.border?.let { b -> frame = frame.border(BorderStroke(b.width.dp, colourOf(b.color)), shape) }
    frame = frame.padding(vertical = down, horizontal = across)
    BasicTextField(
        value = text,
        onValueChange = { typed ->
            text = typed
            n.id?.let { send(Msg.Change(tab, it, typed)) }
        },
        enabled = n.id != null,
        singleLine = one,
        minLines = n.lines,
        maxLines = n.lines,
        keyboardOptions = KeyboardOptions(imeAction = if (one && n.submit != null) ImeAction.Done else ImeAction.Default),
        keyboardActions = KeyboardActions(onDone = { n.submit?.let { send(Msg.Submit(tab, it, text)) } }),
        textStyle = TextStyle(color = look.color?.let(::colourOf) ?: Colours.text, fontSize = Sizes.body),
        cursorBrush = SolidColor(Colours.accent),
        interactionSource = touches,
        modifier = sized(n.look, modifier).semantics { contentDescription = n.label ?: n.placeholder },
        decorationBox = { field ->
            Box(frame, contentAlignment = if (one) Alignment.CenterStart else Alignment.TopStart) {
                if (text.isEmpty()) Text(n.placeholder, color = Colours.faint, fontSize = Sizes.body)
                field()
            }
        },
    )
}

/** A slider in Rapidkoi's colours: held to its range and steps, sending the whole number when it changes. */
@Composable
private fun Sliding(tab: Int, n: Node.Slider, send: (Msg) -> Unit, modifier: Modifier) {
    var at by remember(tab, n.id, n.value) { mutableFloatStateOf(n.value.toFloat()) }
    Slider(
        value = at,
        onValueChange = { v ->
            val stepped = (n.min + ((v - n.min) / n.step).roundToInt() * n.step).coerceIn(n.min, n.max)
            if (stepped != at.roundToInt()) n.id?.let { send(Msg.Change(tab, it, stepped.toString())) }
            at = stepped.toFloat()
        },
        valueRange = n.min.toFloat()..n.max.toFloat(),
        enabled = n.id != null,
        colors = SliderDefaults.colors(
            thumbColor = Colours.accent,
            activeTrackColor = Colours.accent,
            inactiveTrackColor = Colours.control,
        ),
        modifier = sized(n.look, modifier).semantics { contentDescription = n.label },
    )
}
