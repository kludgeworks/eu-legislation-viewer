// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Tests the three forms of the address of the page of an act, and what is not one. */
class ActAddressTest {

  private static final Eli IMPLEMENTING = new Eli("reg_impl", 2015, "1998");
  private static final ActIdentifier AMENDING = new ActIdentifier("32026R0449");

  static Stream<ActAddress> addresses() {
    return Stream.of(
        ActAddress.last(IMPLEMENTING, Language.ENG),
        ActAddress.last(new Eli("reg/2008/767"), Language.DEU),
        ActAddress.last(IMPLEMENTING, Language.ENG).adopted(),
        ActAddress.last(new Eli("reg", 2016, "679"), Language.ENG).adopted(),
        ActAddress.last(IMPLEMENTING, Language.ENG).after(AMENDING),
        ActAddress.last(IMPLEMENTING, Language.ENG)
            .after(AMENDING)
            .comparedWith(new ActIdentifier("32021R0255")),
        ActAddress.last(IMPLEMENTING, Language.ENG).after(AMENDING).withChanges(false),
        ActAddress.last(IMPLEMENTING, Language.ENG)
            .after(AMENDING)
            .comparedWith(new ActIdentifier("32021R0255"))
            .withChanges(false),
        ActAddress.last(new Eli("dec", 2007, "44(1)"), Language.FRA).adopted(),
        ActAddress.last(new Eli("reg/2002/979/corrigendum/2003-12-19/1"), Language.ENG)
            .after(AMENDING));
  }

  @Test
  void buildsTheTextAfterTheLastAmendingAct() {
    assertThat(ActAddress.last(new Eli("reg/2008/767"), Language.DEU).path())
        .isEqualTo("/eli/reg/2008/767/deu");
  }

  @Test
  void buildsTheActAsAdopted() {
    assertThat(ActAddress.last(new Eli("reg", 2016, "679"), Language.ENG).adopted().path())
        .isEqualTo("/eli/reg/2016/679/eng/adopted");
  }

  @Test
  void buildsTheTextAfterOneAmendingAct() {
    assertThat(ActAddress.last(IMPLEMENTING, Language.ENG).after(AMENDING).path())
        .isEqualTo("/eli/reg_impl/2015/1998/eng/after/32026R0449");
  }

  @Test
  void buildsTheQueryOnlyInTheHref() {
    var address =
        ActAddress.last(IMPLEMENTING, Language.ENG)
            .after(AMENDING)
            .comparedWith(new ActIdentifier("32021R0255"));

    assertThat(address.path()).isEqualTo("/eli/reg_impl/2015/1998/eng/after/32026R0449");
    assertThat(address.href())
        .isEqualTo("/eli/reg_impl/2015/1998/eng/after/32026R0449?with=32021R0255");
    assertThat(address.comparedWith(null).href()).isEqualTo(address.path());
  }

  @Test
  void buildsAndReadsTheTextWithoutTheChanges() {
    var address =
        ActAddress.last(IMPLEMENTING, Language.ENG)
            .after(AMENDING)
            .comparedWith(new ActIdentifier("32021R0255"))
            .withChanges(false);

    assertThat(address.href())
        .isEqualTo("/eli/reg_impl/2015/1998/eng/after/32026R0449?with=32021R0255&changes=hidden");
    assertThat(address.withChanges(true).href())
        .isEqualTo("/eli/reg_impl/2015/1998/eng/after/32026R0449?with=32021R0255");
    assertThat(ActAddress.parse(address.path(), "32021R0255", "hidden")).hasValue(address);
  }

  @Test
  void anotherTextKeepsTheChangesHiddenAndAnotherLanguageToo() {
    var hidden = ActAddress.last(IMPLEMENTING, Language.ENG).withChanges(false);

    assertThat(hidden.after(AMENDING).changesHidden()).isTrue();
    assertThat(hidden.adopted().changesHidden()).isTrue();
    assertThat(hidden.in(Language.FRA).href())
        .isEqualTo("/eli/reg_impl/2015/1998/fra?changes=hidden");
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "shown", "HIDDEN", "hidden "})
  void refusesAChangesParameterThatIsNotHidden(String changes) {
    assertThat(ActAddress.parse("/eli/reg_impl/2015/1998/eng", null, changes)).isEmpty();
  }

  @Test
  void aTextOfAnotherFormDropsTheComparedAct() {
    var compared = ActAddress.last(IMPLEMENTING, Language.ENG).comparedWith(AMENDING);

    assertThat(compared.adopted().with()).isNull();
    assertThat(compared.after(AMENDING).with()).isNull();
  }

  @Test
  void changesTheLanguageAndKeepsTheRest() {
    var address =
        ActAddress.last(IMPLEMENTING, Language.ENG).after(AMENDING).comparedWith(AMENDING);

    assertThat(address.in(Language.FRA).href())
        .isEqualTo("/eli/reg_impl/2015/1998/fra/after/32026R0449?with=32026R0449");
  }

  @Test
  void leavesTheParenthesesOfAnEliAsTheyAre() {
    assertThat(ActAddress.last(new Eli("dec", 2007, "44(1)"), Language.FRA).adopted().path())
        .isEqualTo("/eli/dec/2007/44(1)/fra/adopted");
  }

  @ParameterizedTest
  @MethodSource("addresses")
  void parsesWhatItBuilds(ActAddress address) {
    assertThat(ActAddress.parse(address.path(), celexOfWith(address), changes(address)))
        .hasValue(address);
  }

  private static @Nullable String celexOfWith(ActAddress address) {
    var with = address.with();
    return with == null ? null : with.celex();
  }

  private static @Nullable String changes(ActAddress address) {
    return address.changesHidden() ? "hidden" : null;
  }

  @Test
  void readsAnEliWithMoreThanThreeSegments() {
    var path = "/eli/reg/2002/979/corrigendum/2003-12-19/1/eng/after/32026R0449";

    var address = ActAddress.parse(path, null, null).orElseThrow();

    assertThat(address.eli().path()).isEqualTo("reg/2002/979/corrigendum/2003-12-19/1");
    assertThat(address.path()).isEqualTo(path);
  }

  @Test
  void readsTheDayOfACorrigendumAtTheEndOfAnEli() {
    var address = ActAddress.parse("/eli/dir/2015/2366/corrigendum/2018-04-23/eng", null, null);

    assertThat(address)
        .hasValueSatisfying(each ->
            assertThat(each.eli().path()).isEqualTo("dir/2015/2366/corrigendum/2018-04-23"));
  }

  @Test
  void readsTheCompareParameter() {
    assertThat(ActAddress.parse("/eli/reg_impl/2015/1998/eng/after/32026R0449", "32021R0255", null))
        .hasValue(
            ActAddress.last(IMPLEMENTING, Language.ENG)
                .after(AMENDING)
                .comparedWith(new ActIdentifier("32021R0255")));
  }

  @Test
  void readsAPercentEncodedPath() {
    assertThat(ActAddress.parse("/eli/dec/2007/44%281%29/fra/adopted", null, null))
        .hasValue(ActAddress.last(new Eli("dec", 2007, "44(1)"), Language.FRA).adopted());
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "/",
        "/eli",
        "/eli/",
        "/eli/eng",
        "/eli/reg_impl/2015/1998",
        "/eli/reg_impl/2015/1998/xxx",
        "/eli/reg_impl/2015/1998/en",
        "/eli/reg_impl/2015/1998/eng/",
        "/eli/reg_impl/2015/1998/eng/after",
        "/eli/reg_impl/2015/1998/eng/after/",
        "/eli/reg_impl/2015/1998/eng/after/0201",
        "/eli/reg_impl/2015/1998/eng/after/02015R1998-20260322",
        "/eli/reg_impl/2015/1998/eng/before/32026R0449",
        "/eli/reg_impl/2015/1998/eng/adopted/2026-01-01",
        "/eli/reg_impl/2015/1998/eng/2026-03-22",
        "/eli/reg_impl/2015/1998/2026-10-01/eng",
        "/eli/reg_impl/2015/1998/2026-10-01/eng/after/32026R0449",
        "/eli//2015/1998/eng",
        "/eli/reg_impl/2015/1998/eng/adopted/extra/segments",
        "/act/reg_impl/2015/1998/eng",
        "/eli/reg_impl/2015/1998/eng/%zz"
      })
  void refusesAPathThatIsNotOneOfTheForms(String path) {
    assertThat(ActAddress.parse(path, null, null)).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"", " ", "0201", "02015R1998-20260322", "32021 R0255"})
  void refusesACompareParameterThatIsNotACelexNumber(String with) {
    assertThat(ActAddress.parse("/eli/reg_impl/2015/1998/eng", with, null)).isEmpty();
  }
}
