package uk.dx.oldtimesradio

import android.content.Context
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * The listener counter: while a station plays, the set checks in with the shared
 * database every minute under its anonymous id ([Presence]), and checks out when it
 * stops; anyone with the set open can read how many are listening. Off when [DB] isn't
 * set, or when the user leaves themselves out (Help). Network calls run on one worker.
 */
object Listeners {
    /**
     * The Firebase Realtime Database for the counter (the owner's project). Its rules let
     * anyone read /presence (as a count) and write only their own 20-character id, stamped
     * with the server's time; nothing else can be read or written.
     */
    const val DB = "https://old-times-radio-default-rtdb.europe-west1.firebasedatabase.app/"

    private val worker = Executors.newSingleThreadExecutor()

    val configured get() = Presence.validDb(DB)
    fun countingMe(ctx: Context) = configured && Store.countMe(ctx)

    /** "Still here": called every [Presence.BEAT_MS] while the set plays. */
    fun beat(ctx: Context) {
        if (!countingMe(ctx)) return
        val id = Store.presenceId(ctx)
        worker.execute { runCatching { call("PUT", Presence.beatUrl(DB, id), Presence.BEAT_BODY) } }
    }

    /** "Gone": the set stopped, or the user left the count. */
    fun leave(ctx: Context) {
        if (!configured) return
        val id = Store.presenceId(ctx)
        worker.execute { runCatching { call("DELETE", Presence.beatUrl(DB, id), null) } }
    }

    /** How many are listening now; [done] gets null if it couldn't be read. Called back on the worker thread. */
    fun count(done: (Int?) -> Unit) {
        if (!configured) { done(null); return }
        worker.execute {
            done(runCatching {
                // The whole list, counted by the server's clock (its reply's Date header), so
                // a phone whose clock is off still sees everyone, itself included.
                val (code, body, serverNow) = call("GET", Presence.listUrl(DB), null)
                if (code in 200..299) Presence.countFresh(body, if (serverNow > 0) serverNow else System.currentTimeMillis()) else null
            }.getOrNull())
        }
    }

    /** One request: its status, body and the server's time from the Date header (0 if none). */
    private fun call(method: String, url: String, body: String?): Triple<Int, String, Long> {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000; c.readTimeout = 10_000
        c.requestMethod = method
        try {
            if (body != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(body.toByteArray()) }
            }
            val code = c.responseCode
            val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            return Triple(code, text, c.date)
        } finally { c.disconnect() }
    }
}
