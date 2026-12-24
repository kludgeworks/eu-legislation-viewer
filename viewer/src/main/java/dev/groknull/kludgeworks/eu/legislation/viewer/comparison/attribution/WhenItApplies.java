// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution;

import static java.util.Comparator.naturalOrder;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ChangeOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Inclusions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.WhenChangesApply;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Applicability;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Applicability.Corrects;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Tag;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.LastChange;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.Neighbours.LastChangeOfANeighbour;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.WhenAChangeApplies.CorrigendumCorrectsFromTheStart;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.WhenAChangeApplies.TheClauseOfTheDate;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.plugin.core.PluginRegistry;
import org.springframework.stereotype.Service;

/**
 * Asks the rules of from when a change applies, and of what last made a neighbour as it is. It
 * finds the facts that the rules read and gives each answer to the facts of the next rule. The
 * catalogue tells when each change that a method {@code asks} gives applies.
 */
@Service
public class WhenItApplies {

  private final PluginRegistry<TheDaysOfAChange, TheDaysOfAChange.Facts> days;
  private final TheClauseOfTheDate clauseOfTheDate;
  private final CorrigendumCorrectsFromTheStart fromTheStart;
  private final LastChangeOfANeighbour lastChangeOfANeighbour;

  WhenItApplies(
      List<TheDaysOfAChange> days,
      TheClauseOfTheDate clauseOfTheDate,
      CorrigendumCorrectsFromTheStart fromTheStart,
      LastChangeOfANeighbour lastChangeOfANeighbour) {
    this.days = PluginRegistry.of(days);
    this.clauseOfTheDate = clauseOfTheDate;
    this.fromTheStart = fromTheStart;
    this.lastChangeOfANeighbour = lastChangeOfANeighbour;
  }

  /** Returns the change of {@code each} that {@link #of} asks about. Empty for a corrigendum. */
  public Set<ChangeOfAnAct> asks(
      Act act,
      Version from,
      Version to,
      ActIdentifier each,
      List<Amendment> amendments,
      boolean part) {
    if (each.corrigendum()) {
      return Set.of();
    }
    return Set.of(new ChangeOfAnAct(each, days(act, each, part, amendments, from, to)));
  }

  /**
   * Returns when the change that {@code each} made to a difference applies, in the comparison of
   * {@code from} with {@code to}. A corrigendum corrects from the start. For an amending act, the
   * days that may choose its date are those of {@link TheDaysOfAChange}. Returns empty where
   * nothing can be said.
   *
   * @param part whether the sidenote names the act for a part of it
   * @param amendments Cellar's amendments of the occurrence of the difference
   * @param applying when the changes that {@link #asks} gives apply
   */
  public Optional<Applicability> of(
      Act act,
      Inclusions included,
      Version from,
      Version to,
      ActIdentifier each,
      List<Amendment> amendments,
      boolean part,
      WhenChangesApply applying) {
    if (each.corrigendum()) {
      return Optional.of(corrects(act, included, from, to, each));
    }
    return of(each, days(act, each, part, amendments, from, to), applying);
  }

  /**
   * Returns when {@code amending} applies, as its dates tell, with the clause that sets the date
   * ({@link TheClauseOfTheDate}). {@code days} are the days that Cellar gives for the place.
   * Returns empty where Cellar has no dates of the act and no one day for the place, or where
   * nothing can be said.
   */
  public Optional<Applicability> of(
      ActIdentifier amending, Set<LocalDate> days, WhenChangesApply applying) {
    return applying
        .of(amending, days)
        .flatMap(
            applies -> clauseOfTheDate.answer(new TheClauseOfTheDate.Facts(amending, applies)));
  }

  /** Returns the days that can give the date of a part of {@code amending} ({@link #days}). */
  public Set<LocalDate> daysOfAPart(Act act, ActIdentifier amending, Version from, Version to) {
    return days(act, amending, true, List.of(), from, to);
  }

  /** Returns the days that can give the date of the change of {@code amending}. */
  private Set<LocalDate> days(
      Act act,
      ActIdentifier amending,
      boolean part,
      List<Amendment> amendments,
      Version from,
      Version to) {
    var facts =
        new TheDaysOfAChange.Facts(
            part, amending, act.dates().datesOf(amending), amendments, from, to);
    return days.getRequiredPluginFor(facts).answer(facts);
  }

  /**
   * Returns how {@code corrigendum} corrects its act ({@link CorrigendumCorrectsFromTheStart}),
   * with the first text after {@code from}, up to {@code to}, that has it.
   */
  public Corrects corrects(
      Act act, Inclusions included, Version from, Version to, ActIdentifier corrigendum) {
    var corrected = corrigendum.corrected().orElseThrow();
    return fromTheStart.answer(
        new CorrigendumCorrectsFromTheStart.Facts(
            corrigendum,
            corrected,
            act.dates().datesOf(corrected),
            firstIncluding(included, from, to, corrigendum).map(Version::date).orElse(null)));
  }

  /**
   * Returns the first version after {@code from}, up to {@code to}, that includes {@code amending}.
   */
  public Optional<Version> firstIncluding(
      Inclusions included, Version from, Version to, ActIdentifier amending) {
    return included.timeline().versions().stream()
        .filter(v -> v.date().isAfter(from.date()) && !v.date().isAfter(to.date()))
        .filter(v -> included.includes(v, amending))
        .findFirst();
  }

  /** Returns the changes that {@link #lastChange} asks about: of {@code act} and of each tag. */
  public Set<ChangeOfAnAct> asksOfTheLastChange(Act act, List<Tag> tags) {
    var asks = new HashSet<ChangeOfAnAct>();
    asks.add(new ChangeOfAnAct(act.id(), Set.of()));
    tags.forEach(tag -> asks.add(new ChangeOfAnAct(new ActIdentifier(tag.act()), Set.of())));
    return asks;
  }

  /**
   * Returns what last made the provision whose tags are {@code tags} as it is, in the texts of
   * {@code act} up to {@code to} ({@link LastChangeOfANeighbour}), with from when that change
   * applies.
   *
   * @param applying when the changes that {@link #asksOfTheLastChange} gives apply
   */
  public LastChange lastChange(
      Act act, Inclusions included, Version to, List<Tag> tags, WhenChangesApply applying) {
    var firstIncluded = new HashMap<ActIdentifier, LocalDate>();
    for (var tag : tags) {
      var each = new ActIdentifier(tag.act());
      included.timeline().versions().stream()
          .filter(version -> !version.date().isAfter(to.date()))
          .filter(version -> included.includes(version, each))
          .map(Version::date)
          .min(naturalOrder())
          .ifPresent(day -> firstIncluded.put(each, day));
    }
    return switch (lastChangeOfANeighbour.answer(
        new LastChangeOfANeighbour.Facts(tags, firstIncluded))) {
      case LastChangeOfANeighbour.Last.ByTag(var last) -> {
        var each = new ActIdentifier(last.act());
        yield new LastChange.ByAct(
            each, last.modification(), of(each, Set.of(), applying).orElse(null));
      }
      case LastChangeOfANeighbour.Last.AsAdopted() ->
          new LastChange.Original(of(act.id(), Set.of(), applying).orElse(null));
    };
  }
}
