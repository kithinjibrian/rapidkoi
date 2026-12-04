package app.rapidkoi

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * The shell, drawn from [ShellState]: the sidebar, the page and the address
 * bar while it's shown, the page and a handle while it's hidden, and the
 * menu's sheet. Draws only; every change goes through `send`.
 */
@Composable
fun Shell(s: ShellState, send: (Msg) -> Unit) {
    val front = s.front()
    // Inside the system bars: nothing of Rapidkoi's goes under them.
    Box(Modifier.fillMaxSize().background(Colours.frame).systemBarsPadding()) {
        // One tree whether the shell is shown or hidden, so the page, and
        // what's typed or scrolled in it, stays as the shell comes and goes.
        Row(Modifier.fillMaxSize().imePadding().then(if (s.shown) Modifier else Modifier.background(Colours.page))) {
            if (s.shown) Sidebar(s, send)
            Column(Modifier.weight(1f)) {
                Page(
                    s,
                    send,
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        // The page runs square to the top and right edges.
                        .then(
                            if (s.shown) {
                                Modifier.clip(RoundedCornerShape(topStart = Sizes.pageCorner, bottomStart = Sizes.pageCorner))
                            } else {
                                Modifier
                            },
                        ),
                )
                if (s.shown) AddressBar(s, front, send) else Handle(front, send)
            }
        }
        if (s.menu) {
            Menu(send)
        }
    }
}

/**
 * The app in front's page: its screen once its app gave one, a spinner
 * while it opens, and empty for an empty tab; App info in All apps' place
 * while it's open. A touch in an app's page hides the shell when the
 * finger lifts, after the app has had the press. What went wrong shows at
 * its bottom.
 */
@Composable
private fun Page(s: ShellState, send: (Msg) -> Unit, modifier: Modifier) {
    val front = s.front()
    val info = s.info
    val name = front.host?.let { shownName(it) }
    Box(
        modifier
            .background(Colours.page)
            .pointerInput(front.id) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    // The app's boxes take the touch; this only watches it end.
                    do {
                        val e = awaitPointerEvent(PointerEventPass.Final)
                    } while (e.changes.any { it.pressed })
                    send(Msg.TouchPage)
                }
            }
            .semantics { if (name != null) contentDescription = name },
    ) {
        val screen = front.screen
        when {
            info != null && front.host == ALL_APPS -> InfoPage(
                info,
                hostOf(info.address)?.let { s.isPinned(it) } ?: false,
                send,
                Modifier.fillMaxSize(),
            )
            screen != null -> AppScreen(front.id, screen, send, Modifier.fillMaxSize())
            // Its app is being fetched and checked.
            front.host != null -> CircularProgressIndicator(Modifier.align(Alignment.Center), color = Colours.accent)
        }
        s.notice?.let { Notice(it, Modifier.align(Alignment.BottomCenter)) }
    }
}

/** Under the page: the address box, then the bell and ☰. */
@Composable
private fun AddressBar(s: ShellState, front: Tab, send: (Msg) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(Sizes.rail),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Sizes.spaceXs),
    ) {
        Box(Modifier.weight(1f)) {
            val host = front.host
            when (host) {
                null -> AddressField(s.draft, send)
                ALL_APPS -> OwnAddress()
                else -> SiteAddress(host)
            }
        }
        ShellIcon(R.drawable.ic_bell, R.string.notifications) {}
        ShellIcon(R.drawable.ic_menu, R.string.menu) { send(Msg.OpenMenu) }
    }
}

/** An empty tab's address box: "Enter Address", Go on the keyboard opens what's typed. */
@Composable
private fun AddressField(draft: String, send: (Msg) -> Unit) {
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    val label = stringResource(R.string.address)
    BasicTextField(
        value = draft,
        onValueChange = { send(Msg.Type(it)) },
        singleLine = true,
        textStyle = TextStyle(color = Colours.text, fontSize = Sizes.body),
        cursorBrush = SolidColor(Colours.accent),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go, autoCorrectEnabled = false),
        keyboardActions = KeyboardActions(onGo = { send(Msg.Go) }),
        interactionSource = interactions,
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
        decorationBox = { field ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(Sizes.pill)
                    .background(Colours.control, CircleShape)
                    .border(BorderStroke(1.dp, if (focused) Colours.accent else Colours.control), CircleShape)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (draft.isEmpty()) {
                    Text(stringResource(R.string.enter_address), color = Colours.faint, fontSize = Sizes.body)
                }
                field()
            }
        },
    )
}

/** An app's address box: the shield, its host and ⚙, as on the desktop. */
@Composable
private fun SiteAddress(host: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(Sizes.pill)
            .background(Colours.control, CircleShape)
            .padding(horizontal = Sizes.spaceXs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ShellIcon(R.drawable.ic_shield, R.string.site_information, small = true) {}
        Text(
            host,
            color = Colours.text,
            fontSize = Sizes.body,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        ShellIcon(R.drawable.ic_settings, R.string.site_settings, small = true) {}
    }
}

/**
 * The address box of Rapidkoi's own app: a chip with Rapidkoi's name in
 * place of the shield, which would call it a site nothing signed, as on
 * the desktop. It has no address to show.
 */
@Composable
private fun OwnAddress() {
    Row(
        Modifier
            .fillMaxWidth()
            .height(Sizes.pill)
            .background(Colours.control, CircleShape)
            .padding(horizontal = Sizes.spaceXs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.app_name),
            color = Colours.text,
            fontSize = Sizes.body,
            modifier = Modifier
                .background(Colours.frame, CircleShape)
                .padding(horizontal = Sizes.spaceSm, vertical = Sizes.spaceXs),
        )
    }
}

/** One of the shell's icon buttons, at the touch size. */
@Composable
private fun ShellIcon(icon: Int, label: Int, small: Boolean = false, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(Sizes.touch)) {
        Icon(
            painterResource(icon),
            contentDescription = stringResource(label),
            tint = Colours.text,
            modifier = Modifier.size(if (small) Sizes.smallIcon else Sizes.icon),
        )
    }
}

/** While the shell is hidden: the app's host at the bottom. A tap or a swipe up shows the shell. */
@Composable
private fun Handle(front: Tab, send: (Msg) -> Unit) {
    val name = front.host?.let { shownName(it) } ?: ""
    Box(
        Modifier
            .fillMaxWidth()
            .padding(top = Sizes.spaceSm, bottom = Sizes.spaceSm),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .height(32.dp)
                .clip(CircleShape)
                .background(Colours.frame)
                .border(BorderStroke(1.dp, Colours.edge), CircleShape)
                .pointerInput(Unit) { detectTapGestures(onTap = { send(Msg.Handle) }) }
                .pointerInput(Unit) {
                    detectVerticalDragGestures { _, dragAmount -> if (dragAmount < 0) send(Msg.Handle) }
                }
                .semantics { contentDescription = name }
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Sizes.spaceSm),
        ) {
            Box(Modifier.size(8.dp).background(Colours.accent, CircleShape))
            Text(name, color = Colours.text, fontSize = Sizes.small)
        }
    }
}

/** A tab's name, for the handle and screen readers: its host, or Rapidkoi's for its own app. */
@Composable
private fun shownName(host: String): String = if (host == ALL_APPS) stringResource(R.string.all_apps) else host

/** ☰'s sheet: the desktop menu's items. Quit isn't one: Android closes apps itself. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Menu(send: (Msg) -> Unit) {
    ModalBottomSheet(
        onDismissRequest = { send(Msg.CloseMenu) },
        containerColor = Colours.frame,
        scrimColor = Colours.scrim,
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(Sizes.spaceMd)) {
            MenuItem(R.string.back_up_your_words, dot = true)
            MenuItem(R.string.open_app)
            MenuItem(R.string.settings)
            MenuItem(R.string.about_rapidkoi)
            Spacer(Modifier.height(Sizes.spaceMd))
        }
    }
}

/** One of the menu's items: nothing yet, until core has what it opens. */
@Composable
private fun MenuItem(label: Int, dot: Boolean = false) {
    TextButton(
        onClick = {},
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(12.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Sizes.spaceMd),
        ) {
            if (dot) {
                Box(Modifier.size(8.dp).background(Colours.accent, CircleShape))
            }
            Text(stringResource(label), color = Colours.text, fontSize = Sizes.body)
        }
    }
}
