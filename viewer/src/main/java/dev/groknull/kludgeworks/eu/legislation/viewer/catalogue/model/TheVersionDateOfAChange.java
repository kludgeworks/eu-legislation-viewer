// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import org.jspecify.annotations.Nullable;

/**
 * The version date of a change is the first day of the first version whose text newly tags the
 * changed place with the amending act. An occurrence tags the place if it is an occurrence of the
 * place, or an occurrence in it. A deleted occurrence that the text keeps at the place, deleted by
 * the amending act, also tags the place: 2022/1190 deletes Article 48(9) of 2018/1862, and the text
 * of 1 August 2022 keeps the paragraph, deleted by 2022/1190. The answer is the version date, which
 * has no version if no version includes the amending act, or empty if the texts that are built do
 * not tell it.
 *
 * <p>The facts are what the texts of the versions tell, in the order of the versions ({@link
 * TheLawOfAnAct} finds them).
 *
 * @param notBuilt whether a version has no built text before the first version that newly tags the
 *     place
 * @param placeDate the day that Cellar gives for the place, or null if it gives none
 * @param newly the versions whose text newly tags the place, in order
 * @param around the first version that tags an occurrence around the place, or null if none does
 * @param included whether a version includes the amending act
 */
public record TheVersionDateOfAChange(
    boolean notBuilt,
    @Nullable LocalDate placeDate,
    List<Version> newly,
    @Nullable Version around,
    BooleanSupplier included)
    implements Rule<Optional<VersionDate>> {
  public TheVersionDateOfAChange {
    newly = List.copyOf(newly);
  }

  @Override
  public Optional<VersionDate> answer() {
    // A version before the answer has no built text: the texts do not tell the version date.
    if (notBuilt) {
      return Optional.empty();
    }
    // The version that starts on the place date gives the version date, if it newly tags the
    // place.
    var onThePlaceDate = onThePlaceDate();
    if (onThePlaceDate.isPresent()) {
      return onThePlaceDate.map(VersionDate::new);
    }
    // The first version that newly tags the place gives the version date. If no version tags the
    // place, the first version that tags an occurrence around the place gives it.
    if (!newly.isEmpty() || around != null) {
      return Optional.of(
          new VersionDate(newly.isEmpty() ? Objects.requireNonNull(around) : newly.getFirst()));
    }
    // No version tags the place. The version date has no version if no version includes the act.
    // If a version includes the act, the texts do not tell the version date.
    return included.getAsBoolean() ? Optional.empty() : Optional.of(new VersionDate(null));
  }

  private Optional<Version> onThePlaceDate() {
    var placeDate = this.placeDate;
    return newly.stream().filter(each -> each.date().equals(placeDate)).findFirst();
  }
}
