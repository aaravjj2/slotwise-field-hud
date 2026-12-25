package com.slotwise.fieldhud.ui

import com.slotwise.fieldhud.data.SampleData
import com.slotwise.fieldhud.model.MILLIS_PER_MINUTE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HudFormattersTest {

    @Test
    fun stoppedSlaClock_keepsFinalValue_andUsesNeutralStopState() {
        val now = SampleData.SHIFT_ANCHOR_EPOCH_MS
        val dueIn45 = now + 45 * MILLIS_PER_MINUTE

        val stoppedOnTime = slaCountdown(dueIn45, now, stopped = true)
        assertEquals("45m", stoppedOnTime.value)
        assertEquals("STOPPED", stoppedOnTime.status)
        assertFalse(stoppedOnTime.overdue)
        assertTrue(stoppedOnTime.stopped)
        assertEquals(HudPalette.Ice, slaAccentColor(dueIn45, now, stopped = true))

        val stoppedOverdue = slaCountdown(now - 5 * MILLIS_PER_MINUTE, now, stopped = true)
        assertEquals("5m", stoppedOverdue.value)
        assertEquals("STOPPED", stoppedOverdue.status)
        assertTrue(stoppedOverdue.overdue)
        assertTrue(stoppedOverdue.stopped)
        assertEquals(HudPalette.Ice, slaAccentColor(now - 5 * MILLIS_PER_MINUTE, now, stopped = true))

        val active = slaCountdown(dueIn45, now)
        assertEquals("45m", active.value)
        assertEquals("LEFT", active.status)
        assertFalse(active.stopped)
        assertEquals(HudPalette.Cyan, slaAccentColor(dueIn45, now))
    }

    @Test
    fun dueSoonSlaClock_carriesTextLabelThatMatchesWarningColor() {
        val now = SampleData.SHIFT_ANCHOR_EPOCH_MS

        // A clock with 30 minutes or less left uses the warning color and a DUE SOON label.
        val dueIn20 = now + 20 * MILLIS_PER_MINUTE
        val dueSoon = slaCountdown(dueIn20, now)
        assertEquals("20m", dueSoon.value)
        assertEquals("DUE SOON", dueSoon.status)
        assertFalse(dueSoon.overdue)
        assertFalse(dueSoon.stopped)
        assertEquals(HudPalette.Safety, slaAccentColor(dueIn20, now))

        // The 30-minute threshold is inclusive.
        val atThreshold = now + SLA_DUE_SOON_MINUTES * MILLIS_PER_MINUTE
        assertEquals("30m", slaCountdown(atThreshold, now).value)
        assertEquals("DUE SOON", slaCountdown(atThreshold, now).status)
        assertEquals(HudPalette.Safety, slaAccentColor(atThreshold, now))

        // One minute above the threshold keeps the calm color and the plain LEFT label.
        val aboveThreshold = now + (SLA_DUE_SOON_MINUTES + 1) * MILLIS_PER_MINUTE
        assertEquals("31m", slaCountdown(aboveThreshold, now).value)
        assertEquals("LEFT", slaCountdown(aboveThreshold, now).status)
        assertEquals(HudPalette.Cyan, slaAccentColor(aboveThreshold, now))

        // A stopped clock hides the due-soon label and warning color.
        assertEquals("STOPPED", slaCountdown(dueIn20, now, stopped = true).status)
        assertEquals(HudPalette.Ice, slaAccentColor(dueIn20, now, stopped = true))
    }
}
