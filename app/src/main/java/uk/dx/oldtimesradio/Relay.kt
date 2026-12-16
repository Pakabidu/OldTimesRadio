package uk.dx.oldtimesradio

import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URL

/**
 * A small relay on the phone for DLNA renderers: many (older AV receivers especially)
 * can't play an internet radio stream as it comes (https, Shoutcast/Icecast quirks, odd
 * content types), so the phone fetches the station and serves it on the home network as
 * a plain http audio stream, labelled the way the renderer said it can play ([features],
 * the fourth field of its DLNA protocolInfo). Answers HEAD as well as GET (renderers often
 * ask first), and serves any number of connections until [close]. Plain java.net, so it's
 * tested on the JVM.
 */
class Relay(
    private val upstream: String,
    private val mime: String,
    private val features: String,
    bind: InetAddress? = null,
) : AutoCloseable {
    private val server = ServerSocket(0, 8, bind)
    val port: Int get() = server.localPort
    @Volatile private var open = true

    /** The address to give the renderer, on this phone's [host] address. */
    fun url(host: String) = "http://$host:$port/stream.${ext(mime)}"

    init {
        Thread({
            while (open) {
                val s = runCatching { server.accept() }.getOrNull() ?: break
                Thread({ serve(s) }, "relay-conn").apply { isDaemon = true; start() }
            }
        }, "relay").apply { isDaemon = true; start() }
    }

    private fun serve(s: Socket) = s.use { sock ->
        sock.soTimeout = 30_000
        val input = sock.getInputStream()
        val request = readHead(input) ?: return@use
        val method = request.substringBefore(' ').uppercase()
        val out = sock.getOutputStream()
        if (method != "GET" && method != "HEAD") { out.write(status("405 Method Not Allowed", 0)); return@use }
        if (method == "HEAD") { out.write(head()); out.flush(); return@use }
        val up = runCatching { open(upstream) }.getOrNull()
        if (up == null) { out.write(status("502 Bad Gateway", 0)); return@use }
        try {
            out.write(head()); out.flush()
            pipe(up.inputStream, out)
        } finally { up.disconnect() }
    }

    /** The response headers: a plain, endless audio stream, with DLNA's streaming hints. */
    private fun head(): ByteArray = ("HTTP/1.1 200 OK\r\n" +
        "Content-Type: $mime\r\n" +
        "Connection: close\r\n" +
        "Cache-Control: no-cache\r\n" +
        "Accept-Ranges: none\r\n" +
        "transferMode.dlna.org: Streaming\r\n" +
        "contentFeatures.dlna.org: $features\r\n" +
        "Server: OldTimesRadio/1.0 UPnP/1.0 DLNADOC/1.50\r\n\r\n").toByteArray()

    private fun status(s: String, len: Int) = "HTTP/1.1 $s\r\nContent-Length: $len\r\nConnection: close\r\n\r\n".toByteArray()

    /** Reads the request line and headers (up to the blank line); returns the request line. */
    private fun readHead(input: InputStream): String? {
        val sb = StringBuilder()
        var last4 = 0
        while (sb.length < 16_384) {
            val b = input.read()
            if (b < 0) return null
            sb.append(b.toChar())
            last4 = (last4 shl 8) or b
            if (last4 == 0x0D0A0D0A || sb.endsWith("\n\n")) break
        }
        return sb.lineSequence().firstOrNull()?.trim()
    }

    private fun pipe(input: InputStream, out: OutputStream) {
        val buf = ByteArray(16 * 1024)
        while (open) {
            val n = input.read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
        }
        out.flush()
    }

    override fun close() { open = false; runCatching { server.close() } }

    companion object {
        /** Opens the station: no ICY metadata (so it's pure audio), redirects followed. */
        fun open(url: String): HttpURLConnection {
            var u = url
            repeat(5) {
                val c = URL(u).openConnection() as HttpURLConnection
                c.connectTimeout = 10_000; c.readTimeout = 30_000
                c.instanceFollowRedirects = false
                c.setRequestProperty("User-Agent", "OldTimesRadio/1.0")
                c.setRequestProperty("Icy-MetaData", "0")
                val code = c.responseCode
                if (code in 300..399) {
                    val next = c.getHeaderField("Location") ?: throw java.io.IOException("Redirect without a location")
                    c.disconnect(); u = URL(URL(u), next).toString(); return@repeat
                }
                if (code !in 200..299) { c.disconnect(); throw java.io.IOException("The station answered HTTP $code") }
                return c
            }
            throw java.io.IOException("Too many redirects")
        }

        /** What the station really sends, from its Content-Type (normalised), or a guess from the address. */
        fun probeMime(url: String): String = runCatching {
            val c = open(url)
            try { normalise(c.contentType) } finally { c.disconnect() }
        }.getOrNull() ?: Upnp.mime(url)

        /** Maps the many names stations use onto the plain ones renderers know. */
        fun normalise(type: String?): String {
            val t = type?.substringBefore(';')?.trim()?.lowercase().orEmpty()
            return when (t) {
                "audio/mpeg", "audio/mp3", "audio/mpeg3", "audio/x-mpeg", "audio/x-mp3" -> "audio/mpeg"
                "audio/aac", "audio/aacp", "audio/x-aac", "audio/mp4", "audio/x-m4a" -> "audio/aac"
                "application/ogg", "audio/ogg", "audio/vorbis", "audio/opus" -> "audio/ogg"
                "" -> "audio/mpeg"
                else -> if (t.startsWith("audio/")) t else "audio/mpeg"
            }
        }

        fun ext(mime: String) = when (mime) { "audio/aac" -> "aac"; "audio/ogg" -> "ogg"; else -> "mp3" }
    }
}
