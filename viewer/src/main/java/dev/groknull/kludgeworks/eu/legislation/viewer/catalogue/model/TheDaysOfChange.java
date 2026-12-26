// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * On which days does an amending act change the act. Each case is one kind of {@link Applying}. The
 * first case that is true gives the answer.
 *
 * {@snippet
 *  lang="properties" file="catalogue/the-history-of-an-act.feature" region="the-days-of-change"}
 *
 * @param applying when the amending act applies, as its dates tell. Null if Cellar has no dates of
 *     it.
 */
public record TheDaysOfChange(@Nullable Applying applying) implements Rule<List<LocalDate>> {

  @Override
  public List<LocalDate> answer() {
    return switch (applying) {
      case Applying.From from -> List.of(from.day());
      case Applying.FromMoreThanOneDay parts ->
          parts.starts().stream()
              .filter(start -> !start.entryIntoForce() || start.day().equals(parts.first()))
              .map(Applying.Start::day)
              .toList();
      case Applying.InForce inForce -> List.of(inForce.day());
      case null, default -> List.of();
    };
  }
}
