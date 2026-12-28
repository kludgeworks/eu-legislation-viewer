// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.language;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.function.Function;
import org.jspecify.annotations.Nullable;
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

  /** Each row is a kind of code, a code and the language, or none for a code of no language. */
  @ParameterizedTest
  @CsvSource({
    "ISO, en, ENG",
    "ISO, SV, SWE",
    "ISO, no,",
    "EU, eng, ENG",
    "EU, GLE, GLE",
    "EU, en,"
  })
  void isFoundByItsCode(String kind, String code, @Nullable Language language) {
    Function<String, Language> find = kind.equals("ISO") ? Language::ofIso : Language::ofCode;
    if (language == null) {
      assertThatIllegalArgumentException().isThrownBy(() -> find.apply(code));
    } else {
      assertThat(find.apply(code)).isEqualTo(language);
    }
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
