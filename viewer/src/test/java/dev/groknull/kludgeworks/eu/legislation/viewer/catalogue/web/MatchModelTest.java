// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Eli;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.OneActCellar;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ResourceType;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.ApiSearchController.MatchModel;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** Tests the match of a search as the API writes it. */
class MatchModelTest {

  /** The API gives each fact of an act that a search found: the home page shows a part of them. */
  @Test
  void givesEachFactOfAnActThatASearchFound() {
    var given =
        FactRows.values(JsonMapper.shared().valueToTree(MatchModel.of(OneActCellar.AMENDING)));
    var facts = new TreeSet<String>();
    facts(OneActCellar.AMENDING, facts);

    assertThat(facts).isNotEmpty();
    assertThat(facts).noneMatch(fact -> !given.contains(fact));
  }

  /** Adds each fact of {@code value}, a part of a match, to {@code facts}, as the API writes it. */
  private static void facts(Object value, Set<String> facts) {
    FactRows.facts(value, facts, MatchModelTest::written, (part, component) -> false);
  }

  private static Optional<List<String>> written(Object value) {
    return switch (value) {
      case String text -> Optional.of(List.of(text));
      case Boolean flag -> Optional.of(List.of(flag.toString()));
      case ActIdentifier act -> Optional.of(List.of(act.celex()));
      case Eli eli -> Optional.of(List.of(eli.path()));
      case ResourceType type -> Optional.of(List.of(type.code()));
      default -> Optional.empty();
    };
  }
}
