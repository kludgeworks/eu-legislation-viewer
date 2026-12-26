// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextOccurrences;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attributed;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ComparedTexts.AtAPlace;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * The changes at the place of a change: the differences at the place ({@link DifferencesAtAPlace}),
 * else the differences that the act made in a chapter that the annex keeps flat ({@link
 * ChapterTheAnnexKeepsFlat}). {@link TheChangesOfAnAct} asks them in that order.
 */
final class TheChangesAtAPlace {

  private TheChangesAtAPlace() {}

  /**
   * The differences at a place are the differences of its occurrences and of the occurrences in
   * them. If there are none, it is the one difference of the nearest occurrence that holds one of
   * the occurrences ({@link Difference#holds}). For example, a chapter that an act inserted whole
   * is one difference, and an article in the chapter has no difference of its own, although its eId
   * does not start with the chapter's (art_22b in cpt_IIIa of 767/2008). The answer is empty if the
   * comparison is limited to one act and the place has no difference.
   *
   * @param differences the differences of the comparison, in order
   * @param eIds the eIds of the occurrences of the place
   * @param only the act that the comparison is limited to, or null
   */
  record DifferencesAtAPlace(
      List<Difference> differences, List<String> eIds, @Nullable ActIdentifier only)
      implements Rule<Optional<AtAPlace>> {
    DifferencesAtAPlace {
      differences = List.copyOf(differences);
      eIds = List.copyOf(eIds);
    }

    @Override
    public Optional<AtAPlace> answer() {
      var found = found();
      if (only != null && found.isEmpty()) {
        return Optional.empty();
      }
      return Optional.of(new AtAPlace(found, null));
    }

    private List<Difference> found() {
      var within =
          differences.stream()
              .filter(each ->
                  eIds.stream()
                      .anyMatch(eId -> each.eId().equals(eId) || each.eId().startsWith(eId + "/")))
              .toList();
      if (!within.isEmpty()) {
        return within;
      }
      return differences.stream()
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
   * holds. The answer is empty if the viewer does not know who made each difference.
   *
   * @param eIds the eIds of the occurrences of the place
   * @param only the act that the comparison is limited to, or null
   * @param attributed the differences, each with who made it. Null if the viewer does not know who
   *     made them.
   */
  record ChapterTheAnnexKeepsFlat(
      List<String> eIds, @Nullable ActIdentifier only, @Nullable List<Attributed> attributed)
      implements Rule<Optional<AtAPlace>> {
    ChapterTheAnnexKeepsFlat {
      eIds = List.copyOf(eIds);
      attributed = attributed == null ? null : List.copyOf(attributed);
    }

    @Override
    public Optional<AtAPlace> answer() {
      return Optional.ofNullable(attributed)
          .map(all ->
              all.stream()
                  .filter(each ->
                      eIds.stream()
                          .anyMatch(place -> TextOccurrences.holds(place, each.difference().eId())))
                  .filter(each -> each.made().attribution().acts().contains(only))
                  .map(Attributed::difference)
                  .toList())
          .map(made -> new AtAPlace(made, made.isEmpty() ? null : only));
    }
  }
}
