package io.github.kgma74.relaix.health

import org.junit.Assert.assertEquals
import org.junit.Test

class BatteryStateTest {
    @Test
    fun `follows the gateway's thresholds when unplugged`() {
        assertEquals(BatteryState.STOPPED, BatteryState.of(0, charging = false))
        assertEquals(BatteryState.STOPPED, BatteryState.of(5, charging = false))
        assertEquals(BatteryState.LOW, BatteryState.of(6, charging = false))
        assertEquals(BatteryState.LOW, BatteryState.of(14, charging = false))
        assertEquals(BatteryState.OK, BatteryState.of(15, charging = false))
    }

    @Test
    fun `a charging phone works at any level`() {
        assertEquals(BatteryState.OK, BatteryState.of(1, charging = true))
    }
}
