package app.rapidkoi

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Rapidkoi's dark scheme, the desktop's own (`ui/schemes.la`): every
 * colour on screen comes from here, never the system's theme.
 */
object Colours {
    val frame = Color(0xFF242424)
    val page = Color(0xFF161616)
    val edge = Color(0xFF3A3A3A)
    val text = Color(0xFFE8E8E8)
    val control = Color(0xFF2E2E2E)
    val accent = Color(0xFFFF7700)
    val onAccent = Color(0xFF161616)
    val faint = Color(0xFF8C8C8C)
    val scrim = Color(0x99000000)

    /** Secondary text: the text colour, fainter. */
    val dim = Color(0x8CE8E8E8)
    val danger = Color(0xFFC01C28)
    val onDanger = Color(0xFFFFFFFF)
    val caution = Color(0xFFF5B942)

    /** The publishers' colours: an app without an icon has its letter on one, as the desktop's mark does. */
    val publishers = listOf(
        Color(0xFF2BB3A3),
        Color(0xFF9A7CF8),
        Color(0xFF5FA8F5),
        Color(0xFF4CC38A),
        Color(0xFF4CC9E8),
    )

    /** An open app's circle that isn't pinned takes these in turn, as the desktop's instances do. */
    val instances = listOf(
        Color(0xFFFF7700),
        Color(0xFF4C9AFF),
        Color(0xFF36B37E),
        Color(0xFFB37FEB),
        Color(0xFFFF2E63),
        Color(0xFFFFC400),
    )
}

/** Sizes and spacing: the desktop's tokens (`ui/tokens.la`) where one applies, 44 dp touch targets at least. */
object Sizes {
    val touch = 44.dp

    /** The sidebar's width and the address bar's height: one size, so the frame is even. */
    val rail = 56.dp

    /** The address box's height, centred in the rail. */
    val pill = 40.dp
    val spaceXs = 4.dp
    val spaceSm = 8.dp
    val spaceMd = 12.dp
    val spaceLg = 24.dp
    val spaceXl = 36.dp
    val pageCorner = 20.dp

    /** Apps' corner names: `small`, `medium` (a button's) and `large`; anything else is round. */
    val cornerSmall = 4.dp
    val cornerMedium = 6.dp
    val cornerLarge = 12.dp
    val ring = 2.dp
    val closeBadge = 22.dp
    val icon = 20.dp
    val smallIcon = 18.dp
    val body = 15.sp
    val small = 13.sp

    /** Apps' `title` and `heading`: the desktop's 18 and 14 points over its 11-point body, at Android's body. */
    val title = 24.sp
    val heading = 19.sp
}
