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
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;

/**
 * The changes at the place of a change: the differences at the place ({@link DifferencesAtAPlace}),
 * else the differences that the act made in a chapter that the annex keeps flat ({@link
 * ChapterTheAnnexKeepsFlat}).
 */
final class TheChangesAtAPlace {

  private TheChangesAtAPlace() {}

  /**
   * {@link Difference#holds} tells which difference holds an occurrence, also an occurrence whose
   * eId does not start with its own eId. For example, an act inserted the chapter cpt_IIIa of
   * 767/2008 whole: the chapter is one difference, and art_22b in it has no difference of its own.
   * The answer is empty if the comparison is limited to one act and the place has no difference.
   *
   * {@snippet
   *  lang="properties" file="comparison/the-changes-of-one-act.feature" region="differences-at-a-place"
   * }
   *
   * @param differences the differences of the comparison, in order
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
   * {@link TextOccurrences#holds} tells which points and attachments the chapter holds. The answer
   * is empty if the viewer does not know who made each difference.
   *
   * {@snippet
   *  lang="properties" file="comparison/the-changes-of-one-act.feature" region="chapter-the-annex-keeps-flat"
   * }
   *
   * @param attributed the differences, each with who made it. Empty if the viewer does not know who
   *     made them.
   */
  record ChapterTheAnnexKeepsFlat(
      List<String> eIds, ActIdentifier only, Supplier<Optional<List<Attributed>>> attributed)
      implements Rule<Optional<AtAPlace>> {
    ChapterTheAnnexKeepsFlat {
      eIds = List.copyOf(eIds);
    }

    @Override
    public Optional<AtAPlace> answer() {
      return attributed
          .get()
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
