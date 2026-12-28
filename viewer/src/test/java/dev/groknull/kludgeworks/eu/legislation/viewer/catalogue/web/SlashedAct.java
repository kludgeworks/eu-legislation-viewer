// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDates;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.OneActCellar;
import java.util.List;

/** The act of {@link OneActCellar} with the CELEX number of a document of the OJ C series. */
final class SlashedAct {
  /** A CELEX number with a {@code /}. */
  static final ActIdentifier CELEX = new ActIdentifier("C/2025/03118");

  private SlashedAct() {}

  static Act act() {
    var act = OneActCellar.ACT;
    return new Act(
        CELEX,
        null,
        act.type(),
        act.titles(),
        act.dateOfDocument(),
        act.inForce(),
        act.endOfValidity(),
        List.of(),
        act.timeline(),
        new ActDates(CELEX, act.dates().own(), act.dates().amending()),
        act.amendments(),
        act.publications());
  }
}
