// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.language;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LanguageTest {

  @Test
  void hasTheEuCodeAndTheIsoCode() {
    assertThat(Language.ENG.code()).isEqualTo("ENG");
    assertThat(Language.ENG.iso()).isEqualTo("en");
    assertThat(Language.GLE.iso()).isEqualTo("ga");
  }

  /** Each row is a kind of code, a code and the language. */
  @ParameterizedTest
  @CsvSource({"ISO, en, ENG", "ISO, SV, SWE", "EU, eng, ENG", "EU, GLE, GLE"})
  void isFoundByItsCode(String kind, String code, Language language) {
    assertThat(finder(kind).apply(code)).isEqualTo(language);
  }

  /** Each row is a kind of code and a code of no language. */
  @ParameterizedTest
  @CsvSource({"ISO, no", "EU, en"})
  void refusesACodeOfNoLanguage(String kind, String code) {
    var find = finder(kind);

    assertThatIllegalArgumentException().isThrownBy(() -> find.apply(code));
  }

  private static Function<String, Language> finder(String kind) {
    return "ISO".equals(kind) ? Language::ofIso : Language::ofCode;
  }

  @Test
  void namesASeriesOfTheJournalAsItsHeaderPrintsIt() {
    assertThat(Language.ENG.series("L")).isEqualTo("L series");
    assertThat(Language.DAN.series("C")).isEqualTo("C-udgaven");
    assertThat(Language.MLT.series("L")).isEqualTo("Is-serje L");
  }

  @Test
  void hasTheTwentyFourOfficialLanguages() {
    assertThat(Language.values()).hasSize(24);
  }
}
