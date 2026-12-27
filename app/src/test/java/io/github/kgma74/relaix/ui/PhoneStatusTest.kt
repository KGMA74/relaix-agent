package io.github.kgma74.relaix.ui

import io.github.kgma74.relaix.connect.ConnectionState
import io.github.kgma74.relaix.ui.home.PhoneStatus
import io.github.kgma74.relaix.ui.home.Remedy
import io.github.kgma74.relaix.ui.home.phoneStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import smsgateway.v1.Device
import java.time.ZonedDateTime

class PhoneStatusTest {
    private val connected = ConnectionState.Connected(30)
    private val sunday = ZonedDateTime.parse("2026-12-27T10:00:00+00:00[Africa/Ouagadougou]")

    private fun health(battery: Int = 80, charging: Boolean = false, signal: Int = 3, sim: Boolean = true) =
        Device.DeviceHealth.newBuilder()
            .setBatteryLevel(battery).setIsCharging(charging).setSignalStrength(signal).setSimReady(sim).setPermissionsOk(true)
            .build()

    private fun status(
        connection: ConnectionState = connected,
        health: Device.DeviceHealth? = health(),
        sms: Boolean = true,
        phone: Boolean = true,
        policy: Device.DevicePolicy? = null,
        inFlight: Int = 0,
        sent: Int = 0,
    ): PhoneStatus = phoneStatus(connection, health, sms, phone, policy, inFlight, sent, sunday)

    @Test
    fun `a healthy connected phone is ready, with nothing to do`() {
        val s = status(inFlight = 3, sent = 43)
        assertTrue(s.ready && s.reachable && !s.fault)
        assertNull(s.remedy)
        assertEquals("3 messages en cours. 43 envoyés aujourd'hui.", s.detail.replace('\u00a0', ' '))
    }

    @Test
    fun `a missing permission is said before what it hides`() {
        assertEquals(Remedy.ALLOW_SMS, status(sms = false, phone = false).remedy)
        // Without it the signal reads 0: the permission is the reason, not the network.
        assertEquals(Remedy.ALLOW_PHONE, status(phone = false, health = health(signal = 0)).remedy)
    }

    @Test
    fun `the battery stops the phone at five percent, and only unplugged`() {
        assertFalse(status(health = health(battery = 5)).ready)
        assertTrue(status(health = health(battery = 5, charging = true)).ready)
        val low = status(health = health(battery = 13))
        assertTrue(low.ready)
        assertTrue(low.detail.startsWith("Batterie faible"))
    }

    @Test
    fun `no network and no sim both stop it`() {
        assertTrue(status(health = health(signal = 0)).fault)
        assertTrue(status(health = health(sim = false)).fault)
    }

    @Test
    fun `an unknown phone is told to link again, a disabled one is no fault`() {
        assertEquals(Remedy.LINK_AGAIN, status(ConnectionState.Refused("unknown device")).remedy)
        val disabled = status(ConnectionState.Disabled(60))
        assertFalse(disabled.ready || disabled.fault)
    }

    @Test
    fun `outside its hours it does not claim to be ready`() {
        val weekdays = Device.TimeWindow.newBuilder().addAllDays(1..6).setStartMinute(8 * 60).setEndMinute(19 * 60)
        val policy = Device.DevicePolicy.newBuilder()
            .setAvailability(Device.Availability.newBuilder().setTimeZone("Africa/Ouagadougou").addWindows(weekdays))
            .build()
        val s = status(policy = policy)
        assertFalse(s.ready)
        assertEquals("Il envoie : lundi à samedi, 8 h à 19 h.", s.detail)
    }
}
