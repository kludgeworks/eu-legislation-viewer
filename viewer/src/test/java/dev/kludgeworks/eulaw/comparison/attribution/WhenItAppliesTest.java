// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.comparison.attribution;

import static org.assertj.core.api.Assertions.assertThat;

import dev.kludgeworks.eulaw.catalogue.ActDate;
import dev.kludgeworks.eulaw.catalogue.ActIdentifier;
import dev.kludgeworks.eulaw.catalogue.Amendment;
import dev.kludgeworks.eulaw.catalogue.Applying;
import dev.kludgeworks.eulaw.catalogue.Inclusions;
import dev.kludgeworks.eulaw.catalogue.infra.RecordedActs;
import dev.kludgeworks.eulaw.comparison.Applicability;
import dev.kludgeworks.eulaw.comparison.ComparisonServices;
import dev.kludgeworks.eulaw.content.Modification;
import dev.kludgeworks.eulaw.content.Tag;
import dev.kludgeworks.eulaw.content.model.LegalTexts;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Tests what the history of a provision says of an act: what it did ({@link
 * WhoMadeIt#modificationsInAHistory}) and from when ({@link WhenItApplies#inAHistory}).
 */
class WhenItAppliesTest {
  private static final WhenItApplies WHEN = ComparisonServices.get(WhenItApplies.class);
  private static final WhoMadeIt WHO = ComparisonServices.get(WhoMadeIt.class);

  @Test
  void aCorrigendumInAHistoryCorrectsFromTheStart() {
    // The text of 29 December 2017 tags paragraph 1 of Article 5 as replaced by Corrigendum 5.
    var act = RecordedActs.act(new ActIdentifier("32008R0767"));
    var corrigendum = new ActIdentifier("32008R0767R(05)");
    var text = LegalTexts.stored("02008R0767-20171229");
    var tagged =
        LegalTexts.tagging(text).tagsOf("art_5/par_1").tags().stream()
            .filter(tag -> tag.act().equals(corrigendum.celex()))
            .map(Tag::modification)
            .toList();
    var included = Inclusions.listed(act.timeline());
    var reading =
        act.timeline().versions().stream()
            .filter(version -> "02008R0767-20171229".equals(version.celex()))
            .findFirst()
            .orElseThrow();

    assertThat(tagged).containsExactly(Modification.REPLACED);
    assertThat(WHO.modificationsInAHistory(corrigendum, tagged, List.of(), false))
        .containsExactly(Modification.CORRECTED);
    assertThat(WHEN.inAHistory(act, included, reading, corrigendum, null))
        .hasValueSatisfying(applicability -> {
          var corrects = (Applicability.Corrects) applicability;
          assertThat(corrects.corrected()).isEqualTo(act.id());
          assertThat(corrects.from()).isNotNull();
          assertThat(corrects.firstIn()).isEqualTo(reading.date());
        });
  }

  @Test
  void anActInAHistoryKeepsEachModification() {
    var act = new ActIdentifier("32026R0449");

    assertThat(
            WHO.modificationsInAHistory(
                act,
                List.of(Modification.INSERTED, Modification.REPLACED),
                List.of(Amendment.Role.AMENDMENT),
                true))
        .containsExactly(Modification.INSERTED, Modification.REPLACED, Modification.DELETED);
    assertThat(
            WHO.modificationsInAHistory(act, List.of(), List.of(Amendment.Role.AMENDMENT), false))
        .containsExactly(Modification.AMENDED);
  }

  @Test
  void namesTheClauseThatSetsADayThatCellarDoesNotKnow() {
    var event = new ActIdentifier("32019R0413");
    var dates =
        RecordedActs.act(new ActIdentifier("32015R1998")).dates().datesOf(event).stream()
            .filter(date -> date.date() == null)
            .toList();

    assertThat(WHEN.clause(event, new Applying.SetBy(dates)))
        .hasValueSatisfying(applicability ->
            assertThat(((Applicability.Applies) applicability).clause())
                .extracting(ActDate.Provision::cited)
                .containsExactly("Article 3"));
    assertThat(WHEN.clause(event, new Applying.SetBy(List.of()))).isEmpty();
  }
}
