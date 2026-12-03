// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate.Provision;
import java.net.URI;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class EurLexTest {
  private static final URI PAGE = URI.create("https://eur-lex.europa.eu/eli/reg/2018/1862/oj/eng");

  /**
   * The ids are those of the Official Journal pages of 2017/815, 2018/1862 and 2008/692 on EUR-Lex,
   * read on 3 December 2026.
   */
  @ParameterizedTest
  @CsvSource(
      nullValues = "-",
      value = {
        "ARTICLE, 2,      #art_2",
        "ARTICLE, 79.5,   #079.005",
        "ARTICLE, 6(3),   #006.003",
        "ARTICLE, 2.2(f), #002.002",
        "ANNEX,   I,      #anx_I",
        "ANNEX,   -,      #anx_1"
      })
  void opensTheActAtTheIdThatEurLexGivesTheProvision(
      Provision.Type type, @Nullable String number, String id) {
    assertThat(EurLex.at(PAGE, new Provision(type, number))).hasToString(PAGE + id);
  }

  @ParameterizedTest
  @CsvSource(
      nullValues = "-",
      value = {"ARTICLE, 10a", "ARTICLE, -", "ANNEX, A to the Annex"})
  void opensTheActAtItsStartWhereTheIdIsNotKnown(Provision.Type type, @Nullable String number) {
    assertThat(EurLex.at(PAGE, new Provision(type, number))).isEqualTo(PAGE);
  }
}
