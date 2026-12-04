package app.rapidkoi

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import app.rapidkoi.core.Core
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.channels.Channel
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * The apps running in core (PRP-082, PRP-083): each tab with a host opens
 * its app from its address, fetched and checked by core against the keys
 * it trusts, and runs it in a scope of its own, so one app's failure ends
 * only its tab. Calls into core wait (a load on the network, an app's
 * step), so each tab's run in order on a thread of its own, never the
 * screen's, and a slow load never holds up another tab; each answer
 * arrives in [shown] as a [Msg.Shown].
 *
 * An app's asks (PRP-084, PRP-085: its data, the time, its requests) are
 * answered in rounds: after each call, while some wait, the tab queues a
 * round behind whatever the person did meanwhile, and each round's screen
 * is shown. Its requests are sent on [requests], shared by the tabs, so a
 * slow server never holds up a tab; each reply queues a round. A tab
 * coming to the front hears what its app's other tabs changed.
 *
 * Your pins and your apps are core's (PRP-086): every app that opens is
 * kept, and the pins arrive in [shown] as a [Msg.Pinned] at start and after
 * each pin or unpin.
 *
 * All apps (PRP-089) runs as a tab's app too, from the bytes built into
 * core: an app it opens arrives as a [Msg.OpenApp], and after each of its
 * steps the pins are sent again, since it may have pinned one. It hears
 * when the pins change ([changed]).
 *
 * App info (PRP-090) reads an app's facts on [library], off the screen's
 * thread; its pin and Forget run there too, in order. Forget waits for
 * the app's tabs to end first, so no round of theirs reaches its data
 * after it's gone.
 *
 * The new tab (PRP-091) runs in every empty tab, from the bytes built
 * into core, and hears when its tab comes to the front; a place it opens
 * arrives as a [Msg.OpenApp]. Your recent places are core's: an app's tab
 * records where it is when its app first shows a screen, when its title
 * changes, and when another tab comes to the front.
 *
 * Pictures (PRP-088): after each screen, the tab's thread asks core for
 * the bytes of each picture it hasn't decoded and decodes them into
 * [decoded]; apps' icons, for the dock and App info, are decoded on
 * [library] when the pins arrive, App info opens, or an app opens.
 *
 * It outlives the activity, so a rotation keeps the apps running; a new
 * process opens them again.
 */
class Apps(application: Application) : AndroidViewModel(application) {
    /** The screens the apps gave, for the shell's `update`, in order. */
    val shown = Channel<Msg>(Channel.UNLIMITED)

    /** The apps' pictures and icons, decoded, for the screen to draw. */
    val decoded = Decoded()

    /** The hosts whose icons were decoded, so each is asked for once. Any thread. */
    private val icons: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** Core's data folder, where it keeps the trusted keys, your apps and pins, the apps' copies and their data. */
    private val folder = File(application.filesDir, "rapidkoi").absolutePath

    /**
     * The trusted keys, the apps' data, and your apps and pins: one actor
     * each, in a scope of their own, opened by the first use.
     */
    private class Keys(val scope: Long, val held: Long, val data: Long, val yours: Long)

    private val opening = lazy {
        val scope = Core.openScope()
        // A recent place's app that names no colour gets one of the publishers', as the dock draws them.
        val palette = Colours.publishers.joinToString(",") { svgColour(it) }
        Keys(scope, Core.openTrust(scope, folder), Core.openData(scope, folder), Core.openYours(scope, folder, palette))
    }
    private val keys: Keys by opening

    /** Where your pins are read and changed, off the screen's thread, in order. */
    private val library: ExecutorService = Executors.newSingleThreadExecutor()

    /** Where apps' requests are sent: each waits on its server, up to 30 seconds. */
    private val requests: ExecutorService = Executors.newCachedThreadPool()

    /** The tabs whose app runs, by id. Touched on the main thread only. */
    private val tabs = HashMap<Int, Tab>()

    /** The tab last seen in front. Main thread only. */
    private var front: Int? = null

    /** Tabs stopped whose threads may still be ending, for Forget to wait for. Main thread only. */
    private val ending = ArrayList<Tab>()

    /**
     * Brings the apps in step with `s`: a new tab's app is opened, a closed
     * tab's stopped, and a tab without a screen (the activity was remade)
     * given its app's again, once.
     */
    fun sync(s: ShellState) {
        val wanted = appTabs(s)
        for ((id, tab) in tabs.toList()) {
            if (wanted[id] != tab.host) {
                tabs.remove(id)
                tab.stop()
                ending.add(tab)
            }
        }
        ending.removeAll { it.worker.isTerminated }
        for ((id, host) in wanted) {
            val tab = tabs[id]
            val screen = s.tabs.first { it.id == id }.screen
            when {
                tab == null -> tabs[id] = Tab(id, host).also { it.call {} }
                screen != null -> tab.asked = false
                !tab.asked -> {
                    tab.asked = true
                    tab.call {}
                }
            }
        }
        // A tab coming to the front hears what its app's other tabs changed;
        // the one leaving it records where its app is.
        if (s.current != front) {
            front?.let { tabs[it]?.remember() }
            front = s.current
            tabs[s.current]?.call { Core.resume(it) }
        }
    }

    /** Sends your pins, as core keeps them, as a [Msg.Pinned]: at start, and when the activity is remade. */
    fun pins() = onLibrary { sendPins() }

    /** Pins tab `tab`'s app, once it has opened; the pins follow. */
    fun pin(tab: Int) = tabs[tab]?.pin()

    /** Unpins the app at `host`; the pins follow. */
    fun unpin(host: String) = onLibrary {
        Core.unpin(keys.yours, host)
        sendPins()
    }

    /** Your pins changed: All apps, if it's open, hears it and asks for them again. */
    fun changed(s: ShellState) = s.allApps()?.let { all -> tabs[all.id]?.call { Core.changed(it) } }

    /** Reads App info's facts for your app at `address` on [library], and sends them as [Msg.Facts]. */
    fun appInfo(address: String) = onLibrary {
        hostOf(address)?.let { iconOf(it) }
        val json = Core.appInfo(keys.held, keys.yours, folder, address)
        if (json.isNotEmpty()) shown.trySend(Msg.Facts(address, parseFacts(json)))
    }

    /** Pins (`on`) or unpins your app at `address`, from App info; the pins follow. */
    fun setPinned(address: String, on: Boolean) = onLibrary {
        Core.setPinned(keys.yours, address, on)
        sendPins()
    }

    /**
     * Forgets your app at `address` on [library], once its tabs' threads
     * have ended (the shell closed them, and [sync] stopped them); then
     * sends [Msg.Forgot], with the sentence when its data couldn't all be
     * removed, and your pins.
     */
    fun forget(address: String) {
        val host = hostOf(address)
        val waiting = ending.filter { it.host == host }.map { it.worker }
        onLibrary {
            waiting.forEach { it.awaitTermination(10, TimeUnit.SECONDS) }
            val said = Core.forget(keys.held, keys.data, keys.yours, address)
            host?.let {
                icons.remove(it)
                decoded.remove(iconKey(it))
            }
            shown.trySend(Msg.Forgot(said.ifEmpty { null }))
            sendPins()
        }
    }

    /** Runs `step` on [library]; a panic, or a library that didn't load, is logged and the pins stay as they were. */
    private fun onLibrary(step: () -> Unit) {
        try {
            library.execute {
                try {
                    step()
                } catch (e: Core.Panic) {
                    Log.e("Rapidkoi", "your pins", e)
                } catch (e: LinkageError) {
                    Log.e("Rapidkoi", "your pins", e)
                } catch (e: JSONException) {
                    Log.e("Rapidkoi", "your pins", e)
                }
            }
        } catch (e: RejectedExecutionException) {
            Log.i("Rapidkoi", "Rapidkoi closed before your pins changed")
        }
    }

    /** Reads your pins from core and sends them, their icons decoded first. Any thread. */
    private fun sendPins() {
        val pins = parsePins(Core.pins(keys.yours))
        pins.forEach { iconOf(it.host) }
        shown.trySend(Msg.Pinned(pins))
    }

    /**
     * Decodes the icon of the app at `host` into [decoded], unless it was
     * (`again`: it may have changed, as when the app opens). An app with
     * none keeps its letter. Any thread.
     */
    private fun iconOf(host: String, again: Boolean = false) {
        if (!icons.add(host) && !again) return
        val bytes = Core.icon(keys.yours, host)
        if (bytes == null) decoded.remove(iconKey(host)) else decoded.put(iconKey(host), decode(bytes, null))
    }

    /** The box `id` on tab `tab`'s screen was pressed. */
    fun press(tab: Int, id: Int) = tabs[tab]?.call { Core.press(it, id.toLong()) }

    /** The typing box or slider `id` on tab `tab`'s screen now holds `text`. */
    fun change(tab: Int, id: Int, text: String) = tabs[tab]?.call { Core.change(it, id.toLong(), text) }

    /** Enter `id` on tab `tab`'s screen, its typing box holding `text`. */
    fun submit(tab: Int, id: Int, text: String) = tabs[tab]?.call { Core.submit(it, id.toLong(), text) }

    /** The box or menu item `id` on tab `tab`'s screen was long-pressed or picked. */
    fun hold(tab: Int, id: Int) = tabs[tab]?.call { Core.hold(it, id.toLong()) }

    /** Tab `tab`'s screen again, so its relative times stay true: each minute, for the tab in front. */
    fun redraw(tab: Int) = tabs[tab]?.call {}

    override fun onCleared() {
        val ending = tabs.values.toList()
        tabs.clear()
        ending.forEach { it.stop() }
        // Requests out finish; their replies find their apps gone.
        requests.shutdown()
        library.shutdown()
        if (!opening.isInitialized()) return
        // The keys go last, once every tab's app has stopped using them.
        Thread {
            ending.forEach { it.worker.awaitTermination(10, TimeUnit.SECONDS) }
            library.awaitTermination(10, TimeUnit.SECONDS)
            try {
                Core.releaseHeld(keys.held)
                Core.releaseHeld(keys.data)
                Core.releaseHeld(keys.yours)
                Core.closeScope(keys.scope)?.let { Log.e("Rapidkoi", "the keys' scope: $it") }
            } catch (e: Throwable) {
                Log.e("Rapidkoi", "the keys didn't close", e)
            }
        }.start()
    }

    /** One tab's app: its own thread, and core's handles once opened. */
    private inner class Tab(val id: Int, val host: String) {
        val worker: ExecutorService = Executors.newSingleThreadExecutor()

        /** Whether its screen was asked for again, while it had none. Main thread only. */
        var asked = true

        /** Its app's title at the place last recorded; null before the first. On [worker] only. */
        private var recorded: String? = null
        private var recordedOnce = false

        /** The keys of the pictures decoded for its last screen. On [worker] only. */
        private var pictures = emptySet<String>()

        // The rest is touched on [worker] only.
        private var scope = 0L
        private var app = 0L
        private var failed = false

        /**
         * Runs `step` on the app, opened first if it isn't, then sends its
         * screen; while the app's asks wait, queues a round to answer them.
         * A panic, or a library that didn't load, stops the app; the
         * person sees that it crashed, and the log says why.
         */
        fun call(step: (Long) -> Unit) = worker.execute {
            if (failed) return@execute
            try {
                if (app == 0L) {
                    open()
                    // Its icon may be new: it opened from a new copy.
                    if (!builtIn(host)) iconOf(host, again = true)
                }
                step(app)
                val screen = parseScreen(Core.screen(app))
                decodePictures(screen)
                shown.trySend(Msg.Shown(id, host, screen))
                if (screen is Screen.Drawn && (!recordedOnce || screen.title != recorded)) {
                    recordedOnce = true
                    recorded = screen.title
                    Core.remember(app, keys.yours)
                }
                if (host == ALL_APPS) allApps(app)
                if (host == NEW_TAB) hostOf(Core.opening(app))?.let { shown.trySend(Msg.OpenApp(it)) }
                repeat(Core.sending(app).toInt()) { send(app) }
                if (Core.waiting(app)) round()
            } catch (e: Core.Panic) {
                failedWith(e)
            } catch (e: LinkageError) {
                failedWith(e)
            } catch (e: JSONException) {
                failedWith(e)
            }
        }

        /**
         * Decodes the pictures on `screen` not decoded for the last one,
         * by the numbers core gave them with it, and lets go of those it
         * no longer shows. Right after `screen`, so the numbers are its.
         */
        private fun decodePictures(screen: Screen) {
            val shows = if (screen is Screen.Drawn) picturesOf(screen.root) else emptyList()
            val wanted = HashSet<String>()
            for (n in shows) {
                val p = n.p ?: continue
                val key = pictureKey(id, n.src ?: continue, n.color)
                if (!wanted.add(key) || key in pictures) continue
                val bytes = Core.picture(app, p.toLong()) ?: continue
                decoded.put(key, decode(bytes, n.color?.let(::colourOf)))
            }
            pictures = wanted
            decoded.keepOnly(tabPrefix(id), wanted)
        }

        /**
         * After All apps' step: the app it asked to open, and the pins, which
         * it may have changed. The shell tells it of pins only when they
         * differ, so pins sent again unchanged don't make it ask again.
         */
        private fun allApps(held: Long) {
            hostOf(Core.opening(held))?.let { shown.trySend(Msg.OpenApp(it)) }
            Core.askedInfo(held).takeIf { it.isNotEmpty() }?.let {
                val asked = JSONObject(it)
                shown.trySend(Msg.ShowInfo(asked.getString("address"), asked.getBoolean("forget")))
            }
            sendPins()
        }

        /**
         * Queues a round of the app's asks behind what's queued, so presses
         * made meanwhile run first. A tab closing meanwhile ends its
         * thread, and the round with it.
         */
        private fun round() {
            try {
                call { Core.answer(it) }
            } catch (e: RejectedExecutionException) {
                Log.i("Rapidkoi", "$host's tab closed before its round")
            }
        }

        /**
         * Sends one of the app `held`'s requests on [requests]; its reply
         * queues a round. One that finds none waiting (another thread took
         * it) does nothing. A tab closed meanwhile has released its app:
         * the reply is dropped.
         */
        private fun send(held: Long) {
            try {
                requests.execute {
                    try {
                        if (Core.fetch(held)) round()
                    } catch (e: Core.Panic) {
                        Log.i("Rapidkoi", "$host's reply was dropped: ${e.message}")
                    }
                }
            } catch (e: RejectedExecutionException) {
                Log.i("Rapidkoi", "Rapidkoi closed before $host's request")
            }
        }

        /**
         * Pins the app, after what's queued, on its own thread, since its
         * handle is that thread's; then sends the pins. An app that hasn't
         * opened, or failed, isn't pinned.
         */
        fun pin() = worker.execute {
            if (failed || app == 0L) return@execute
            try {
                Core.pin(keys.yours, app)
                sendPins()
            } catch (e: Core.Panic) {
                Log.e("Rapidkoi", "$host wasn't pinned", e)
            } catch (e: JSONException) {
                Log.e("Rapidkoi", "$host wasn't pinned", e)
            }
        }

        /**
         * Records where the app is, after what's queued, on its own thread,
         * since its handle is that thread's. Core records nothing for an app
         * that hasn't opened or for Rapidkoi's own.
         */
        fun remember() = try {
            worker.execute {
                if (failed || app == 0L) return@execute
                try {
                    Core.remember(app, keys.yours)
                } catch (e: Core.Panic) {
                    Log.e("Rapidkoi", "$host's place wasn't recorded", e)
                }
            }
        } catch (e: RejectedExecutionException) {
            Log.i("Rapidkoi", "$host's tab closed before its place was recorded")
        }

        /** Ends the app and its scope, after what's queued, and lets go of its pictures; then its thread. */
        fun stop() {
            // After its last screen's pictures, which its thread may still be decoding.
            worker.execute {
                end()
                decoded.keepOnly(tabPrefix(id), emptySet())
            }
            worker.shutdown()
        }

        /** Opens the app at its address in a scope of its own: core fetches and checks it, and waits. */
        private fun open() {
            val s = Core.openScope()
            app = try {
                if (host == ALL_APPS) {
                    Core.openAllApps(s, keys.data, keys.yours)
                } else if (host == NEW_TAB) {
                    Core.openNewTab(s, keys.data, keys.yours)
                } else {
                    Core.openApp(s, keys.held, keys.data, keys.yours, folder, "rapidkoi://$host")
                }
            } catch (e: Core.Panic) {
                Core.closeScope(s)
                throw e
            }
            scope = s
        }

        private fun failedWith(e: Throwable) {
            Log.e("Rapidkoi", "$host's app failed", e)
            end()
            failed = true
            val why = getApplication<Application>().getString(R.string.app_crashed)
            shown.trySend(Msg.Shown(id, host, Screen.Stopped(why)))
        }

        /** Ends the app and its scope, once; what failed on the way is logged. */
        private fun end() {
            if (app == 0L) return
            try {
                Core.closeApp(app)
            } catch (e: Core.Panic) {
                Log.e("Rapidkoi", "$host's app didn't close", e)
            }
            Core.releaseHeld(app)
            Core.closeScope(scope)?.let { Log.e("Rapidkoi", "$host's scope: $it") }
            app = 0L
        }
    }
}

/**
 * Your pins from core's JSON, `[{"name", "host", "colour"}]`: the colour
 * `#rrggbb` made opaque ARGB, or null when it's empty or isn't one.
 */
fun parsePins(json: String): List<Pin> {
    val a = JSONArray(json)
    return (0 until a.length()).map { i ->
        val p = a.getJSONObject(i)
        Pin(p.getString("name"), p.getString("host"), pinColour(p.getString("colour")))
    }
}

/** `#rrggbb` as opaque ARGB; null for anything else. */
fun pinColour(hex: String): Long? =
    if (Regex("#[0-9a-fA-F]{6}").matches(hex)) 0xFF000000L or hex.substring(1).toLong(16) else null
