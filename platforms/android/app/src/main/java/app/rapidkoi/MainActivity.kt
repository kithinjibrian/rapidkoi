package app.rapidkoi

import android.os.Bundle
import android.util.Log
import java.io.File
import app.rapidkoi.core.Core
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay

/**
 * Keeps the shell's state when Android remakes the activity (a rotation,
 * a theme change), as plain values a saved-instance bundle holds. The
 * pins aren't kept: core keeps them, and sends them again.
 */
val ShellSaver = listSaver<ShellState, Any>(
    save = { s ->
        listOf(
            ArrayList(s.tabs.map { it.id }),
            ArrayList(s.tabs.map { it.host ?: "" }),
            s.current,
            s.next,
            s.draft,
            s.shown,
            s.menu,
        )
    },
    restore = { v ->
        @Suppress("UNCHECKED_CAST")
        val ids = v[0] as List<Int>
        @Suppress("UNCHECKED_CAST")
        val hosts = v[1] as List<String>
        ShellState.initial().copy(
            // An empty host is an empty tab: no app's host is "".
            tabs = ids.zip(hosts) { id, host -> Tab(id, host.ifEmpty { null }) },
            current = v[2] as Int,
            next = v[3] as Int,
            draft = v[4] as String,
            shown = v[5] as Boolean,
            menu = v[6] as Boolean,
        )
    },
)

/**
 * Calls core through the Lugha bridge and logs what came back, as
 * `adb logcat -s Rapidkoi` shows: the contract version core speaks, then
 * this start counted in core's data folder, `files`/rapidkoi. A library
 * that won't load, or a panic in it, is logged and the shell runs on.
 */
private fun greetCore(files: File) {
    try {
        Log.i("Rapidkoi", "core: contract ${Core.contractVersion()}")
        Log.i("Rapidkoi", "core: ${Core.countStart(File(files, "rapidkoi").absolutePath)}")
    } catch (e: LinkageError) {
        // UnsatisfiedLinkError, or the object's loader failing, which arrives
        // as ExceptionInInitializerError: both are LinkageErrors.
        Log.e("Rapidkoi", "core didn't load", e)
    } catch (e: Core.Panic) {
        Log.e("Rapidkoi", "core panicked", e)
    }
}

/** Rapidkoi's one activity. Wiring only: the state and its rules are `ShellState`, the screens `Shell`, the apps `Apps`. */
class MainActivity : ComponentActivity() {
    private val apps: Apps by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Android's own bars take the frame's colour, the sidebar's, with no
        // contrast scrim over the navigation bar.
        val frame = 0xFF242424.toInt()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(frame),
            navigationBarStyle = SystemBarStyle.dark(frame),
        )
        window.isNavigationBarContrastEnforced = false
        greetCore(filesDir)
        setContent {
            var state by rememberSaveable(stateSaver = ShellSaver) { mutableStateOf(ShellState.initial()) }
            val send = { msg: Msg ->
                when (msg) {
                    is Msg.Press -> apps.press(msg.tab, msg.id)
                    is Msg.Change -> apps.change(msg.tab, msg.id, msg.text)
                    is Msg.Submit -> apps.submit(msg.tab, msg.id, msg.text)
                    is Msg.LongPress -> apps.hold(msg.tab, msg.id)
                    is Msg.PinApp -> state.tabs.firstOrNull { it.host == msg.host }?.let { apps.pin(it.id) }
                    is Msg.Unpin -> apps.unpin(msg.host)
                    is Msg.InfoPin -> apps.setPinned(msg.address, msg.on)
                    else -> {}
                }
                val pinsBefore = state.pins
                state = update(state, msg)
                apps.sync(state)
                when (msg) {
                    is Msg.ShowInfo -> if (state.info?.address == msg.address) apps.appInfo(msg.address)
                    // Its tabs closed in `update` and stopped in `sync`: core forgets it once they've ended.
                    is Msg.Forget -> apps.forget(msg.address)
                    // All apps lists your apps again, without the one forgotten.
                    is Msg.Forgot -> apps.changed(state)
                    else -> {}
                }
                // All apps shows which apps are pinned: it hears when that changed.
                if (msg is Msg.Pinned && state.pins != pinsBefore) apps.changed(state)
            }
            // The apps' screens, as they arrive; and the apps in step with a
            // state Android brought back.
            LaunchedEffect(Unit) {
                apps.pins()
                apps.sync(state)
                for (msg in apps.shown) send(msg)
            }
            // What went wrong shows for a few seconds.
            LaunchedEffect(state.notice) {
                if (state.notice != null) {
                    delay(4_000)
                    send(Msg.NoticeGone)
                }
            }
            // "5 minutes ago" stays true: the tab in front is drawn again each minute.
            LaunchedEffect(Unit) {
                while (true) {
                    delay(60_000)
                    apps.redraw(state.current)
                }
            }
            // The shell takes Back only to close the menu, App info or its
            // question, or to show itself; otherwise Back is Android's.
            BackHandler(enabled = handlesBack(state)) { send(Msg.Back) }
            CompositionLocalProvider(LocalDecoded provides apps.decoded) { Shell(state, send) }
        }
    }
}
