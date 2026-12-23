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
}
