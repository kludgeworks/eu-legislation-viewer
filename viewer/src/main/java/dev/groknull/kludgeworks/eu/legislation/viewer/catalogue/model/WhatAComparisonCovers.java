// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Inclusions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Timeline.TwoVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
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
   *
   * @param from the earlier day
   * @param to the later day
   * @param startsOnFrom the version that starts on {@code from}, or null if none does
   * @param startsOnTo the version that starts on {@code to}, or null if none does
   */
  record AComparisonIsOfTwoVersions(
      LocalDate from, LocalDate to, @Nullable Version startsOnFrom, @Nullable Version startsOnTo)
      implements Rule<Optional<TwoVersions>> {

    @Override
    public Optional<TwoVersions> answer() {
      var earlier = startsOnFrom;
      var later = startsOnTo;
      return from.isAfter(to) || earlier == null || later == null
          ? Optional.empty()
          : Optional.of(new TwoVersions(earlier, later));
    }
  }

  /**
   * In one language, at most one version starts on a day. The original text and a consolidation can
   * start on the same day in different languages. The version of a day is the one in the reader's
   * language. If none is in that language, it is the first of them.
   *
   * @param ofTheDay the versions that start on one day. There is one at least.
   * @param language the language of the reader
   */
  record OneVersionADayInEachLanguage(List<Version> ofTheDay, Language language)
      implements Rule<Version> {
    OneVersionADayInEachLanguage {
      ofTheDay = List.copyOf(ofTheDay);
    }

    @Override
    public Version answer() {
      return ofTheDay.stream()
          .filter(version -> version.languages().contains(language))
          .findFirst()
          .orElseGet(ofTheDay::getFirst);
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
   *
   * @param versions the versions, in order
   * @param texts the tags of the texts that are built, by version
   */
  record TheActsAVersionIncludes(List<Version> versions, Map<Version, TextTags> texts)
      implements Rule<Map<Version, List<ActIdentifier>>> {
    TheActsAVersionIncludes {
      versions = List.copyOf(versions);
      texts = Map.copyOf(texts);
    }

    @Override
    public Map<Version, List<ActIdentifier>> answer() {
      var included = new HashSet<ActIdentifier>();
      var each = new HashMap<Version, List<ActIdentifier>>();
      for (var version : versions) {
        included.addAll(version.integrates());
        var acts = new ArrayList<>(version.integrates());
        var text = texts.get(version);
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
   *
   * @param versions the versions, in order
   * @param included what each version includes
   * @param from the earlier version
   * @param to the later version
   */
  record TheActsBetweenTwoVersions(
      List<Version> versions, Inclusions included, Version from, Version to)
      implements Rule<SequencedSet<ActIdentifier>> {
    TheActsBetweenTwoVersions {
      versions = List.copyOf(versions);
    }

    @Override
    public SequencedSet<ActIdentifier> answer() {
      var between = new LinkedHashSet<ActIdentifier>();
      for (var version : versions) {
        if (version.date().isAfter(from.date()) && !version.date().isAfter(to.date())) {
          between.addAll(included.of(version));
        }
      }
      return between;
    }
  }

  /**
   * A comparison can show the changes of one act only if that act is between its two versions. The
   * answer is the act, or empty if it is not between the versions.
   *
   * @param between the acts between the two versions
   * @param celex the CELEX number of the act
   */
  record OneActBetweenTheVersions(SequencedSet<ActIdentifier> between, String celex)
      implements Rule<Optional<ActIdentifier>> {
    OneActBetweenTheVersions {
      between = Collections.unmodifiableSequencedSet(new LinkedHashSet<>(between));
    }

    @Override
    public Optional<ActIdentifier> answer() {
      return between.stream().filter(each -> each.celex().equals(celex)).findFirst();
    }
  }
}
