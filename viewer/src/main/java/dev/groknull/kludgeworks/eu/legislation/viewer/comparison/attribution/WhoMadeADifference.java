// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Inclusions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jmolecules.ddd.annotation.ValueObject;
import org.springframework.core.annotation.Order;

/**
 * Which acts the sidenote of a difference names: the acts that the tags or Cellar name, else the
 * acts of which one made it. The first rule that applies gives the answer.
 */
@Kludgement(group = RuleGroup.WHO_MADE_A_CHANGE)
interface WhoMadeADifference extends Rule<WhoMadeADifference.Facts, WhoMadeADifference.Named> {

  /**
   * The facts that the rules read.
   *
   * @param byTags the acts that the tags name, each with its modification, in order
   * @param byCellar the acts that Cellar's amendments name, each with its modification, in order
   * @param textOf the first text that has each act, for each act that a text between the two texts
   *     has
   * @param between the acts between the two texts, in the order of the texts
   * @param firstIncluding for each act between the two texts, the first text after the earlier
   *     text, up to the later text, that includes it. Empty if the rule does not read it ({@link
   *     #readsFirstIncluding})
   * @param included the acts that each text includes
   */
  @ValueObject
  record Facts(
      Map<ActIdentifier, Modification> byTags,
      Map<ActIdentifier, Modification> byCellar,
      Map<ActIdentifier, Version> textOf,
      List<ActIdentifier> between,
      Map<ActIdentifier, Version> firstIncluding,
      Inclusions included) {
    public Facts {
      byTags = Collections.unmodifiableMap(new LinkedHashMap<>(byTags));
      byCellar = Collections.unmodifiableMap(new LinkedHashMap<>(byCellar));
      textOf = Map.copyOf(textOf);
      between = List.copyOf(between);
      firstIncluding = Map.copyOf(firstIncluding);
    }
  }

  /**
   * Returns whether this rule reads the first text that includes each act. The finding of those
   * texts is costly, so the facts have them only for a rule that reads them.
   */
  default boolean readsFirstIncluding() {
    return false;
  }

  /**
   * The acts that the sidenote names.
   *
   * @param acts the acts that made the difference, each with its modification, in order. Empty if
   *     no tag and no amendment names an act.
   * @param candidates the acts of which one made the difference, not known which. Empty if an act
   *     is named, or if the conditions of no-act-named are not true.
   */
  @ValueObject
  record Named(Map<ActIdentifier, Modification> acts, List<ActIdentifier> candidates) {
    public Named {
      acts = Collections.unmodifiableMap(new LinkedHashMap<>(acts));
      candidates = List.copyOf(candidates);
    }
  }

  /**
   * For each text, the tags decide which acts the sidenote names. Cellar names the acts of a text
   * only if no tag names an act of that text. The answer is the acts of the tags, then those that
   * only Cellar names.
   */
  @Order(10)
  @Kludgement(name = "tags-else-cellar")
  final class TagsElseCellar implements WhoMadeADifference {
    @Override
    public boolean supports(Facts facts) {
      return !facts.byTags().isEmpty() || !facts.byCellar().isEmpty();
    }

    @Override
    public Named answer(Facts facts) {
      var tagged = new LinkedHashSet<Version>();
      facts.byTags().keySet().stream()
          .map(facts.textOf()::get)
          .filter(Objects::nonNull)
          .forEach(tagged::add);
      var named = new LinkedHashMap<>(facts.byTags());
      facts
          .byCellar()
          .forEach((act, modification) -> {
            var text = facts.textOf().get(act);
            if (!named.containsKey(act) && (text == null || !tagged.contains(text))) {
              named.put(act, modification);
            }
          });
      return new Named(named, List.of());
    }
  }

  /**
   * If no tag and no amendment in Cellar names an act for a difference, the sidenote does not guess
   * the act. It names the acts of which one made the change if two or more acts that are not
   * corrigenda are between the two texts, and one text is the first text that includes each of
   * them. The answer has them in the order of the text that first includes them. It has none if the
   * conditions are not true: the sidenote then names no act, and names the first text that has the
   * change ({@link WhoMadeAChange.FirstTextWithTheChange}).
   */
  @Order(20)
  @Kludgement(name = "no-act-named")
  final class NoActNamed implements WhoMadeADifference {
    @Override
    public boolean readsFirstIncluding() {
      return true;
    }

    @Override
    public Named answer(Facts facts) {
      var candidates = facts.between().stream().filter(each -> !each.corrigendum()).toList();
      var texts =
          candidates.stream()
              .map(facts.firstIncluding()::get)
              .filter(Objects::nonNull)
              .distinct()
              .toList();
      if (candidates.size() < 2 || texts.size() != 1) {
        return new Named(Map.of(), List.of());
      }
      return new Named(
          Map.of(),
          facts.included().of(texts.getFirst()).stream().filter(candidates::contains).toList());
    }
  }
}
