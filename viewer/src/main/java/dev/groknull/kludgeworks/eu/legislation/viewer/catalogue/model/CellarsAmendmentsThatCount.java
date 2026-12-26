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
 * @param amendment the amendment
 * @param madeBetweenTheTexts whether the act of the amendment is between the two texts ({@link
 *     TheHistory#madeBetween}): a version after the earlier text, up to and including the later
 *     text, includes it, or it is an amending act between the two days
 * @param language the language of the two texts
 * @param later the date of the later text
 * @param inTheEarlierText where the location of the amendment is in the earlier text. Null if that
 *     text does not have it.
 * @param inTheLaterText the same for the later text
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
    // An amendment that no act between the two texts made does not count.
    if (!madeBetweenTheTexts) {
      return Optional.empty();
    }
    // An amendment that does not change the text in the language does not count.
    if (!amendment.changes(language)) {
      return Optional.empty();
    }
    // An amendment that applies only after the later text does not count. It is a later part of
    // the act, and the later text does not have that part. An amendment that applies before the
    // earlier text counts: a version can lag the law by weeks, so its date does not tell what the
    // version already contains.
    var applies = amendment.from();
    if (applies != null && applies.isAfter(later)) {
      return Optional.empty();
    }
    // Else the amendment counts, and it is on one of the two texts:
    // - A deletion or a repeal is on the earlier text, else on the later text. The later text has
    //   the place of a deletion where it keeps the deleted occurrence, and the earlier text does
    //   not have it where it came before the occurrence. For example, 2021/255 repeals point
    //   6.8.5.5 of 2015/1998, which came in after the text of 15 November 2015: in the comparison
    //   of that text with the text of 15 March 2021, the repeal is at the later text's kept
    //   deletion.
    // - An addition or a replacement is on the later text.
    var found =
        amendment.role().removes() && inTheEarlierText != null ? inTheEarlierText : inTheLaterText;
    return Optional.of(found == null ? List.of() : found.eIds());
  }
}
