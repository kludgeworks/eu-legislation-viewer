// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Inclusions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * The act that the tags name was the last act to change the occurrence. So its step is in no text
 * before the texts of the acts that only Cellar names, even if an earlier text includes it. The
 * answer is the text of the step of the act, or empty if no text between the two texts has it. The
 * first rule that applies gives the answer.
 *
 * @param act the act that the tags name
 * @param together the acts that changed the occurrence together with it, with the act itself
 * @param lastTextOfCellarsActs the date of the last text of the acts that only Cellar names. Null
 *     if Cellar names no other act.
 * @param textsBetween the versions after the earlier text, up to the later text, in order
 * @param included the acts that each text includes
 */
record TaggedActWasLast(
    ActIdentifier act,
    Set<ActIdentifier> together,
    @Nullable LocalDate lastTextOfCellarsActs,
    List<Version> textsBetween,
    Inclusions included)
    implements Rule<Optional<Version>> {
  TaggedActWasLast {
    together = Set.copyOf(together);
    textsBetween = List.copyOf(textsBetween);
  }

  @Override
  public Optional<Version> answer() {
    var afterCellar = afterCellar();
    // If the act changed the occurrence together with other acts, its step is in the first text
    // from the last text of Cellar's acts that has all of them.
    var withTheOthers =
        afterCellar.stream()
            .filter(v -> new HashSet<>(included.of(v)).containsAll(together))
            .findFirst();
    if (withTheOthers.isPresent()) {
      return withTheOthers;
    }
    // Else its step is in the first text from the last text of Cellar's acts that includes it.
    var afterTheActsOfCellar =
        afterCellar.stream().filter(v -> included.includes(v, act)).findFirst();
    if (afterTheActsOfCellar.isPresent()) {
      return afterTheActsOfCellar;
    }
    // Else its step is in the first text between the two texts that includes it.
    return textsBetween.stream().filter(v -> included.includes(v, act)).findFirst();
  }

  /** Returns the texts between the two texts from the last text of Cellar's acts, in order. */
  private List<Version> afterCellar() {
    return textsBetween.stream()
        .filter(v -> lastTextOfCellarsActs == null || !v.date().isBefore(lastTextOfCellarsActs))
        .toList();
  }
}
