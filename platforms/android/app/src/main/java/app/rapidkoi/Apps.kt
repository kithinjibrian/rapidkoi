package app.rapidkoi

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import app.rapidkoi.core.Core
import java.io.File
import java.util.concurrent.Executors
import kotlinx.coroutines.channels.Channel
import org.json.JSONException

/**
 * The apps running in core (PRP-082): each counter tab's app runs in its
 * own scope, so one app's failure ends only its tab. Calls into core wait
 * for the app, so they run one at a time on a thread of their own, never
 * the screen's; each answer arrives in [shown] as a [Msg.Shown].
 *
 * It outlives the activity, so a rotation keeps the apps running; a new
 * process starts them again.
 */
class Apps(application: Application) : AndroidViewModel(application) {
    /** The screens the apps gave, for the shell's `update`, in order. */
    val shown = Channel<Msg>(Channel.UNLIMITED)

    private val worker = Executors.newSingleThreadExecutor()

    /** A tab's running app: its scope and the held actor, both core's handles. Touched on [worker] only. */
    private class Running(val scope: Long, val app: Long)

    private val running = HashMap<Int, Running>()

    /** Tabs whose app failed: they show why and aren't started again. Touched on [worker] only. */
    private val failed = HashSet<Int>()

    /** The counter's bundle, copied from the APK where core can read it, once a process. */
    private val counter: File by lazy {
        val file = File(application.cacheDir, "apps/counter.rkb")
        file.parentFile!!.mkdirs()
        application.assets.open("apps/counter.rkb").use { from -> file.outputStream().use { from.copyTo(it) } }
        file
    }

    /**
     * Brings the apps in step with `s`: a counter tab's app is started, a
     * closed tab's stopped, and a tab without a screen (the activity was
     * remade) given its app's again.
     */
    fun sync(s: ShellState) {
        val wanted = s.tabs.filter { it.host == COUNTER_HOST }
        val blank = wanted.filter { it.screen == null }.map { it.id }.toSet()
        val ids = wanted.map { it.id }.toSet()
        worker.execute {
            for (id in running.keys - ids) stop(id)
            failed.retainAll(ids)
            // Starting an app or not, its screen is sent.
            for (id in (ids - running.keys - failed) + (blank intersect running.keys)) call(id) {}
        }
    }

    /** The box `id` on tab `tab`'s screen was pressed. */
    fun press(tab: Int, id: Int) = worker.execute { call(tab) { Core.press(it, id.toLong()) } }

    /** The typing box `id` on tab `tab`'s screen now holds `text`. */
    fun change(tab: Int, id: Int, text: String) = worker.execute { call(tab) { Core.change(it, id.toLong(), text) } }

    override fun onCleared() {
        worker.execute { for (id in running.keys.toList()) stop(id) }
        worker.shutdown()
    }

    /** Opens tab `tab`'s app in a scope of its own, answering its held actor. */
    private fun start(tab: Int): Long {
        val scope = Core.openScope()
        val app = try {
            Core.openApp(scope, counter.absolutePath)
        } catch (e: Core.Panic) {
            Core.closeScope(scope)
            throw e
        }
        running[tab] = Running(scope, app)
        return app
    }

    /**
     * Runs `step` on tab `tab`'s app, started first if it isn't running,
     * then sends its screen. A panic, or a library that didn't load, stops
     * the tab's app; the person sees that it crashed, and the log why.
     */
    private fun call(tab: Int, step: (Long) -> Any?) {
        if (tab in failed) return
        try {
            val app = running[tab]?.app ?: start(tab)
            step(app)
            shown.trySend(Msg.Shown(tab, parseScreen(Core.screen(app))))
        } catch (e: Core.Panic) {
            failedWith(tab, e)
        } catch (e: LinkageError) {
            failedWith(tab, e)
        } catch (e: JSONException) {
            failedWith(tab, e)
        }
    }

    private fun failedWith(tab: Int, e: Throwable) {
        Log.e("Rapidkoi", "tab $tab's app failed", e)
        stop(tab)
        failed += tab
        val why = getApplication<Application>().getString(R.string.app_crashed)
        shown.trySend(Msg.Shown(tab, Screen.Stopped(why)))
    }

    /** Ends tab `tab`'s app and its scope; what failed on the way is logged. */
    private fun stop(tab: Int) {
        val r = running.remove(tab) ?: return
        try {
            Core.closeApp(r.app)
        } catch (e: Core.Panic) {
            Log.e("Rapidkoi", "tab $tab's app didn't close", e)
        }
        Core.releaseHeld(r.app)
        Core.closeScope(r.scope)?.let { Log.e("Rapidkoi", "tab $tab's scope: $it") }
    }
}
