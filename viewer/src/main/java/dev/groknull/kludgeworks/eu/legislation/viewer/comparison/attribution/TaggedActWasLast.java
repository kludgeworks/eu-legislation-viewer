// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Inclusions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;
import org.springframework.core.annotation.Order;

/**
 * The act that the tags name was the last act to change the occurrence. So its step is in no text
 * before the texts of the acts that only Cellar names, even if an earlier text includes it. The
 * answer is the text of the step of the act, or empty if no text between the two texts has it. The
 * first rule that applies gives the answer.
 */
@Kludgement(group = RuleGroup.WHO_MADE_A_CHANGE, name = "tagged-act-was-last")
interface TaggedActWasLast extends Rule<TaggedActWasLast.Facts, Optional<Version>> {

  /**
   * The facts that the rules read.
   *
   * @param act the act that the tags name
   * @param together the acts that changed the occurrence together with it, with the act itself
   * @param lastTextOfCellarsActs the date of the last text of the acts that only Cellar names. Null
   *     if Cellar names no other act.
   * @param textsBetween the versions after the earlier text, up to the later text, in order
   * @param included the acts that each text includes
   */
  @ValueObject
  record Facts(
      ActIdentifier act,
      Set<ActIdentifier> together,
      @Nullable LocalDate lastTextOfCellarsActs,
      List<Version> textsBetween,
      Inclusions included) {
    public Facts {
      together = Set.copyOf(together);
      textsBetween = List.copyOf(textsBetween);
    }

    /** Returns the texts between the two texts from the last text of Cellar's acts, in order. */
    List<Version> afterCellar() {
      return textsBetween.stream()
          .filter(v -> lastTextOfCellarsActs == null || !v.date().isBefore(lastTextOfCellarsActs))
          .toList();
    }
  }

  /**
   * If the act changed the occurrence together with other acts, its step is in the first text from
   * the last text of Cellar's acts that has all of them.
   */
  @Order(10)
  final class WithTheActsThatChangedItTogether implements TaggedActWasLast {
    @Override
    public boolean supports(Facts facts) {
      return answer(facts).isPresent();
    }

    @Override
    public Optional<Version> answer(Facts facts) {
      return facts.afterCellar().stream()
          .filter(v -> new HashSet<>(facts.included().of(v)).containsAll(facts.together()))
          .findFirst();
    }
  }

  /** Else its step is in the first text from the last text of Cellar's acts that includes it. */
  @Order(20)
  final class AfterTheActsOfCellar implements TaggedActWasLast {
    @Override
    public boolean supports(Facts facts) {
      return answer(facts).isPresent();
    }

    @Override
    public Optional<Version> answer(Facts facts) {
      return facts.afterCellar().stream()
          .filter(v -> facts.included().includes(v, facts.act()))
          .findFirst();
    }
  }

  /** Else its step is in the first text between the two texts that includes it. */
  @Order(30)
  final class FirstTextThatIncludesIt implements TaggedActWasLast {
    @Override
    public Optional<Version> answer(Facts facts) {
      return facts.textsBetween().stream()
          .filter(v -> facts.included().includes(v, facts.act()))
          .findFirst();
    }
  }
}
