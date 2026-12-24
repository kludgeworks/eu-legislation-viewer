// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Inclusions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Timeline.TwoVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SequencedSet;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * The feature "What a comparison covers": its rules, in the order of the feature. A rule reads
 * facts and gives one new fact. It does not call another rule: {@link TheVersions} applies the
 * rules.
 */
public final class WhatAComparisonCovers {

  private WhatAComparisonCovers() {}

  /**
   * A comparison is between the first days of two versions, the earlier first. The answer is the
   * two versions, or empty if a day is not the first day of a version, or if From is after To.
   */
  @Kludgement(group = RuleGroup.WHAT_A_COMPARISON_COVERS, name = "a-comparison-is-of-two-versions")
  static final class AComparisonIsOfTwoVersions
      implements Rule<AComparisonIsOfTwoVersions.Facts, Optional<TwoVersions>> {

    /**
     * The facts that the rule reads.
     *
     * @param from the earlier day
     * @param to the later day
     * @param startsOnFrom the version that starts on {@code from}, or null if none does
     * @param startsOnTo the version that starts on {@code to}, or null if none does
     */
    @ValueObject
    record Facts(
        LocalDate from,
        LocalDate to,
        @Nullable Version startsOnFrom,
        @Nullable Version startsOnTo) {}

    @Override
    public Optional<TwoVersions> answer(AComparisonIsOfTwoVersions.Facts facts) {
      var from = facts.startsOnFrom();
      var to = facts.startsOnTo();
      return facts.from().isAfter(facts.to()) || from == null || to == null
          ? Optional.empty()
          : Optional.of(new TwoVersions(from, to));
    }
  }

  /**
   * In one language, at most one version starts on a day. The original text and a consolidation can
   * start on the same day in different languages. The version of a day is the one in the reader's
   * language. If none is in that language, it is the first of them.
   */
  @Kludgement(
      group = RuleGroup.WHAT_A_COMPARISON_COVERS,
      name = "one-version-a-day-in-each-language")
  static final class OneVersionADayInEachLanguage
      implements Rule<OneVersionADayInEachLanguage.Facts, Version> {

    /**
     * The facts that the rule reads.
     *
     * @param ofTheDay the versions that start on one day. There is one at least.
     * @param language the language of the reader
     */
    @ValueObject
    record Facts(List<Version> ofTheDay, Language language) {
      Facts {
        ofTheDay = List.copyOf(ofTheDay);
      }
    }

    @Override
    public Version answer(OneVersionADayInEachLanguage.Facts facts) {
      return facts.ofTheDay().stream()
          .filter(version -> version.languages().contains(facts.language()))
          .findFirst()
          .orElseGet(facts.ofTheDay()::getFirst);
    }
  }

  /**
   * A version includes the acts that Cellar lists for it, and the acts that its own text tags
   * first: no earlier version includes them, by Cellar's list or by the tags of an earlier text
   * that the viewer builds. If the viewer does not build a text, only Cellar's list counts for it.
   * The text tags an act at an occurrence, at a deleted occurrence that it keeps, at its title, or
   * elsewhere in the text ({@link TextTags#named}). The answer is the acts that each version
   * includes, by version: Cellar's list, in its order, then the acts that its text tags first.
   *
   * <p>For example, the version of 767/2008 of 29 December 2017 tags 17 occurrences with 2017/2226,
   * but Cellar lists 2017/2226 only from the version of 11 June 2019.
   */
  @Kludgement(group = RuleGroup.WHAT_A_COMPARISON_COVERS, name = "the-acts-a-version-includes")
  static final class TheActsAVersionIncludes
      implements Rule<TheActsAVersionIncludes.Facts, Map<Version, List<ActIdentifier>>> {

    /**
     * The facts that the rule reads.
     *
     * @param versions the versions, in order
     * @param texts the tags of the texts that are built, by version
     */
    @ValueObject
    record Facts(List<Version> versions, Map<Version, TextTags> texts) {
      Facts {
        versions = List.copyOf(versions);
        texts = Map.copyOf(texts);
      }
    }

    @Override
    public Map<Version, List<ActIdentifier>> answer(TheActsAVersionIncludes.Facts facts) {
      var included = new HashSet<ActIdentifier>();
      var each = new HashMap<Version, List<ActIdentifier>>();
      for (var version : facts.versions()) {
        included.addAll(version.integrates());
        var acts = new ArrayList<>(version.integrates());
        var text = facts.texts().get(version);
        if (text != null) {
          var first =
              text.named().stream()
                  .filter(act -> !included.contains(act))
                  .sorted(Comparator.comparing(ActIdentifier::celex))
                  .toList();
          acts.addAll(first);
          included.addAll(first);
        }
        each.put(version, List.copyOf(acts));
      }
      return each;
    }
  }

  /**
   * The acts between two versions are the acts that the versions after From include, up to and with
   * To, in the order of the versions. Corrigenda are among them. The amending acts between two days
   * ({@link TheHistoryOfAnAct.TheAmendingActsBetweenTwoDays}) do not include the corrigenda.
   */
  @Kludgement(group = RuleGroup.WHAT_A_COMPARISON_COVERS, name = "the-acts-between-two-versions")
  static final class TheActsBetweenTwoVersions
      implements Rule<TheActsBetweenTwoVersions.Facts, SequencedSet<ActIdentifier>> {

    /**
     * The facts that the rule reads.
     *
     * @param versions the versions, in order
     * @param included what each version includes
     * @param from the earlier version
     * @param to the later version
     */
    @ValueObject
    record Facts(List<Version> versions, Inclusions included, Version from, Version to) {
      Facts {
        versions = List.copyOf(versions);
      }
    }

    @Override
    public SequencedSet<ActIdentifier> answer(TheActsBetweenTwoVersions.Facts facts) {
      var between = new LinkedHashSet<ActIdentifier>();
      for (var version : facts.versions()) {
        if (version.date().isAfter(facts.from().date())
            && !version.date().isAfter(facts.to().date())) {
          between.addAll(facts.included().of(version));
        }
      }
      return between;
    }
  }

  /**
   * A comparison can show the changes of one act only if that act is between its two versions. The
   * answer is the act, or empty if it is not between the versions.
   */
  @Kludgement(group = RuleGroup.WHAT_A_COMPARISON_COVERS, name = "one-act-between-the-versions")
  static final class OneActBetweenTheVersions
      implements Rule<OneActBetweenTheVersions.Facts, Optional<ActIdentifier>> {

    /**
     * The facts that the rule reads.
     *
     * @param between the acts between the two versions
     * @param celex the CELEX number of the act
     */
    @ValueObject
    record Facts(SequencedSet<ActIdentifier> between, String celex) {
      Facts {
        between = Collections.unmodifiableSequencedSet(new LinkedHashSet<>(between));
      }
    }

    @Override
    public Optional<ActIdentifier> answer(OneActBetweenTheVersions.Facts facts) {
      return facts.between().stream()
          .filter(each -> each.celex().equals(facts.celex()))
          .findFirst();
    }
  }
}
