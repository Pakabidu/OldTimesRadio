package uk.dx.oldtimesradio

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket

class RelayTest {
    private val audio = ByteArray(40_000) { (it * 7 % 251).toByte() }

    /** A fake radio station: /s streams [audio] as aacp; /r redirects to /s; anything else is 404. */
    private fun station(): Pair<ServerSocket, String> {
        val srv = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        Thread {
            while (!srv.isClosed) {
                val c = runCatching { srv.accept() }.getOrNull() ?: break
                Thread {
                    c.use { sock ->
                        val line = sock.getInputStream().bufferedReader().readLine() ?: return@use
                        val path = line.split(" ")[1]
                        val out = sock.getOutputStream()
                        when (path) {
                            "/s" -> { out.write("HTTP/1.0 200 OK\r\nContent-Type: audio/aacp\r\nicy-name: Test FM\r\n\r\n".toByteArray()); out.write(audio) }
                            "/r" -> out.write("HTTP/1.0 302 Found\r\nLocation: /s\r\nContent-Length: 0\r\n\r\n".toByteArray())
                            else -> out.write("HTTP/1.0 404 Not Found\r\nContent-Length: 0\r\n\r\n".toByteArray())
                        }
                        out.flush()
                    }
                }.apply { isDaemon = true; start() }
            }
        }.apply { isDaemon = true; start() }
        return srv to "http://127.0.0.1:${srv.localPort}"
    }

    /** Asks the relay as a renderer would; returns the header text and the body. */
    private fun ask(relay: Relay, method: String): Pair<String, ByteArray> =
        Socket("127.0.0.1", relay.port).use { s ->
            s.soTimeout = 10_000
            s.getOutputStream().write("$method /stream.mp3 HTTP/1.1\r\nHost: x\r\nUser-Agent: AVR\r\n\r\n".toByteArray())
            val all = s.getInputStream().readBytes()
            val split = String(all, Charsets.ISO_8859_1).indexOf("\r\n\r\n")
            String(all, 0, split, Charsets.ISO_8859_1) to all.copyOfRange(split + 4, all.size)
        }

    @Test fun relaysTheStationAsPlainAudio() {
        val (srv, base) = station()
        Relay("$base/s", "audio/mpeg", "DLNA.ORG_PN=MP3;" + Upnp.STREAM_FLAGS, InetAddress.getByName("127.0.0.1")).use { relay ->
            val (head, body) = ask(relay, "GET")
            assertTrue(head, head.startsWith("HTTP/1.1 200 OK"))
            assertTrue(head, head.contains("Content-Type: audio/mpeg"))
            assertTrue(head, head.contains("transferMode.dlna.org: Streaming"))
            assertTrue(head, head.contains("contentFeatures.dlna.org: DLNA.ORG_PN=MP3;DLNA.ORG_OP=00"))
            assertTrue("no ICY headers passed on", !head.contains("icy-", ignoreCase = true))
            assertArrayEquals(audio, body)
            assertEquals("http://192.168.1.5:${relay.port}/stream.mp3", relay.url("192.168.1.5"))
        }
        srv.close()
    }

    @Test fun answersHeadWithoutTheStream() {
        val (srv, base) = station()
        Relay("$base/s", "audio/mpeg", "*", InetAddress.getByName("127.0.0.1")).use { relay ->
            val (head, body) = ask(relay, "HEAD")
            assertTrue(head.startsWith("HTTP/1.1 200 OK"))
            assertEquals(0, body.size)
        }
        srv.close()
    }

    @Test fun followsRedirectsAndReportsDeadStations() {
        val (srv, base) = station()
        Relay("$base/r", "audio/mpeg", "*", InetAddress.getByName("127.0.0.1")).use { relay ->
            assertArrayEquals(audio, ask(relay, "GET").second)
        }
        Relay("$base/gone", "audio/mpeg", "*", InetAddress.getByName("127.0.0.1")).use { relay ->
            assertTrue(ask(relay, "GET").first.startsWith("HTTP/1.1 502"))
        }
        srv.close()
    }

    @Test fun findsWhatTheStationReallySends() {
        val (srv, base) = station()
        assertEquals("audio/aac", Relay.probeMime("$base/s"))
        srv.close()
        assertEquals("audio/mpeg", Relay.normalise("audio/mp3"))
        assertEquals("audio/aac", Relay.normalise("audio/aacp; charset=x"))
        assertEquals("audio/mpeg", Relay.normalise(null))
    }
}
