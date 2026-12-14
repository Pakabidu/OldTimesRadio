package uk.dx.oldtimesradio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PresenceTest {
    @Test fun databaseAddresses() {
        assertTrue(Presence.validDb("https://old-times-radio-default-rtdb.europe-west1.firebasedatabase.app/"))
        assertTrue(Presence.validDb("https://old-times-radio-default-rtdb.firebaseio.com"))
        assertFalse(Presence.validDb("http://old-times-radio-default-rtdb.firebaseio.com"))
        assertFalse(Presence.validDb("https://example.com"))
        assertFalse(Presence.validDb(""))
    }

    @Test fun urls() {
        val db = "https://otr-default-rtdb.europe-west1.firebasedatabase.app/"
        assertEquals("https://otr-default-rtdb.europe-west1.firebasedatabase.app/presence/abc123.json", Presence.beatUrl(db, "abc123"))
        assertEquals("https://otr-default-rtdb.europe-west1.firebasedatabase.app/presence.json?orderBy=%22t%22&startAt=1700000000000",
            Presence.countUrl(db, 1_700_000_000_000L))
    }

    @Test fun counting() {
        assertEquals(0, Presence.count("null"))
        assertEquals(0, Presence.count("{}"))
        assertEquals(1, Presence.count("{\"a1\":{\"t\":1700000000000}}"))
        assertEquals(3, Presence.count("{ \"a1\" : {\"t\":1}, \"b2\":{\"t\":2},\n \"c3\":{\"t\":3, \"x\":\"y:z\"} }"))
        assertEquals(2, Presence.count("{\"a\\\"q\":{\"t\":1},\"b\":{\"t\":2}}"))
    }

    @Test fun ids() {
        val id = Presence.newId()
        assertEquals(20, id.length)
        assertTrue(Regex("^[a-z0-9]+$").matches(id))
        assertEquals("LISTENING NOW · 12", Presence.label(12))
    }

    @Test fun countsByTheServersClock() {
        val now = 1_797_287_200_000L
        val reply = "{\"me\":{\"t\":${now - 30_000}},\"old\":{\"t\":${now - 600_000}}, \"edge\" : { \"t\" : ${now - 150_000} }}"
        assertEquals(2, Presence.countFresh(reply, now))
        assertEquals(0, Presence.countFresh("null", now))
        assertEquals(0, Presence.countFresh("{}", now))
        // A phone clock five minutes fast doesn't matter: the server's time is used.
        assertEquals(1, Presence.countFresh("{\"me\":{\"t\":${now - 10_000}}}", now))
        assertEquals("https://x-default-rtdb.firebaseio.com/presence.json", Presence.listUrl("https://x-default-rtdb.firebaseio.com/"))
    }
}
