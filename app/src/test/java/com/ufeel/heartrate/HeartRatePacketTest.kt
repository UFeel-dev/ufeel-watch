package com.ufeel.heartrate

import org.junit.Assert.assertEquals
import org.junit.Test

class HeartRatePacketTest {

    @Test
    fun `without a code the packet is the heart rate`() {
        assertEquals("72", String(heartRatePacket("", 72)))
    }

    @Test
    fun `the code comes before the heart rate`() {
        assertEquals("0042:180", String(heartRatePacket("0042", 180)))
    }
}
