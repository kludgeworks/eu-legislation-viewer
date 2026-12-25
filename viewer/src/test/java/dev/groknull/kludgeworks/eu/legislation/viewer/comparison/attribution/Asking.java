// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActsBetween;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ChangeOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Inclusions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Timeline.TwoVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.WhenChangesApply;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.CatalogueApis;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Applicability;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attributed;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.LastChange;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.StepTables;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SequencedSet;
import java.util.Set;

/**
 * Gives a test the answers of the catalogue that the comparison asks for: the acts between two
 * versions and when each change applies. The answers come from {@link CatalogueApis}.
 */
public final class Asking {
  private Asking() {}

  /** Returns the versions of {@code act} in English, the oldest first. */
  public static List<Version> versions(Act act) {
    var timeline = act.timeline();
    return CatalogueApis.histories()
        .versions(
            act, Language.ENG, timeline.first().date(), timeline.latest().date(), null, Map.of())
        .orElseThrow(() -> new AssertionError("No two versions to compare in " + act.id()))
        .timeline()
        .versions();
  }

  /** Returns the acts between {@code from} and {@code to}, and between the two of each step. */
  public static ActsBetween between(
      Inclusions included, Version from, Version to, List<StepTables> tableSteps) {
    var pairs = new LinkedHashSet<TwoVersions>();
    pairs.add(new TwoVersions(from, to));
    tableSteps.forEach(step -> pairs.add(new TwoVersions(step.from(), step.to())));
    return CatalogueApis.histories().actsBetween(included, pairs);
  }

  /** Returns the acts between {@code from} and {@code to}, in the order of the texts. */
  public static SequencedSet<ActIdentifier> between(Inclusions included, Version from, Version to) {
    return between(included, from, to, List.of()).between(from, to);
  }

  /** Returns when each change of {@code asks} applies, by the dates of {@code act}. */
  public static WhenChangesApply applying(Act act, Set<ChangeOfAnAct> asks) {
    return CatalogueApis.laws().applying(act, asks);
  }

  /** Returns who made {@code difference}, as {@link #attributed} with no table steps. */
  public static Attributed attributed(
      WhoMadeIt who,
      Act act,
      Inclusions included,
      Version from,
      Version to,
      Difference difference,
      List<Amendment> amendments,
      List<Amendment> atAndAround) {
    return attributed(who, act, included, from, to, difference, amendments, atAndAround, List.of());
  }

  /**
   * Returns who made {@code difference} and from when each change applies: {@code attributed}, then
   * {@code asks} and {@code applied} of {@code who}, with the answers of the catalogue.
   */
  public static Attributed attributed(
      WhoMadeIt who,
      Act act,
      Inclusions included,
      Version from,
      Version to,
      Difference difference,
      List<Amendment> amendments,
      List<Amendment> atAndAround,
      List<StepTables> tableSteps) {
    var acts = between(included, from, to, tableSteps);
    var found =
        who.attributed(
            act, included, from, to, acts, difference, amendments, atAndAround, tableSteps);
    var applying = applying(act, who.asks(act, from, to, found, amendments));
    return who.applied(act, included, from, to, found, amendments, applying);
  }

  /** Returns from when the change of {@code each} applies, with the answers of the catalogue. */
  public static Optional<Applicability> of(
      WhenItApplies whenItApplies,
      Act act,
      Inclusions included,
      Version from,
      Version to,
      ActIdentifier each,
      List<Amendment> amendments,
      boolean part) {
    var applying = applying(act, whenItApplies.asks(act, from, to, each, amendments, part));
    return whenItApplies.of(act, included, from, to, each, amendments, part, applying);
  }

  /** Returns what last made the provision with {@code tags} as it is, with from when it applies. */
  public static LastChange lastChange(
      WhenItApplies whenItApplies,
      Act act,
      Inclusions included,
      Version to,
      List<Difference.Tag> tags) {
    var applying = applying(act, whenItApplies.asksOfTheLastChange(act, tags));
    return whenItApplies.lastChange(act, included, to, tags, applying);
  }
}
