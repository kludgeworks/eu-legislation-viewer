// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Inclusions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.SequencedMap;
import org.jmolecules.ddd.annotation.ValueObject;

/**
 * Which acts the sidenote of a difference names: the acts that the tags or Cellar name ({@link
 * TagsElseCellar}), else the acts of which one made it ({@link NoActNamed}).
 */
final class WhoMadeADifference {

  private WhoMadeADifference() {}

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
   * The acts that the tags and Cellar's amendments name for a difference.
   *
   * @param byTags the acts that the tags name, each with its modification, in order
   * @param byCellar the acts that Cellar's amendments name, each with its modification, in order
   * @param textOf the first text that has each act, for each act that a text between the two texts
   *     has
   */
  @ValueObject
  record ActsNamed(
      SequencedMap<ActIdentifier, Modification> byTags,
      SequencedMap<ActIdentifier, Modification> byCellar,
      Map<ActIdentifier, Version> textOf) {
    ActsNamed {
      byTags = Collections.unmodifiableSequencedMap(new LinkedHashMap<>(byTags));
      byCellar = Collections.unmodifiableSequencedMap(new LinkedHashMap<>(byCellar));
      textOf = Map.copyOf(textOf);
    }
  }

  /**
   * For each text, the tags decide which acts the sidenote names. Cellar names the acts of a text
   * only if no tag names an act of that text. The answer is the acts of the tags, then those that
   * only Cellar names. It is empty if no tag and no amendment names an act.
   *
   * @param named the acts that the tags and Cellar's amendments name
   */
  record TagsElseCellar(ActsNamed named) implements Rule<Optional<Named>> {

    @Override
    public Optional<Named> answer() {
      var byTags = named.byTags();
      var byCellar = named.byCellar();
      var textOf = named.textOf();
      if (byTags.isEmpty() && byCellar.isEmpty()) {
        return Optional.empty();
      }
      var tagged = new LinkedHashSet<Version>();
      byTags.keySet().stream().map(textOf::get).filter(Objects::nonNull).forEach(tagged::add);
      var acts = new LinkedHashMap<>(byTags);
      byCellar.forEach((act, modification) -> {
        var text = textOf.get(act);
        if (!acts.containsKey(act) && (text == null || !tagged.contains(text))) {
          acts.put(act, modification);
        }
      });
      return Optional.of(new Named(acts, List.of()));
    }
  }

  /**
   * If no tag and no amendment in Cellar names an act for a difference, the sidenote does not guess
   * the act. It names the acts of which one made the change if two or more acts that are not
   * corrigenda are between the two texts, and one text is the first text that includes each of
   * them. The answer has them in the order of the text that first includes them. It has none if the
   * conditions are not true: the sidenote then names no act, and names the first text that has the
   * change ({@link WhoMadeAChange.FirstTextWithTheChange}).
   *
   * @param between the acts between the two texts, in the order of the texts
   * @param firstIncluding for each act between the two texts, the first text after the earlier
   *     text, up to the later text, that includes it
   * @param included the acts that each text includes
   */
  record NoActNamed(
      List<ActIdentifier> between, Map<ActIdentifier, Version> firstIncluding, Inclusions included)
      implements Rule<Named> {
    NoActNamed {
      between = List.copyOf(between);
      firstIncluding = Map.copyOf(firstIncluding);
    }

    @Override
    public Named answer() {
      var candidates = between.stream().filter(each -> !each.corrigendum()).toList();
      var texts =
          candidates.stream().map(firstIncluding::get).filter(Objects::nonNull).distinct().toList();
      if (candidates.size() < 2 || texts.size() != 1) {
        return new Named(Map.of(), List.of());
      }
      return new Named(
          Map.of(), included.of(texts.getFirst()).stream().filter(candidates::contains).toList());
    }
  }
}
