// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActOverTime.AmendmentStart;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.AmendmentTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attributed;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ComparedTexts.AtAPlace;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Ends;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Summary;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Versions;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.TheChangesOfOneAct.OneActHasNoDayOfTheLaw;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.TheChangesOfOneAct.TheLaterTextOfAnAmendingAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.WhatThePageShows.ActThatMadeEachDifference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.WhatThePageShows.LegendNamesTheEditsShown;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.WhatThePageShows.LegendNamesTheEditsShown.Shown;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiPredicate;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
import org.springframework.plugin.core.PluginRegistry;
import org.springframework.stereotype.Service;

/**
 * Asks the rules of the changes of one act and of what the page says in its summary: the two ends
 * of a comparison, the texts of an amending act, the changes at a place, and the summary of the
 * differences that a page shows. It finds the facts that the rules read. It decides nothing about
 * the law. The versions and the history of an act come from the catalogue.
 */
@Service
public class TheChangesOfAnAct {

  private final TheHistory history;
  private final TheVersions versions;
  private final PluginRegistry<TheChangesAtAPlace, TheChangesAtAPlace.Facts> atAPlace;
  private final TheLaterTextOfAnAmendingAct laterText;
  private final OneActHasNoDayOfTheLaw noDay;
  private final LegendNamesTheEditsShown legend;
  private final ActThatMadeEachDifference madeEach;

  TheChangesOfAnAct(
      TheHistory history,
      TheVersions versions,
      List<TheChangesAtAPlace> atAPlace,
      TheLaterTextOfAnAmendingAct laterText,
      OneActHasNoDayOfTheLaw noDay,
      LegendNamesTheEditsShown legend,
      ActThatMadeEachDifference madeEach) {
    this.history = history;
    this.versions = versions;
    this.atAPlace = PluginRegistry.of(atAPlace);
    this.laterText = laterText;
    this.noDay = noDay;
    this.legend = legend;
    this.madeEach = madeEach;
  }

  /**
   * Returns the ends of the comparison of {@code act} at a canonical address.
   *
   * @param act the act
   * @param language the language
   * @param from the earlier day of the address
   * @param to the later day of the address
   * @param only the CELEX number of the act that the address limits the comparison to, or null
   * @param preparation the preparation of the act in the language
   * @param tags the tags of the texts in the language that are built, by version
   * @param resolve the source of the texts of the amending act, or null before preparation
   * @return the ends. Empty if the act has no version in the language, if a day is not the first
   *     day of a version, if From is after To, or if {@code only} is not an act between the two
   *     versions.
   */
  public Optional<Ends> ends(
      Act act,
      Language language,
      LocalDate from,
      LocalDate to,
      @Nullable String only,
      Preparation preparation,
      Map<Version, TextTags> tags,
      Ends.@Nullable ResolveAmendmentTexts resolve) {
    var timeline = versions.in(act, language);
    if (timeline.isEmpty()) {
      return Optional.empty();
    }
    var two = versions.versionsStartingOn(timeline.orElseThrow(), from, to);
    if (two.isEmpty()) {
      return Optional.empty();
    }
    var inLanguage =
        new Versions(
            language,
            timeline.orElseThrow(),
            preparation,
            versions.inclusions(timeline.orElseThrow(), tags));
    var earlier = two.orElseThrow().from();
    var later = two.orElseThrow().to();
    if (only == null) {
      return Optional.of(new Ends(act, inLanguage, earlier, later, null, null, false));
    }
    var all = inLanguage.timeline().versions();
    var through = all.getLast();
    return versions
        .oneBetween(inLanguage.included(), earlier, later, only)
        .flatMap(one ->
            history
                .firstTextOf(one, inLanguage.included(), all)
                .map(start ->
                    new Ends(
                        act,
                        inLanguage,
                        earlier,
                        later,
                        one,
                        resolve != null
                                && AmendmentTexts.settledFrom(inLanguage, start.first(), through)
                                && !AmendmentTexts.failedFrom(inLanguage, start.first(), through)
                            ? resolve.of(inLanguage, one, start, through)
                            : null,
                        resolve != null
                            && AmendmentTexts.failedFrom(inLanguage, start.first(), through))));
  }

  /**
   * Returns the texts before and after the changes of an amending act. It gathers the built texts
   * with a difference that the act made, and asks for the later text.
   *
   * @param start the text before the act and the first text that includes it
   * @param built the built texts from the first text on, in date order
   * @param changedByAct whether the act made a difference between a text and the text after it
   */
  public AmendmentTexts texts(
      AmendmentStart start, List<Version> built, BiPredicate<Version, Version> changedByAct) {
    var changes = new ArrayList<Version>();
    for (int i = 1; i < built.size(); i++) {
      if (changedByAct.test(built.get(i - 1), built.get(i))) {
        changes.add(built.get(i));
      }
    }
    return new AmendmentTexts(
        start.earlier(),
        laterText.answer(new TheLaterTextOfAnAmendingAct.Facts(start.first(), changes)));
  }

  /**
   * Returns the day on which a comparison finds the changes that do not apply yet.
   *
   * @param only the act that the comparison is limited to, or null
   * @param later the later day of the law that the address gives, or null if the caller does not
   *     ask for these changes
   * @return the day, or null if the comparison finds none of these changes
   */
  public @Nullable LocalDate dayOfTheLaw(@Nullable ActIdentifier only, @Nullable LocalDate later) {
    return later == null
        ? null
        : noDay.answer(new OneActHasNoDayOfTheLaw.Facts(only, later)).orElse(null);
  }

  /**
   * Returns the changes at the occurrences {@code eIds} of a comparison.
   *
   * @param differences the differences of the comparison, in order
   * @param eIds the eIds of the occurrences of the place
   * @param only the act that the comparison is limited to, or null
   * @param attributed the differences, each with who made it. This service gets them only for a
   *     rule that reads them.
   * @return the changes at the place. Empty if the rules need who made each difference and the
   *     viewer does not know it.
   */
  public Optional<AtAPlace> at(
      List<Difference> differences,
      List<String> eIds,
      @Nullable ActIdentifier only,
      Supplier<Optional<List<Attributed>>> attributed) {
    var facts = new TheChangesAtAPlace.Facts(differences, eIds, only, null);
    var rule = atAPlace.getRequiredPluginFor(facts);
    return rule.answer(
        rule.readsWhoMadeEach()
            ? new TheChangesAtAPlace.Facts(differences, eIds, only, attributed.get().orElse(null))
            : facts);
  }

  /**
   * Returns the summary of the differences {@code shown}, with who made each ({@link Attributed}),
   * in the order that the page shows them.
   */
  public Summary summary(List<Attributed> shown) {
    var edits =
        legend.answer(
            shown.stream()
                .map(each -> new Shown(each.difference(), each.made().attribution().corrected()))
                .toList());
    var by = madeEach.answer(shown.stream().map(each -> each.made().attribution().acts()).toList());
    return new Summary(edits.inserted(), edits.deleted(), edits.corrected(), by.orElse(null));
  }
}
