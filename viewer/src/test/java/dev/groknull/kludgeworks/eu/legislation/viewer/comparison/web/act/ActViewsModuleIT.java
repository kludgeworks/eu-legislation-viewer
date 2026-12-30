// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.act;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActAddress;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Acts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Texts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedCellar;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActPages;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActPages.Selection;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.ReadyText;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.infra.FormexFixturesConfiguration;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.Kind;
import java.time.Duration;
import java.util.List;
import org.jsoup.Jsoup;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * Tests the place The act on a real page: 2015/1998 after 2026/449, from the recorded answers of
 * Cellar and the converter's fixtures of its texts of 2026.
 */
@NullMarked
@Kind.ModuleIT(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Import({RecordedCellar.class, FormexFixturesConfiguration.class})
class ActViewsModuleIT {
  private static final ActIdentifier AVSEC = new ActIdentifier("32015R1998");
  private static final ActIdentifier FEBRUARY_2026 = new ActIdentifier("32026R0449");
  private static final ActAddress ADDRESS =
      ActAddress.parse("/eli/reg_impl/2015/1998/eng/after/32026R0449", null, null).orElseThrow();

  @Autowired ActPages pages;
  @Autowired Acts acts;
  @Autowired Texts texts;

  @Test
  void theTextAfter2026Slash449HasASignAndAStepForEachChange() {
    var act = acts.find(AVSEC).orElseThrow();
    await()
        .atMost(Duration.ofMinutes(3))
        .until(() -> texts.prepare(act, Language.ENG), Preparation::settled);
    var page = pages.open(AVSEC, Language.ENG, new Selection.After(FEBRUARY_2026), null);
    var text = pages.text(page).orElseThrow();

    var doc =
        Jsoup.parse(
            ActComponents.theAct(
                Words.of(null, List.of()), ADDRESS, page, new ReadyText(text, null, null), null));

    assertThat(doc.select(".which .selected").text())
        .isEqualTo("After 2026/449. Applies from 22 March 2026.");
    assertThat(doc.select(".which a.count").text()).isEqualTo("71 changes");
    assertThat(doc.select("a.act-sign")).hasSameSizeAs(text.signs()).hasSize(71);
    assertThat(doc.select("a.act-sign.other")).isEmpty();
    assertThat(doc.select("a.act-sign").eachText()).allMatch(sign -> sign.startsWith("2026/449"));
    assertThat(doc.select("a.act-sign .day").eachText())
        .hasSize(6)
        .containsOnly("Applies from 1 October 2026");
    assertThat(doc.select("a.next-change")).hasSize(70);
    assertThat(doc.select("text-tag")).isEmpty();
    assertThat(doc.select("[id]").eachAttr("id")).doesNotHaveDuplicates();
  }
}
