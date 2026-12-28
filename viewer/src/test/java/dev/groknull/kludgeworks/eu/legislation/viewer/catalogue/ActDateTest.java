// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate.Provision;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Tests how a provision of an act is cited, with {@link Provision#cited}, and the order of the
 * sources of a date ({@link ActDate.Source}).
 */
class ActDateTest {

  @Test
  void citesAProvisionAsTheActDoes() {
    assertThat(new Provision(Provision.Type.ARTICLE, "2").cited()).isEqualTo("Article 2");
    assertThat(new Provision(Provision.Type.ANNEX, null).cited()).isEqualTo("Annex");
  }

  @Test
  void sourceConstantsAreOrderedFromMostCertainToLeastCertain() {
    var day = LocalDate.of(2022, 8, 1);
    assertThat(ActDate.Source.values())
        .containsExactly(
            ActDate.Source.CELLAR,
            ActDate.Source.CLAUSE_AND_JOURNAL,
            ActDate.Source.TEXT,
            ActDate.Source.NOT_CONFIRMED);
    assertThat(ActDate.Source.lessCertain(ActDate.Source.CELLAR, ActDate.Source.CLAUSE_AND_JOURNAL))
        .isEqualTo(ActDate.Source.CLAUSE_AND_JOURNAL);
    assertThat(ActDate.Source.lessCertain(ActDate.Source.NOT_CONFIRMED, ActDate.Source.TEXT))
        .isEqualTo(ActDate.Source.NOT_CONFIRMED);

    var cellar =
        new ActDate(
            day,
            ActDate.Kind.ENTRY_INTO_FORCE,
            false,
            new ActDate.Clause(null, null, List.of(), List.of(), List.of(), ""));
    var text = cellar.resolved(day, ActDate.Source.TEXT);
    assertThat(ActDate.Source.on(List.of(cellar, text), day)).hasValue(ActDate.Source.TEXT);
    assertThat(ActDate.Source.on(List.of(cellar), LocalDate.of(2026, 10, 15))).isEmpty();
  }
}
