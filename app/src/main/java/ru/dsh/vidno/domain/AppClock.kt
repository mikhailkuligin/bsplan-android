package ru.dsh.vidno.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

interface AppClock {
    fun nowMillis(): Long
    fun zone(): ZoneId
    fun today(): LocalDate = Instant.ofEpochMilli(nowMillis()).atZone(zone()).toLocalDate()
}

class SystemAppClock : AppClock {
    override fun nowMillis(): Long = System.currentTimeMillis()
    override fun zone(): ZoneId = DateRules.systemZone()
}

/** Deterministic clock for tests and previews. */
class FixedAppClock(
    var fixedNowMillis: Long,
    private val fixedZone: ZoneId,
) : AppClock {
    override fun nowMillis(): Long = fixedNowMillis
    override fun zone(): ZoneId = fixedZone
}
