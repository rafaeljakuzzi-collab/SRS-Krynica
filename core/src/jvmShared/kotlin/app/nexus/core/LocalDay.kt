package app.nexus.core

import java.time.ZoneId
import kotlin.time.Instant
import kotlin.time.toJavaInstant

/** Numbers the days in the user's time zone, so that consecutive days have consecutive numbers. */
internal fun localDay(instant: Instant): Long =
    instant.toJavaInstant().atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
