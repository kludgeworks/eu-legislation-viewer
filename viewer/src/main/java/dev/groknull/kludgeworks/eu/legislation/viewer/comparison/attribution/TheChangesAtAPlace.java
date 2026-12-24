// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextOccurrences;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attributed;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ComparedTexts.AtAPlace;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;
import org.springframework.core.annotation.Order;

/**
 * The changes at the place of a change. The answer is the differences at the place, with the act
 * that made them if the place has no difference of its own. Empty if the viewer does not know who
 * made each difference. The first rule that applies gives the answer.
 */
@Kludgement(group = RuleGroup.THE_CHANGES_OF_ONE_ACT)
interface TheChangesAtAPlace extends Rule<TheChangesAtAPlace.Facts, Optional<AtAPlace>> {

  /**
   * The facts that the rules read.
   *
   * @param differences the differences of the comparison, in order
   * @param eIds the eIds of the occurrences of the place
   * @param only the act that the comparison is limited to, or null
   * @param attributed the differences, each with who made it. Null if the viewer does not know who
   *     made them, or if the rule does not read them ({@link #readsWhoMadeEach})
   */
  @ValueObject
  record Facts(
      List<Difference> differences,
      List<String> eIds,
      @Nullable ActIdentifier only,
      @Nullable List<Attributed> attributed) {
    public Facts {
      differences = List.copyOf(differences);
      eIds = List.copyOf(eIds);
      attributed = attributed == null ? null : List.copyOf(attributed);
    }
  }

  /**
   * Returns whether this rule reads who made each difference. That attribution is costly, so the
   * facts have it only for a rule that reads it.
   */
  default boolean readsWhoMadeEach() {
    return false;
  }

  /**
   * The differences at a place are the differences of its occurrences and of the occurrences in
   * them. If there are none, it is the one difference of the nearest occurrence that holds one of
   * the occurrences ({@link Difference#holds}). For example, a chapter that an act inserted whole
   * is one difference, and an article in the chapter has no difference of its own, although its eId
   * does not start with the chapter's (art_22b in cpt_IIIa of 767/2008).
   */
  @Kludgement(name = "differences-at-a-place")
  @Order(10)
  final class DifferencesAtAPlace implements TheChangesAtAPlace {
    @Override
    public boolean supports(Facts facts) {
      return facts.only() == null || !found(facts).isEmpty();
    }

    @Override
    public Optional<AtAPlace> answer(Facts facts) {
      return Optional.of(new AtAPlace(found(facts), null));
    }

    private static List<Difference> found(Facts facts) {
      var eIds = facts.eIds();
      var within =
          facts.differences().stream()
              .filter(each ->
                  eIds.stream()
                      .anyMatch(eId -> each.eId().equals(eId) || each.eId().startsWith(eId + "/")))
              .toList();
      if (!within.isEmpty()) {
        return within;
      }
      return facts.differences().stream()
          .filter(each -> eIds.stream().anyMatch(each::holds))
          .max(Comparator.comparingInt(each -> each.eId().length()))
          .map(List::of)
          .orElseGet(List::of);
    }
  }

  /**
   * Cellar can give a chapter of an annex as the place of a change, while the text keeps the
   * chapter flat. Its points and its attachments then stand beside it, not in it ({@link
   * TextOccurrences#holds}), and the chapter has no difference of its own. The changes of the act
   * there are the differences that the act made in the points and the attachments that the chapter
   * holds.
   */
  @Kludgement(name = "chapter-the-annex-keeps-flat")
  @Order(20)
  final class ChapterTheAnnexKeepsFlat implements TheChangesAtAPlace {
    @Override
    public boolean readsWhoMadeEach() {
      return true;
    }

    @Override
    public Optional<AtAPlace> answer(Facts facts) {
      var only = facts.only();
      return Optional.ofNullable(facts.attributed())
          .map(attributed ->
              attributed.stream()
                  .filter(each ->
                      facts.eIds().stream()
                          .anyMatch(place -> TextOccurrences.holds(place, each.difference().eId())))
                  .filter(each -> each.made().attribution().acts().contains(only))
                  .map(Attributed::difference)
                  .toList())
          .map(made -> new AtAPlace(made, made.isEmpty() ? null : only));
    }
  }
}
