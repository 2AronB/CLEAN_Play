package dev.clean.play.ui

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The host's page can only ever ask the app for a short buzz (D-054). */
class CueBridgeTest {
    @Test fun `a short pattern becomes an android waveform`() {
        assertArrayEquals(longArrayOf(0, 60, 60, 60), CueBridge.timings("60,60,60"))
        assertArrayEquals(longArrayOf(0, 400), CueBridge.timings(" 400 "))
    }

    @Test fun `anything long, odd or empty is refused`() {
        assertNull(CueBridge.timings(""))
        assertNull(CueBridge.timings("60,,60"))
        assertNull(CueBridge.timings("abc"))
        assertNull(CueBridge.timings("0"))
        assertNull(CueBridge.timings("1001"))
        assertNull(CueBridge.timings("-5"))
        assertNull(CueBridge.timings(List(10) { "50" }.joinToString(",")))
    }
}
