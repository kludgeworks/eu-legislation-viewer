// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Tests how Find reads what a reader typed, with real citations of the sample acts. */
class TypedTest {
  private static final Typed AVIATION_SECURITY = new Typed.ByEli(new Eli("reg_impl/2015/1998"));

  @ParameterizedTest
  @ValueSource(
      strings = {
        "/eli/reg_impl/2015/1998/eng",
        "/eli/reg_impl/2015/1998/eng/adopted",
        "/eli/reg_impl/2015/1998/fra/after/32026R0449?with=32021R0255",
        "http://127.0.0.1:8080/eli/reg_impl/2015/1998/eng",
        "http://data.europa.eu/eli/reg_impl/2015/1998/oj",
        "http://data.europa.eu/eli/reg_impl/2015/1998",
        "https://eur-lex.europa.eu/eli/reg_impl/2015/1998/oj",
        "https://eur-lex.europa.eu/eli/reg_impl/2015/1998/oj/eng",
        "https://eur-lex.europa.eu/eli/REG_IMPL/2015/1998/oj",
        "https://eur-lex.europa.eu/eli/reg_impl/2015/1998/eng",
        "reg_impl/2015/1998",
        "reg_impl/2015/1998/oj",
        "eli/reg_impl/2015/1998",
        "data.europa.eu/eli/reg_impl/2015/1998/oj",
        "eur-lex.europa.eu/eli/reg_impl/2015/1998/oj",
        "reg_impl/2015/1998/eng",
        "REG_IMPL/2015/1998",
        "  reg_impl/2015/1998  "
      })
  void readsAnAddressOrAPathAsTheEli(String typed) {
    assertThat(Typed.read(typed)).hasValue(AVIATION_SECURITY);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "32015R1998",
        "32015r1998",
        "CELEX:32015R1998",
        "https://eur-lex.europa.eu/legal-content/EN/TXT/?uri=CELEX:32015R1998",
        "https://eur-lex.europa.eu/legal-content/EN/TXT/?uri=CELEX%3A32015R1998",
        "https://eur-lex.europa.eu/legal-content/EN/TXT/HTML/?uri=CELEX%3A32015R1998&qid=1"
      })
  void readsACelexNumber(String typed) {
    assertThat(Typed.read(typed)).hasValue(new Typed.ByCelex(new ActIdentifier("32015R1998")));
  }

  /** The CELEX number of a corrigendum names the act that it corrects: 2019/103, sample data. */
  @Test
  void readsTheCelexNumberOfACorrigendumAsTheActThatItCorrects() {
    assertThat(Typed.read("32019R0103R(01)"))
        .hasValue(new Typed.ByCelex(new ActIdentifier("32019R0103")));
  }

  /**
   * An ELI whose series is one letter keeps its case: C/2017/350/3 is the ELI of 32017D1018(01).
   * The language and /oj after it go.
   */
  @ParameterizedTest
  @ValueSource(
      strings = {
        "C/2017/350/3",
        "eli/C/2017/350/3/oj",
        "C/2017/350/3/ENG",
        "http://data.europa.eu/eli/C/2017/350/3/oj"
      })
  void keepsTheCaseOfASeriesOfOneLetter(String typed) {
    assertThat(Typed.read(typed)).hasValue(new Typed.ByEli(new Eli("C/2017/350/3")));
  }

  /** A last segment that is no code of an EU language stays: abc is none. Constructed. */
  @Test
  void keepsALastSegmentThatIsNoLanguage() {
    assertThat(Typed.read("reg_impl/2015/1998/abc"))
        .hasValue(new Typed.ByEli(new Eli("reg_impl/2015/1998/abc")));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "02015R1998-20260322",
        "https://eur-lex.europa.eu/legal-content/EN/TXT/?uri=CELEX:02015R1998-20260322",
        "https://eur-lex.europa.eu/legal-content/EN/TXT/?uri=CELEX%3A02015R1998-20260322"
      })
  void readsTheCelexNumberOfAConsolidatedText(String typed) {
    assertThat(Typed.read(typed)).hasValue(new Typed.ByConsolidatedText("02015R1998-20260322"));
  }

  /** An agreement has a CELEX number with a suffix in parentheses: 1999/753, sample data. */
  @Test
  void readsTheCelexNumberOfAnAgreement() {
    assertThat(Typed.read("21999A1204(02)"))
        .hasValue(new Typed.ByCelex(new ActIdentifier("21999A1204(02)")));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "2015/1998",
        "Regulation (EU) 2016/679",
        "Directive 95/46/EC",
        "185/2010",
        "aviation security",
        "https://eur-lex.europa.eu/legal-content/EN/TXT/?uri=OJ:L_201529",
        "https://eur-lex.europa.eu/legal-content/EN/TXT/?uri",
        "/about",
        "/eli/reg_impl/2015/1998/2026-10-01/eng",
        "1998"
      })
  void readsAnythingElseAsWords(String typed) {
    assertThat(Typed.read(typed)).hasValue(new Typed.Words(typed));
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "   "})
  void readsNothingInSpaces(String typed) {
    assertThat(Typed.read(typed)).isEmpty();
  }
}
