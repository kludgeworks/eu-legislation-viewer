// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attributed;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ComparedTexts.AtAPlace;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;

/**
 * The metarule of the feature "The changes of one act".
 *
 * @param differences the differences of the comparison, in order
 * @param only the act that the comparison is limited to, or null
 * @param attributed the differences, each with who made it. Only chapter-the-annex-keeps-flat reads
 *     them. Empty if the viewer does not know who made them.
 */
record TheChangesOfOneAct(
    List<Difference> differences,
    List<String> eIds,
    @Nullable ActIdentifier only,
    Supplier<Optional<List<Attributed>>> attributed)
    implements Rule<Optional<AtAPlace>> {

  TheChangesOfOneAct {
    differences = List.copyOf(differences);
    eIds = List.copyOf(eIds);
  }

  @Override
  public Optional<AtAPlace> answer() {
    return new TheChangesAtAPlace.DifferencesAtAPlace(differences, eIds, only)
        .answer()
        .or(() ->
            // DifferencesAtAPlace is empty only for a comparison that is limited to one act
            new TheChangesAtAPlace.ChapterTheAnnexKeepsFlat(
                    eIds, Objects.requireNonNull(only), attributed)
                .answer());
  }

  /**
   * {@snippet
   *  lang="properties" file="comparison/the-changes-of-one-act.feature" region="the-later-text-of-an-amending-act"
   * }
   *
   * @param withChanges the texts after the first text with a difference that the act made since the
   *     text before, in date order
   */
  record TheLaterTextOfAnAmendingAct(Version first, List<Version> withChanges)
      implements Rule<Version> {
    TheLaterTextOfAnAmendingAct {
      withChanges = List.copyOf(withChanges);
    }

    @Override
    public Version answer() {
      return withChanges.isEmpty() ? first : withChanges.getLast();
    }
  }

  /**
   * {@snippet
   *  lang="properties" file="comparison/the-changes-of-one-act.feature" region="one-act-has-no-day-of-the-law"
   * }
   *
   * @param only the act that the comparison is limited to, or null
   * @param later the later day of the law that the address of the comparison gives
   */
  record OneActHasNoDayOfTheLaw(@Nullable ActIdentifier only, LocalDate later)
      implements Rule<Optional<LocalDate>> {

    @Override
    public Optional<LocalDate> answer() {
      return only == null ? Optional.of(later) : Optional.empty();
    }
  }

  /**
   * {@snippet
   *  lang="properties" file="comparison/the-changes-of-one-act.feature" region="this-act-or-a-different-act"
   * }
   *
   * @param comparedWith the amending act after which the other text of a comparison of two texts
   *     is, or null
   * @param made the acts that the data names for the difference
   */
  record ThisActOrADifferentAct(
      ActIdentifier act, @Nullable ActIdentifier comparedWith, List<ActIdentifier> made)
      implements Rule<Boolean> {
    ThisActOrADifferentAct {
      made = List.copyOf(made);
    }

    @Override
    public Boolean answer() {
      return comparedWith != null || made.contains(act);
    }
  }
}
