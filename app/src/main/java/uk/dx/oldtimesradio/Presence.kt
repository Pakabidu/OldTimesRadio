package uk.dx.oldtimesradio

/**
 * The listener counter's rules (no Android), so they can be tested. Each set that's
 * playing checks in every [BEAT_MS] under a random, anonymous id in a Firebase Realtime
 * Database, through its plain REST interface; "listening now" is everyone who checked in
 * within [FRESH_MS]. Nothing else is sent: no name, account, station or place.
 */
object Presence {
    const val BEAT_MS = 60_000L
    /** Two missed check-ins and a set no longer counts (it was closed or lost its signal). */
    const val FRESH_MS = 150_000L

    /** A database address worth using: Firebase Realtime Database over https. */
    fun validDb(url: String): Boolean =
        Regex("^https://[a-z0-9-]+(-default-rtdb)?\\.([a-z0-9-]+\\.)?(firebaseio\\.com|firebasedatabase\\.app)/?$").matches(url.trim())

    private fun base(db: String) = db.trim().trimEnd('/')

    /** Where this set checks in (PUT) and checks out (DELETE). */
    fun beatUrl(db: String, id: String) = "${base(db)}/presence/$id.json"

    /** The check-in: the server stamps its own time, so phone clocks don't matter. */
    const val BEAT_BODY = "{\"t\":{\".sv\":\"timestamp\"}}"

    /** Everyone who checked in since [since] (server time, ms): a query on the "t" index. */
    fun countUrl(db: String, since: Long) =
        "${base(db)}/presence.json?orderBy=%22t%22&startAt=$since"

    /** How many sets are in a reply: one top-level key per set (the reply is a JSON object). */
    fun count(reply: String): Int {
        val body = reply.trim()
        if (body.isEmpty() || body == "null" || body == "{}") return 0
        // Top-level keys are the ids: count "key": at nesting depth 1.
        var depth = 0; var n = 0; var i = 0; var inString = false; var keyStart = false
        while (i < body.length) {
            val ch = body[i]
            if (inString) {
                if (ch == '\\') i++
                else if (ch == '"') { inString = false; if (keyStart) { var j = i + 1; while (j < body.length && body[j].isWhitespace()) j++; if (j < body.length && body[j] == ':') n++ } }
            } else when (ch) {
                '"' -> { inString = true; keyStart = depth == 1 }
                '{', '[' -> depth++
                '}', ']' -> depth--
            }
            i++
        }
        return n
    }

    /**
     * How many sets in the whole presence list ([reply]) checked in within [FRESH_MS] of
     * [serverNow], the server's own time (from its reply's Date header), so a phone whose
     * clock is wrong still counts everyone, itself included.
     */
    fun countFresh(reply: String, serverNow: Long): Int =
        Regex("\"[^\"]+\"\\s*:\\s*\\{\\s*\"t\"\\s*:\\s*(\\d+)").findAll(reply)
            .count { (it.groupValues[1].toLongOrNull() ?: 0L) >= serverNow - FRESH_MS }

    /** The whole presence list (small: one entry per set that's playing or lately played). */
    fun listUrl(db: String) = "${base(db)}/presence.json"

    /** A fresh anonymous id: 20 random letters and digits (Firebase key-safe). */
    fun newId(rnd: java.util.Random = java.security.SecureRandom()): String {
        val abc = "abcdefghijklmnopqrstuvwxyz0123456789"
        return (1..20).map { abc[rnd.nextInt(abc.length)] }.joinToString("")
    }

    /** What the badge says. */
    fun label(n: Int) = "LISTENING NOW · $n"
}
