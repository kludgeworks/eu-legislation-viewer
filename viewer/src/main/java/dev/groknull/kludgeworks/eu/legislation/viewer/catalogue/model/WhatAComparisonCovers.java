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
 * The feature "What a comparison covers": its rules, in the order of the feature. {@link
 * TheVersions} applies the rules.
 */
public final class WhatAComparisonCovers {

  private WhatAComparisonCovers() {}

  /**
   * The answer is the two versions, or empty if a day is not the first day of a version, or if From
   * is after To.
   *
   * {@snippet
   *  lang="properties" file="catalogue/what-a-comparison-covers.feature" region="a-comparison-is-of-two-versions"
   * }
   *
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
   * In one language, at most one version starts on a day. If no version of the day is in the
   * reader's language, the version of the day is the first of them.
   *
   * {@snippet
   *  lang="properties" file="catalogue/what-a-comparison-covers.feature" region="one-version-a-day-in-each-language"
   * }
   *
   * @param ofTheDay the versions that start on one day. There is one at least.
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
   * {@link TextTags#named} gives where the text tags an act. The answer is the acts that each
   * version includes, by version: Cellar's list, in its order, then the acts that its text tags
   * first.
   *
   * {@snippet
   *  lang="properties" file="catalogue/what-a-comparison-covers.feature" region="the-acts-a-version-includes"
   * }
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
   * {@snippet
   *  lang="properties" file="catalogue/what-a-comparison-covers.feature" region="the-acts-between-two-versions"
   * }
   *
   * @param included what each version includes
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
   * The answer is the act, or empty if it is not between the versions.
   *
   * {@snippet
   *  lang="properties" file="catalogue/what-a-comparison-covers.feature" region="one-act-between-the-versions"
   * }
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
