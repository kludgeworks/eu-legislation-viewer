// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.application;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ChangeOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Histories;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Laws;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Texts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Timeline.TwoVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attributed;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attributions;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparisons;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.DifferenceId;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.StepTables;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Versions;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.WhoMadeIt;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Content;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outline;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outlined;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Tagging;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * Finds who made each difference of a comparison. The comparison comes from {@link Comparisons},
 * the outlines of its texts from the content module, and the acts and their dates from the
 * catalogue's {@link Histories} and {@link Laws}, which it asks one time for each question of the
 * comparison. The rules are the domain's: {@link WhoMadeIt#attributed}.
 */
@Service
class AttributionService implements Attributions {
  private final Comparisons comparisons;
  private final Content content;
  private final Texts texts;
  private final Laws laws;
  private final Histories histories;
  private final WhoMadeIt who;

  AttributionService(
      Comparisons comparisons,
      Content content,
      Texts texts,
      Laws laws,
      Histories histories,
      WhoMadeIt who) {
    this.comparisons = comparisons;
    this.content = content;
    this.texts = texts;
    this.laws = laws;
    this.histories = histories;
    this.who = who;
  }

  @Override
  public Optional<Compared> of(
      Act act, Versions versions, Version from, Version to, @Nullable LocalDate day) {
    var language = versions.language();
    var preparation = versions.preparation();
    var included = versions.included();
    if (!(preparation.texts().get(from) instanceof Text.Ready earlier)
        || !(preparation.texts().get(to) instanceof Text.Ready later)) {
      return Optional.empty();
    }
    var comparison = comparisons.between(earlier.text(), later.text());
    if (comparison.isEmpty()) {
      return Optional.empty();
    }
    var earlierOutlined = content.outlined(earlier.text()).orElseGet(AttributionService::none);
    var laterOutlined = content.outlined(later.text()).orElseGet(AttributionService::none);
    var before = earlierOutlined.outline();
    var outline = laterOutlined.outline();
    var laterTags = TextTags.of(laterOutlined);
    var amended =
        histories.amended(act, from, to, TextTags.of(earlierOutlined), laterTags, language);
    var anyTables =
        comparison.orElseThrow().differences().stream().anyMatch(d -> !d.tables().isEmpty());
    var tableSteps =
        anyTables
            ? comparisons.tableSteps(versions.timeline(), preparation.texts(), from, to)
            : List.<StepTables>of();
    var pairs = new LinkedHashSet<TwoVersions>();
    pairs.add(new TwoVersions(from, to));
    tableSteps.forEach(step -> pairs.add(new TwoVersions(step.from(), step.to())));
    var between = histories.actsBetween(included, pairs);
    var found = new ArrayList<Attributed>();
    var amendments = new ArrayList<List<Amendment>>();
    for (var difference : comparison.orElseThrow().differences()) {
      var ofTheOccurrence = who.amendmentsOf(amended, difference, laterTags, included, from, to);
      amendments.add(ofTheOccurrence);
      found.add(
          who.attributed(
              act,
              included,
              from,
              to,
              between,
              difference,
              ofTheOccurrence,
              who.atAndAround(amended, difference),
              tableSteps));
    }
    var asks = new HashSet<ChangeOfAnAct>();
    for (var i = 0; i < found.size(); i++) {
      asks.addAll(who.asks(act, from, to, found.get(i), amendments.get(i)));
    }
    var applying = laws.applying(act, asks);
    for (var i = 0; i < found.size(); i++) {
      found.set(i, who.applied(act, included, from, to, found.get(i), amendments.get(i), applying));
    }
    var unattributed =
        found.stream()
            .filter(who::namesNoAct)
            .map(each -> DifferenceId.of(each.difference()))
            .collect(Collectors.toSet());
    var appeared =
        comparisons.appeared(versions.timeline(), preparation.texts(), from, to, unattributed);
    // A change that the later text includes before its act applies does not apply on the day yet.
    var notApplying =
        day == null
            ? null
            : laws.notApplyingYet(
                laws.of(act, language, texts.tags(preparation)),
                to,
                day,
                found.stream().map(each -> each.difference().eId()).toList());
    var each = new ArrayList<Attributed>();
    for (var attributed : found) {
      var version = appeared.get(DifferenceId.of(attributed.difference()));
      var placed = version == null ? attributed : who.appearedIn(attributed, version, included);
      each.add(
          notApplying == null
              ? placed
              : notApplying
                  .at(placed.difference().eId())
                  .map(prospective -> placed.notApplyingYet(prospective, notApplying.day()))
                  .orElse(placed));
    }
    return Optional.of(
        new Compared(comparison.orElseThrow(), later.text(), before, outline, amended, each));
  }

  /** Returns the outline and the tags of a text that is not stored: none. */
  private static Outlined none() {
    return new Outlined(Outline.empty(), Tagging.none());
  }
}
