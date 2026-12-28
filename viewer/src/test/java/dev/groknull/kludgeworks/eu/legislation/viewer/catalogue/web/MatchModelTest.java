// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Eli;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.OneActCellar;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ResourceType;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.ApiSearchController.MatchModel;
import java.lang.reflect.InvocationTargetException;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Tests the match of a search as the API writes it. */
class MatchModelTest {

  /** The API gives each fact of an act that a search found: the home page shows a part of them. */
  @Test
  void givesEachFactOfAnActThatASearchFound() {
    var given = values(JsonMapper.shared().valueToTree(MatchModel.of(OneActCellar.AMENDING)));
    var facts = new TreeSet<String>();
    facts(OneActCellar.AMENDING, facts);

    assertThat(facts).isNotEmpty();
    assertThat(facts).noneMatch(fact -> !given.contains(fact));
  }

  /** Adds each fact of {@code value}, a part of a match, to {@code facts}, as the API writes it. */
  private static void facts(Object value, Set<String> facts) {
    switch (value) {
      case String text -> facts.add(text);
      case Boolean flag -> facts.add(flag.toString());
      case ActIdentifier act -> facts.add(act.celex());
      case Eli eli -> facts.add(eli.path());
      case ResourceType type -> facts.add(type.code());
      case Collection<?> each -> each.forEach(one -> facts(one, facts));
      case Record part -> {
        for (var component : part.getClass().getRecordComponents()) {
          try {
            var held = component.getAccessor().invoke(part);
            if (held != null) {
              facts(held, facts);
            }
          } catch (IllegalAccessException | InvocationTargetException e) {
            throw new IllegalStateException(e);
          }
        }
      }
      default -> throw new IllegalStateException("A fact of an unknown type: " + value.getClass());
    }
  }

  /** Returns each value in {@code answer}, as text. */
  private static Set<String> values(JsonNode answer) {
    var values = new HashSet<String>();
    if (answer.isContainer()) {
      answer.forEach(each -> values.addAll(values(each)));
    } else if (!answer.isNull()) {
      values.add(answer.asString());
    }
    return values;
  }
}
