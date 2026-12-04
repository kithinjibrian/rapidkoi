package app.rapidkoi

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/*
 * The dock, left of the page: your pins, a line, the open apps and +, and
 * All apps at the bottom (PRP-086, PRP-089). Draws only; every change goes
 * through `send`.
 */

/** The dock: pinned apps, a line, the open apps and +, and All apps' button at the bottom. */
@Composable
fun Sidebar(s: ShellState, send: (Msg) -> Unit) {
    val pinned = s.pins.map { it.host }.toSet()
    Column(
        Modifier
            .width(Sizes.rail)
            .fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // The top space is inside the scrolling list, which clips at its
        // edge, so the first app's × has room above it.
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = Sizes.spaceMd),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Sizes.spaceMd),
        ) {
            // A pin naming no colour, and each open app, takes the next of
            // the instance colours.
            var colour = 0
            val icons = LocalDecoded.current
            for (pin in s.pins) {
                val tab = s.tabs.firstOrNull { it.host == pin.host }
                AppCircle(
                    name = pin.name,
                    icon = icons.drawings[iconKey(pin.host)],
                    colour = pin.colour?.let { Color(it) } ?: Colours.instances[colour++ % Colours.instances.size],
                    current = tab != null && tab.id == s.current,
                    onOpen = { send(Msg.OpenPin(pin.host)) },
                    onClose = tab?.let { t -> { send(Msg.Close(t.id)) } },
                    hold = Hold(s, pin.host, send),
                )
            }
            // All apps is the button at the bottom, never a circle.
            val open = s.tabs.filter { it.host == null || (it.host !in pinned && it.host != ALL_APPS) }
            // The line parts your pins from the other open apps, as on the desktop: only when there are both.
            if (s.pins.isNotEmpty() && open.isNotEmpty()) {
                Box(Modifier.width(32.dp).height(1.dp).background(Colours.edge))
            }
            for (tab in open) {
                val host = tab.host
                if (host == null) {
                    AppCircle(
                        name = stringResource(R.string.new_tab),
                        colour = Colours.control,
                        current = tab.id == s.current,
                        onOpen = { send(Msg.Switch(tab.id)) },
                        onClose = { send(Msg.Close(tab.id)) },
                        letter = false,
                    )
                } else {
                    AppCircle(
                        name = host,
                        icon = icons.drawings[iconKey(host)],
                        colour = Colours.instances[colour % Colours.instances.size],
                        current = tab.id == s.current,
                        onOpen = { send(Msg.Switch(tab.id)) },
                        onClose = { send(Msg.Close(tab.id)) },
                        hold = Hold(s, host, send),
                    )
                    colour += 1
                }
            }
            IconButton(
                onClick = { send(Msg.NewTab) },
                modifier = Modifier
                    .size(Sizes.touch)
                    .border(BorderStroke(1.dp, Colours.faint), CircleShape),
            ) {
                Icon(
                    painterResource(R.drawable.ic_plus),
                    contentDescription = stringResource(R.string.new_tab),
                    tint = Colours.text,
                    modifier = Modifier.size(Sizes.icon),
                )
            }
        }
        // In a slot as tall as the address bar, the size of its pill, so the
        // two sit on one line.
        // Ringed in the accent while All apps is in front, as an app's circle is.
        Box(Modifier.height(Sizes.rail), contentAlignment = Alignment.Center) {
            val open = s.front().host == ALL_APPS
            Box(
                Modifier
                    .size(Sizes.pill)
                    .then(if (open) Modifier.border(BorderStroke(Sizes.ring, Colours.accent), CircleShape) else Modifier)
                    .clip(CircleShape)
                    .background(Colours.control)
                    .clickable(role = Role.Button, onClick = { send(Msg.AllApps) }),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(R.drawable.ic_all_apps),
                    contentDescription = stringResource(R.string.all_apps),
                    tint = Colours.text,
                    modifier = Modifier.size(Sizes.icon),
                )
            }
        }
    }
}

/** A circle's long-press menu: whether it's open, its one item (Pin or Unpin), and the messages. */
private class Hold(s: ShellState, host: String, val send: (Msg) -> Unit) {
    val open = s.holding == host
    val choice = holdChoice(s, host)
    val press = Msg.Hold(host)
}

/**
 * One app in the dock: its icon, or its colour and first letter (an empty
 * tab has no letter), ringed in the accent with a × while it's in front. An app's
 * long-press opens its menu (`hold`); the empty tab has none.
 */
@Composable
private fun AppCircle(
    name: String,
    colour: Color,
    current: Boolean,
    icon: Drawing? = null,
    onOpen: () -> Unit,
    onClose: (() -> Unit)?,
    letter: Boolean = true,
    hold: Hold? = null,
) {
    Box {
        val ring = if (current) Modifier.border(BorderStroke(Sizes.ring, Colours.accent), CircleShape) else Modifier
        Box(
            Modifier
                .size(Sizes.touch)
                .then(ring)
                .padding(if (current) Sizes.spaceXs else 0.dp)
                .clip(CircleShape)
                .background(colour)
                .pointerInput(name, hold?.press) {
                    detectTapGestures(
                        onTap = { onOpen() },
                        onLongPress = hold?.let { h -> { _ -> h.send(h.press) } },
                    )
                }
                .semantics { contentDescription = name },
            contentAlignment = Alignment.Center,
        ) {
            if (icon != null) {
                DrawingView(icon, cover = false)
            } else if (letter) {
                Text(
                    name.take(1).uppercase(),
                    color = Colours.onAccent,
                    fontWeight = FontWeight.Bold,
                    fontSize = Sizes.body,
                )
            }
        }
        if (hold != null) {
            // In the menu sheet's colours, not Material's.
            DropdownMenu(
                expanded = hold.open,
                onDismissRequest = { hold.send(Msg.LetGo) },
                containerColor = Colours.frame,
                shape = RoundedCornerShape(Sizes.cornerLarge),
                border = BorderStroke(1.dp, Colours.edge),
            ) {
                val label = if (hold.choice is Msg.Unpin) R.string.unpin else R.string.pin
                DropdownMenuItem(
                    text = { Text(stringResource(label), color = Colours.text, fontSize = Sizes.body) },
                    onClick = { hold.send(hold.choice) },
                )
            }
        }
        if (current && onClose != null) {
            val close = stringResource(R.string.close)
            // A plain round button: Material's IconButton would grow it to its 48 dp minimum.
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 6.dp, y = (-6).dp)
                    .size(Sizes.closeBadge)
                    .clip(CircleShape)
                    .background(Colours.control)
                    .border(BorderStroke(1.dp, Colours.edge), CircleShape)
                    .clickable(onClickLabel = "$close $name", role = Role.Button, onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(R.drawable.ic_close),
                    contentDescription = "$close $name",
                    tint = Colours.text,
                    modifier = Modifier.size(10.dp),
                )
            }
        }
    }
}
