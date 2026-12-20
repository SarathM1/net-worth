package io.github.sarathm1.networth.security

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class AutoLockTest {
    @Test fun `one minute lets a quick trip to another app pass`() {
        assertEquals(false, AutoLock.OneMinute.locksAfter(59.seconds))
        assertEquals(true, AutoLock.OneMinute.locksAfter(1.minutes))
    }

    @Test fun `five minutes waits that long`() {
        assertEquals(false, AutoLock.FiveMinutes.locksAfter(4.minutes))
        assertEquals(true, AutoLock.FiveMinutes.locksAfter(5.minutes))
    }

    @Test fun `immediately locks however short the time away`() {
        assertEquals(true, AutoLock.Immediately.locksAfter(0.milliseconds))
    }
}
