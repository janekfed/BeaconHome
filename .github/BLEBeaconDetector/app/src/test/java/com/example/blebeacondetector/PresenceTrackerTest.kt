package com.example.blebeacondetector

import org.junit.Assert.*
import org.junit.Test

class PresenceTrackerTest {
    private val t = PresenceTracker()
    private fun tick(now: Long) = t.evaluate(now, 1_000L, 60_000L, 5_000L)
    @Test fun startupDoesNotImmediatelyDeclareAbsence() {
        t.reset(0)
        assertNull(tick(59_999))
        assertEquals(PresenceTracker.State.ABSENT, tick(60_000))
        assertNull(tick(61_000))
    }
    @Test fun continuousSignalRemainsPresentAndRealExitTriggersOnce() {
        t.reset(0)
        t.see(0, 5_000)
        assertEquals(PresenceTracker.State.PRESENT, tick(1_000))
        for (i in 2..300) {
            t.see(i * 1000L, 5_000)
            assertNull(tick(i * 1000L))
        }
        assertNull(tick(359_999))
        assertEquals(PresenceTracker.State.ABSENT, tick(360_000))
        assertNull(tick(361_000))
        t.see(362_000, 5_000)
        assertEquals(PresenceTracker.State.PRESENT, tick(363_000))
    }
    @Test fun failedScanDoesNotDeclareAbsenceAndRearmsGrace() {
        t.reset(0)
        t.see(0, 5_000)
        assertEquals(PresenceTracker.State.PRESENT, tick(1_000))
        t.suspendObservation()
        assertNull(tick(600_000))
        t.resumeObservation(600_000)
        assertNull(tick(659_999))
        assertEquals(PresenceTracker.State.ABSENT, tick(660_000))
    }
    @Test fun resumeWithFreshSignalDoesNotEmitFalseDeparture() {
        t.reset(0)
        t.see(0, 5_000)
        assertEquals(PresenceTracker.State.PRESENT, tick(1_000))
        t.suspendObservation()
        t.resumeObservation(500_000)
        t.see(500_010, 5_000)
        assertNull(tick(501_000))
        assertEquals(PresenceTracker.State.PRESENT,t.state)
    }
    @Test fun staleSampleIgnoredAfterRestart() {
        t.reset(100_000)
        t.see(99_000, 5_000)
        assertNull(t.lastSeen)
        assertNull(tick(101_000))
    }
}
