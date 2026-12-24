// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Today;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheVersions;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import org.springframework.stereotype.Service;

/** Tells today from the clock of the viewer. It decides nothing: the rule gives the day. */
@Service
public class BrusselsToday implements Today {
  private final Clock clock;
  private final TheVersions versions;

  public BrusselsToday(Clock clock, TheVersions versions) {
    this.clock = clock;
    this.versions = versions;
  }

  @Override
  public LocalDate today() {
    return versions.today(clock.instant());
  }

  @Override
  public Instant now() {
    return clock.instant();
  }
}
