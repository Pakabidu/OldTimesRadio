package uk.dx.oldtimesradio

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SeasonTest {
    @Test fun upFromDecemberUntilFebruary() {
        assertFalse(Season.christmas(11, 30))
        assertTrue(Season.christmas(12, 1))
        assertTrue(Season.christmas(12, 25))
        assertTrue(Season.christmas(1, 1))
        assertTrue(Season.christmas(1, 31))
        assertFalse(Season.christmas(2, 1))
        assertFalse(Season.christmas(7, 4))
    }
}
