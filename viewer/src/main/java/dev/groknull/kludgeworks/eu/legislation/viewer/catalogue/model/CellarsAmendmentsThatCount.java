// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Location.Found;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * Does one of Cellar's amendments count for two texts, and at which occurrences is it. The first
 * case that is true gives the answer: the eIds of the occurrences that the amendment is at, or
 * empty if it does not count. An amendment that counts and that neither text has is at no
 * occurrence.
 *
 * {@snippet
 *  lang="properties" file="catalogue/the-history-of-an-act.feature" region="cellars-amendments-that-count"
 * }
 *
 * @param madeBetweenTheTexts whether the act of the amendment is between the two texts ({@link
 *     TheHistory#madeBetween}): a version after the earlier text, up to and including the later
 *     text, includes it, or it is an amending act between the two days
 * @param inTheEarlierText where the location of the amendment is in the earlier text. Null if that
 *     text does not have it.
 */
public record CellarsAmendmentsThatCount(
    Amendment amendment,
    boolean madeBetweenTheTexts,
    Language language,
    LocalDate later,
    @Nullable Found inTheEarlierText,
    @Nullable Found inTheLaterText)
    implements Rule<Optional<List<String>>> {

  @Override
  public Optional<List<String>> answer() {
    if (!madeBetweenTheTexts) {
      return Optional.empty();
    }
    if (!amendment.changes(language)) {
      return Optional.empty();
    }
    // A version can lag the law by weeks, so an amendment from before the earlier text still
    // counts.
    var applies = amendment.from();
    if (applies != null && applies.isAfter(later)) {
      return Optional.empty();
    }
    var found =
        amendment.role().removes() && inTheEarlierText != null ? inTheEarlierText : inTheLaterText;
    return Optional.of(found == null ? List.of() : found.eIds());
  }
}
