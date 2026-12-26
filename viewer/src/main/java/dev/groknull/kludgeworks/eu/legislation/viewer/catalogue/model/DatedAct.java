// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.WhenAnActApplies.WholeAct;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.jmolecules.ddd.annotation.ValueObject;

/**
 * What the dates of one act tell: an act itself, or an act that amends it. Each rule of the feature
 * "When an act applies" gives one of these facts.
 *
 * @param id the act
 * @param dates the dates of the act, as Cellar has them
 * @param forTheWholeAct the dates that are for the whole act
 * @param appliesFrom from which day the whole act applies
 * @param canApplyFrom the days that a provision of the act can apply from
 */
@ValueObject
public record DatedAct(
    ActIdentifier id,
    List<ActDate> dates,
    List<ActDate> forTheWholeAct,
    WholeAct appliesFrom,
    Set<LocalDate> canApplyFrom) {

  public DatedAct {
    dates = List.copyOf(dates);
    forTheWholeAct = List.copyOf(forTheWholeAct);
    canApplyFrom = Set.copyOf(canApplyFrom);
  }
}
