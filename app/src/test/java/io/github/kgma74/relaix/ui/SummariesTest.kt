package io.github.kgma74.relaix.ui

import io.github.kgma74.relaix.ui.pin.readable
import io.github.kgma74.relaix.ui.settings.daysSummary
import io.github.kgma74.relaix.ui.settings.hoursSummary
import io.github.kgma74.relaix.ui.settings.isOpen
import io.github.kgma74.relaix.ui.settings.limitsSummary
import io.github.kgma74.relaix.ui.settings.recipientsSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import smsgateway.v1.Device
import java.time.ZonedDateTime

class SummariesTest {
    private fun window(start: Int, end: Int, vararg days: Int): Device.TimeWindow =
        Device.TimeWindow.newBuilder().addAllDays(days.toList()).setStartMinute(start).setEndMinute(end).build()

    @Test
    fun `days read as people say them`() {
        assertEquals("Tous les jours", daysSummary(emptyList()))
        assertEquals("Tous les jours", daysSummary((1..7).toList()))
        assertEquals("Lundi à samedi", daysSummary((1..6).toList()))
        assertEquals("Samedi et dimanche", daysSummary(listOf(7, 6)))
        assertEquals("Lundi, mercredi et vendredi", daysSummary(listOf(1, 3, 5)))
    }

    @Test
    fun `hours in one line`() {
        assertEquals("À toute heure", hoursSummary(emptyList()))
        assertEquals("Lundi à vendredi, 8 h à 18 h 30", hoursSummary(listOf(window(480, 1110, 1, 2, 3, 4, 5))))
        assertEquals("Tous les jours, 8 h à 12 h, et une autre plage", hoursSummary(listOf(window(480, 720), window(840, 1080))))
    }

    @Test
    fun `recipients and limits`() {
        assertEquals("Tous les numéros", recipientsSummary(Device.AcceptRules.getDefaultInstance()))
        assertEquals("Burkina Faso, Côte d’Ivoire", recipientsSummary(Device.AcceptRules.newBuilder().addCountries("BF").addCountries("CI").build()).replace('\'', '’'))
        assertEquals("Sans limite", limitsSummary(Device.SendLimits.getDefaultInstance()))
        assertEquals("60 par heure, 400 par jour", limitsSummary(Device.SendLimits.newBuilder().setPerHour(60).setPerDay(400).build()))
    }

    // The cases of the server's policy.Open: the two must agree.
    @Test
    fun `open as the server reads it`() {
        fun at(time: String) = ZonedDateTime.parse("2026-12-${time}:00+00:00[Africa/Ouagadougou]")
        fun hours(w: Device.TimeWindow) = Device.Availability.newBuilder().setTimeZone("Africa/Ouagadougou").addWindows(w).build()

        val day = hours(window(480, 1140, 1)) // Monday, 8 to 19
        assertTrue(isOpen(day, at("28T08:00")))
        assertFalse(isOpen(day, at("28T19:00")))
        assertFalse(isOpen(day, at("29T10:00")))

        val night = hours(window(1320, 360, 1)) // Monday 22:00 to Tuesday 06:00
        assertTrue(isOpen(night, at("28T23:00")))
        assertTrue(isOpen(night, at("29T05:59")))
        assertFalse(isOpen(night, at("28T05:00")))

        assertTrue(isOpen(hours(window(0, 0, 1)), at("28T03:00")))
        assertTrue(isOpen(Device.Availability.getDefaultInstance(), at("28T03:00")))
    }

    @Test
    fun `a code reads without its variables' names`() {
        assertEquals("*144*2*1*numéro*montant*••••#", readable("*144*2*1*{to}*{amount}*{pin}#"))
    }
}
