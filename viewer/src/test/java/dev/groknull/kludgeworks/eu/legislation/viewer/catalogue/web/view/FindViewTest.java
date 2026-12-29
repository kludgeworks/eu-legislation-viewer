// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.OneActCellar;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Searches;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.net.URI;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Tests the entries of the page Find, with 2015/1998 and 2026/449 of the sample data. */
class FindViewTest {

  @Test
  void anActThatASearchFoundLinksToItsPageAfterItsLastAmendingAct() {
    var entry = FindView.entry(OneActCellar.AMENDING, "2026/449", Language.ENG);

    assertThat(entry)
        .isEqualTo(
            new FindView.Entry(
                "2026/449",
                OneActCellar.AMENDING.title(),
                "/eli/reg_impl/2026/449/eng",
                URI.create("https://eur-lex.europa.eu/eli/reg_impl/2026/449/oj/eng")));
  }

  /** Constructed: 1999/753 without an ELI. An agreement has no number as written. */
  @Test
  void anActWithNoEliHasNoPageAndItsAddressOnEurLexIsByCelex() {
    var agreement =
        new Searches.Match(
            new ActIdentifier("21999A1204(02)"),
            null,
            null,
            "Agreement between the European Community and the Republic of South Africa",
            true,
            List.of());

    var entry = FindView.entry(agreement, null, Language.ENG);

    assertThat(entry.number()).isNull();
    assertThat(entry.page()).isNull();
    assertThat(entry.eurLex())
        .hasToString("https://eur-lex.europa.eu/legal-content/EN/TXT/?uri=CELEX:21999A1204(02)");
  }

  @Test
  void theEntryOfAnActHasItsTitleInTheLanguageOfThePage() {
    var entry = FindView.entry(OneActCellar.ACT, "2015/1998", Language.ENG);

    assertThat(entry.title()).isEqualTo(OneActCellar.ACT.title(Language.ENG).orElseThrow());
    assertThat(entry.page()).isEqualTo("/eli/reg_impl/2015/1998/eng");
  }

  /** Constructed: 2015/1998 with its English title only. */
  @Test
  void theEntryOfAnActWithNoTitleInTheLanguageHasItsEnglishTitle() {
    var act = OneActCellar.ACT;
    var english =
        new Act(
            act.id(),
            null,
            act.type(),
            Map.of(Language.ENG, act.title(Language.ENG).orElseThrow()),
            act.dateOfDocument(),
            act.inForce(),
            act.endOfValidity(),
            act.repealedBy(),
            act.timeline(),
            act.dates(),
            act.amendments(),
            act.publications());

    var entry = FindView.entry(english, "2015/1998", Language.FRA);

    assertThat(entry.title()).isEqualTo(act.title(Language.ENG).orElseThrow());
    assertThat(entry.page()).isNull();
    assertThat(entry.eurLex()).isEqualTo(english.eurLex(english.id(), Language.FRA));
  }
}
