package dev.pivi.widgets.core.testing

import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId

/** A clock fixed at [dateTime] in [zone], the way every time-dependent test sets "now". */
public fun fixedClock(dateTime: String, zone: String = "Europe/Rome"): Clock {
  val zoneId = ZoneId.of(zone)
  return Clock.fixed(LocalDateTime.parse(dateTime).atZone(zoneId).toInstant(), zoneId)
}
