package com.ufeel.heartrate

import org.junit.Assert.assertEquals
import org.junit.Test

class HeartRatePacketTest {

    @Test
    fun `the code comes before the heart rate`() {
        assertEquals("0042:180", String(heartRatePacket("0042", 180)))
    }
}
