// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.RuleBooks;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Tests the original text of an act where a consolidation starts on or before its first day. */
class TheOriginalTextOfAnActTest {
  private static final TheVersions VERSIONS = RuleBooks.catalogue(TheVersions.class);

  @Test
  void aConsolidationOnTheSameDayReplacesTheOriginalTextOnlyInItsLanguages() {
    // 295/2008 enters into force on 29 April 2008. Its consolidation of that day is in Czech only.
    var act = RecordedActs.act(new ActIdentifier("32008R0295"));
    var day = LocalDate.of(2008, 4, 29);

    var english = VERSIONS.in(act, Language.ENG).orElseThrow().first();
    assertThat(english.kind()).isEqualTo(Version.Kind.ORIGINAL);
    assertThat(english.date()).isEqualTo(day);
    var czech = VERSIONS.in(act, Language.CES).orElseThrow().first();
    assertThat(czech.kind()).isEqualTo(Version.Kind.CONSOLIDATED);
    assertThat(czech.date()).isEqualTo(day);
  }

  @Test
  void aConsolidationOnTheSameDayInEachLanguageLeavesNoOriginalText() {
    // 1073/2013 enters into force on 27 November 2013. Its consolidation of that day is in the
    // languages of the act.
    var act = RecordedActs.act(new ActIdentifier("32013R1073"));

    assertThat(act.timeline().versions()).noneMatch(v -> v.kind() == Version.Kind.ORIGINAL);
    var english = VERSIONS.in(act, Language.ENG).orElseThrow().first();
    assertThat(english.kind()).isEqualTo(Version.Kind.CONSOLIDATED);
    assertThat(english.date()).isEqualTo(LocalDate.of(2013, 11, 27));
  }

  @Test
  void aConsolidationBeforeTheDateOfDocumentLeavesNoOriginalText() {
    // Decision 2012/827 has the date of document 18 December 2012. Its first consolidation is of
    // 3 December 2012.
    var act = RecordedActs.act(new ActIdentifier("32012D0827"));

    assertThat(act.timeline().versions()).noneMatch(v -> v.kind() == Version.Kind.ORIGINAL);
    assertThat(act.timeline().first().date()).isEqualTo(LocalDate.of(2012, 12, 3));
  }

  @Test
  void anActWithNeitherAnEntryIntoForceNorADateOfDocumentHasNoOriginalText() {
    // 31968R5759 has no dates, no consolidations and no Formex. Its only date of document is the
    // placeholder 1003-03-03, which is no day.
    assertThat(
            VERSIONS.originalText(
                new ActIdentifier("31968R5759"), List.of(), List.of(), null, List.of(), Map.of()))
        .isEmpty();
  }
}
