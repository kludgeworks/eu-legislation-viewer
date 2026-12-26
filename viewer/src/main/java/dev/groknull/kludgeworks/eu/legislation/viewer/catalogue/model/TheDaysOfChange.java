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
 * @param applying when the amending act applies, as its dates tell. Null if Cellar has no dates of
 *     it.
 */
public record TheDaysOfChange(@Nullable Applying applying) implements Rule<List<LocalDate>> {

  @Override
  public List<LocalDate> answer() {
    return switch (applying) {
      // An act that applies from one day changes the act on that day.
      case Applying.From from -> List.of(from.day());
      // An act that applies from more than one day changes the act on each day from which a part
      // of it applies. Its entry into force is such a day only if it is the first day from which a
      // part applies.
      case Applying.FromMoreThanOneDay parts ->
          parts.starts().stream()
              .filter(start -> !start.entryIntoForce() || start.day().equals(parts.first()))
              .map(Applying.Start::day)
              .toList();
      // An act in force changes the act on the day of its entry into force if Cellar does not tell
      // from when it applies.
      case Applying.InForce inForce -> List.of(inForce.day());
      // Else the act applies from a day that Cellar does not know, or Cellar has no dates of it: it
      // changes the act on no day.
      case null, default -> List.of();
    };
  }
}
