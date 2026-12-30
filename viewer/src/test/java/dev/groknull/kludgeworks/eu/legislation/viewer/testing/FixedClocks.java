// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.testing;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

/** Fixed stand-ins for the app's Clock bean. */
public final class FixedClocks {
  private FixedClocks() {}

  /** A clock that always shows {@code instant}, in UTC. */
  @SuppressWarnings("TimeZoneUsage") // a fixed stand-in for the app's Clock bean
  public static Clock at(String instant) {
    return Clock.fixed(Instant.parse(instant), ZoneOffset.UTC);
  }
}
