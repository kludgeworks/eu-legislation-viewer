// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.content.model;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outline;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outline.Entry;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import net.sf.saxon.s9api.QName;
import net.sf.saxon.s9api.SaxonApiException;
import net.sf.saxon.s9api.XdmAtomicValue;
import net.sf.saxon.s9api.XdmNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

/** Checks the outlines that {@link Outlines} makes of the converter's samples. */
class OutlinesTest {

  /**
   * Each row has all the entries that the outline lists, in order, and the kept deletions that it
   * does not list, by the start of their eIds.
   */
  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      textBlock =
          """
          06.02.1/02018R2019-20250623.xml | art_1 art_3 anx anx/level_1 | art_2 anx_II
          """)
  void listsItsEntriesAndNoDeletionThatTheTextKeeps(String sample, String listed, String kept) {
    var eIds = entryEIds(sample);

    assertThat(eIds).containsExactly(listed.split(" ", -1));
    assertThat(eIds).noneMatch(eId -> startsWithAny(eId, kept));
  }

  /**
   * Each row has some of the entries that the outline lists, in order, and the kept deletions that
   * it does not list, by the start of their eIds.
   */
  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      textBlock =
          """
          06.02.1/02015R1998-20260322.xml | anx/pnt_12.7.2 anx/pnt_12.8 | anx/pnt_12.7.3 anx/level_ATTACHMENT-6D
          """)
  void doesNotListADeletionThatTheTextKeeps(String sample, String listed, String kept) {
    var eIds = entryEIds(sample);

    assertThat(eIds).containsSubsequence(listed.split(" ", -1));
    assertThat(eIds).noneMatch(eId -> startsWithAny(eId, kept));
  }

  private static List<String> entryEIds(String sample) {
    return all(outline(sample).entries()).stream().map(Entry::eId).toList();
  }

  private static boolean startsWithAny(String eId, String prefixes) {
    return Arrays.stream(prefixes.split(" ", -1)).anyMatch(eId::startsWith);
  }

  @Test
  void keepsTheEIdsOfTheOccurrencesInAKeptDeletion() {
    assertThat(outline("06.02.1/02018R2019-20250623.xml").eIds())
        .contains("art_2", "art_2/unp_1", "anx_II", "anx_II/level_1");
    assertThat(outline("06.02.1/02015R1998-20260322.xml").eIds())
        .contains("anx/level_ATTACHMENT-6D", "anx/pnt_12.7.3");
  }

  @Test
  void aLiveArticleAndItsParagraphsAreLiveWhenTheTextAlsoKeepsTheDeletedArticle() {
    var outline = outline("02.00/01993R0752-20040701.xml");

    assertThat(outline.eIds()).filteredOn("art_10"::equals).hasSize(2);
    assertThat(outline.live()).contains("art_10", "art_10/par_1", "art_10/par_2", "art_10/par_3");
  }

  @Test
  void aKeptArticleAndItsParagraphsAreOutsideTheLiveSet() {
    var outline = outline("06.02.1/02018R2019-20250623.xml");

    assertThat(outline.eIds()).contains("art_2", "art_2/unp_1", "art_2/unp_2");
    assertThat(outline.live())
        .contains("art_1", "art_3")
        .doesNotContain("art_2", "art_2/unp_1", "art_2/unp_2");
  }

  @Test
  void pointsOnlyInAKeptAnnexAreOutsideTheLiveSet() {
    var outline = outline("05.22/01968R0821-20080701.xml");

    assertThat(outline.eIds()).contains("anx/pnt_1", "anx/pnt_2");
    assertThat(outline.live()).doesNotContain("anx/pnt_1", "anx/pnt_2");
  }

  @Test
  void anEmptyOccurrenceIsLiveOutsideAKeptDeletion() {
    var outline = outline("05.51/02008R0692-20160101.xml");
    var eId = "anx/anx_I/app_3/pnt_1/level_1";

    assertThat(outline.eIds()).contains(eId);
    assertThat(outline.live()).contains(eId);
  }

  @Test
  void aTitleHasTheQuotationMarksThatThePagePrints() {
    var point =
        all(outline("06.02.1/02015R1998-20260322.xml").entries()).stream()
            .filter(entry -> "anx/pnt_11.6.5".equals(entry.eId()))
            .findFirst()
            .orElseThrow();

    assertThat(point.heading())
        .isEqualTo("EU aviation security validation report (‘the validation report’)");
  }

  /** Each entry of the outline is an occurrence that the text has, and not a kept deletion. */
  @ParameterizedTest
  @MethodSource("samples")
  void eachEntryIsAnOccurrenceThatIsNotInAKeptDeletion(String sample) throws SaxonApiException {
    var text = LegalTexts.sample(sample);

    for (var entry : all(Outlines.of(LegalTexts.element(text)).entries())) {
      assertThat(live(text, entry.eId())).as(entry.eId()).isTrue();
    }
  }

  static Stream<String> samples() {
    return LegalTexts.samples();
  }

  /** Returns whether the text has an occurrence {@code eId} that no kept deletion holds. */
  private static boolean live(XdmNode text, String eId) throws SaxonApiException {
    var compiler = LegalTexts.SAXON.newXPathCompiler();
    compiler.declareVariable(new QName("eId"));
    var selector =
        compiler.compile("exists(//*:occurrence[@eId = $eId][not(ancestor::*:deleted)])").load();
    selector.setContextItem(text);
    selector.setVariable(new QName("eId"), new XdmAtomicValue(eId));
    return ((XdmAtomicValue) selector.evaluateSingle()).getBooleanValue();
  }

  private static Outline outline(String sample) {
    return Outlines.of(LegalTexts.element(LegalTexts.sample(sample)));
  }

  /** The entries and all the entries under them, in order. */
  private static List<Entry> all(List<Entry> entries) {
    return entries.stream()
        .flatMap(entry -> Stream.concat(Stream.of(entry), all(entry.entries()).stream()))
        .toList();
  }
}
