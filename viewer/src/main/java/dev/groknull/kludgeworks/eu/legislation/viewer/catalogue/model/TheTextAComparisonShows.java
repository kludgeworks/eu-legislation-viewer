// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amended;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Divergence;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** The feature "The text a comparison shows": its rules, in the order of the feature. */
public final class TheTextAComparisonShows {

  private TheTextAComparisonShows() {}

  /**
   * The answer is the version whose text the comparison shows.
   *
   * {@snippet
   *  lang="properties" file="catalogue/the-text-a-comparison-shows.feature" region="the-text-for-a-day"
   * }
   *
   * @param applies the version in the language that applies on the day, or null before the first
   */
  record TheTextForADay(@Nullable Version applies, List<Divergence> ofTheDay)
      implements Rule<Optional<Version>> {
    TheTextForADay {
      ofTheDay = List.copyOf(ofTheDay);
    }

    @Override
    public Optional<Version> answer() {
      var applies = this.applies;
      if (applies == null) {
        return Optional.empty();
      }
      return ofTheDay.stream()
          .filter(each -> each.kind() == Divergence.Kind.PENDING)
          .map(Divergence::included)
          .filter(Objects::nonNull)
          .filter(included -> included.date().isAfter(applies.date()))
          .max(Comparator.comparing(Version::date))
          .or(() -> Optional.of(applies));
    }
  }

  /**
   * The answer is the act of a change of the occurrence that does not apply yet. It is empty if the
   * occurrence has no such change.
   *
   * {@snippet
   *  lang="properties" file="catalogue/the-text-a-comparison-shows.feature" region="changes-that-do-not-apply-yet"
   * }
   *
   * @param changed the act of each prospective amendment of the day, by the eId of the occurrence
   *     of the text that it changes
   */
  record ChangesThatDoNotApplyYet(String occurrence, Map<String, ActIdentifier> changed)
      implements Rule<Optional<ActIdentifier>> {
    ChangesThatDoNotApplyYet {
      changed = Collections.unmodifiableMap(new LinkedHashMap<>(changed));
    }

    @Override
    public Optional<ActIdentifier> answer() {
      var itself = changed.get(occurrence);
      if (itself != null) {
        return Optional.of(itself);
      }
      return changed.entrySet().stream()
          .filter(each ->
              Amended.in(occurrence, each.getKey()) || Amended.in(each.getKey(), occurrence))
          .findFirst()
          .map(Map.Entry::getValue);
    }
  }
}
