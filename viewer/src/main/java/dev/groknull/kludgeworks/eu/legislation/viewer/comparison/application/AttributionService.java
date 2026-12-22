// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.application;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.DatesOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Laws;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Prospective;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Texts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheLawOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attributed;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attribution;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attributions;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparisons;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.DifferenceId;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Versions;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.WhoMadeAChange;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Content;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outline;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outlined;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Tagging;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * Finds who made each difference of a comparison. The comparison comes from {@link Comparisons},
 * the outlines of its texts from the content module, and the acts and their dates from the
 * catalogue's {@link Act}. The rules are the domain's: {@link Attributed#of}.
 */
@Service
class AttributionService implements Attributions {
  private final Comparisons comparisons;
  private final Content content;
  private final Texts texts;
  private final Laws laws;
  private final TheHistory history;
  private final TheVersions theVersions;
  private final DatesOfAnAct dates;
  private final TheLawOfAnAct law;

  AttributionService(
      Comparisons comparisons,
      Content content,
      Texts texts,
      Laws laws,
      TheHistory history,
      TheVersions theVersions,
      DatesOfAnAct dates,
      TheLawOfAnAct law) {
    this.comparisons = comparisons;
    this.content = content;
    this.texts = texts;
    this.laws = laws;
    this.history = history;
    this.theVersions = theVersions;
    this.dates = dates;
    this.law = law;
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
    var amended = history.amended(act, from, to, TextTags.of(earlierOutlined), laterTags, language);
    var anyTables =
        comparison.orElseThrow().differences().stream().anyMatch(d -> !d.tables().isEmpty());
    var tableSteps =
        anyTables
            ? comparisons.tableSteps(versions.timeline(), preparation.texts(), from, to)
            : List.<WhoMadeAChange.StepTables>of();
    var found = new ArrayList<Attributed>();
    for (var difference : comparison.orElseThrow().differences()) {
      found.add(
          Attributed.of(
              act,
              included,
              from,
              to,
              difference,
              Attribution.amendmentsOf(amended, difference, laterTags, included, from, to),
              Attribution.removalsOf(amended, difference),
              tableSteps,
              theVersions,
              dates));
    }
    var unattributed =
        found.stream()
            .filter(each -> each.made().attribution().unattributed())
            .map(each -> DifferenceId.of(each.difference()))
            .collect(Collectors.toSet());
    var appeared =
        comparisons.appeared(versions.timeline(), preparation.texts(), from, to, unattributed);
    var prospective =
        day == null
            ? null
            : law.changesThatDoNotApplyYet(
                laws.of(act, language, texts.tags(preparation)), to, day);
    var each = new ArrayList<Attributed>();
    for (var attributed : found) {
      var version =
          attributed.made().attribution().unattributed()
              ? appeared.get(DifferenceId.of(attributed.difference()))
              : null;
      var placed = version == null ? attributed : attributed.appearedIn(version, included);
      each.add(prospective == null ? placed : notApplying(placed, prospective));
    }
    return Optional.of(
        new Compared(comparison.orElseThrow(), later.text(), before, outline, amended, each));
  }

  /**
   * Returns {@code attributed} with the change at its occurrence that does not apply on the day of
   * {@code prospective} yet, if there is one ({@link TheLawOfAnAct#changeThatDoesNotApplyYet}): a
   * change that the later text includes before its act applies. Returns {@code attributed} if each
   * change there applies.
   */
  private Attributed notApplying(Attributed attributed, Prospective prospective) {
    return law.changeThatDoesNotApplyYet(prospective, attributed.difference().eId())
        .map(act -> attributed.notApplyingYet(act, prospective.day()))
        .orElse(attributed);
  }

  /** Returns the outline and the tags of a text that is not stored: none. */
  private static Outlined none() {
    return new Outlined(Outline.empty(), Tagging.none());
  }
}
