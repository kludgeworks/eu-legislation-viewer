// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Location.Found;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;
import org.springframework.core.annotation.Order;

/**
 * The rule point "does one of Cellar's amendments count for two texts, and at which occurrences is
 * it". Each case of the rule is a class here. The first case that is true gives the answer: the
 * eIds of the occurrences that the amendment is at, or empty if it does not count. An amendment
 * that counts and that neither text has is at no occurrence.
 */
@Kludgement(group = RuleGroup.THE_HISTORY_OF_AN_ACT, name = "cellars-amendments-that-count")
public interface CellarsAmendmentsThatCount
    extends Rule<CellarsAmendmentsThatCount.Facts, Optional<List<String>>> {

  /**
   * The facts that the rules read.
   *
   * @param amendment the amendment
   * @param madeBetweenTheTexts whether the act of the amendment is between the two texts ({@link
   *     TheHistory#madeBetween}): a version after the earlier text, up to and including the later
   *     text, includes it, or it is an amending act between the two days
   * @param language the language of the two texts
   * @param later the date of the later text
   * @param inTheEarlierText where the location of the amendment is in the earlier text. Null if
   *     that text does not have it.
   * @param inTheLaterText the same for the later text
   */
  @ValueObject
  record Facts(
      Amendment amendment,
      boolean madeBetweenTheTexts,
      Language language,
      LocalDate later,
      @Nullable Found inTheEarlierText,
      @Nullable Found inTheLaterText) {}

  /** An amendment that no act between the two texts made does not count. */
  @Order(10)
  final class NotMadeBetweenTheTexts implements CellarsAmendmentsThatCount {
    @Override
    public boolean supports(Facts facts) {
      return !facts.madeBetweenTheTexts();
    }

    @Override
    public Optional<List<String>> answer(Facts facts) {
      return Optional.empty();
    }
  }

  /** An amendment that does not change the text in the language does not count. */
  @Order(20)
  final class NotInTheLanguage implements CellarsAmendmentsThatCount {
    @Override
    public boolean supports(Facts facts) {
      return !facts.amendment().changes(facts.language());
    }

    @Override
    public Optional<List<String>> answer(Facts facts) {
      return Optional.empty();
    }
  }

  /**
   * An amendment that applies only after the later text does not count. It is a later part of the
   * act, and the later text does not have that part. An amendment that applies before the earlier
   * text counts: a version can lag the law by weeks, so its date does not tell what the version
   * already contains.
   */
  @Order(30)
  final class AppliesAfterTheLaterText implements CellarsAmendmentsThatCount {
    @Override
    public boolean supports(Facts facts) {
      var applies = facts.amendment().from();
      return applies != null && applies.isAfter(facts.later());
    }

    @Override
    public Optional<List<String>> answer(Facts facts) {
      return Optional.empty();
    }
  }

  /**
   * Else the amendment counts, and it is on one of the two texts:
   *
   * <ul>
   *   <li>A deletion or a repeal is on the earlier text, else on the later text. The later text has
   *       the place of a deletion where it keeps the deleted occurrence, and the earlier text does
   *       not have it where it came before the occurrence. For example, 2021/255 repeals point
   *       6.8.5.5 of 2015/1998, which came in after the text of 15 November 2015: in the comparison
   *       of that text with the text of 15 March 2021, the repeal is at the later text's kept
   *       deletion.
   *   <li>An addition or a replacement is on the later text.
   * </ul>
   */
  @Order(40)
  final class OnOneOfTheTwoTexts implements CellarsAmendmentsThatCount {
    @Override
    public Optional<List<String>> answer(Facts facts) {
      var earlier = facts.inTheEarlierText();
      var found =
          facts.amendment().role().removes() && earlier != null ? earlier : facts.inTheLaterText();
      return Optional.of(found == null ? List.of() : found.eIds());
    }
  }
}
