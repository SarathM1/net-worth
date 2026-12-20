package io.github.sarathm1.networth.security

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/** How long the app may be in the background before it locks again. */
enum class AutoLock(private val limit: Duration) {
    Immediately(Duration.ZERO), OneMinute(1.minutes), FiveMinutes(5.minutes);

    fun locksAfter(away: Duration) = away >= limit
}
