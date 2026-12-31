// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.catalogue.infra;

import static org.assertj.core.api.Assertions.assertThat;

import dev.kludgeworks.eulaw.catalogue.Act;
import dev.kludgeworks.eulaw.catalogue.ActIdentifier;
import dev.kludgeworks.eulaw.catalogue.OneActCellar;
import dev.kludgeworks.eulaw.catalogue.Timeline;
import dev.kludgeworks.eulaw.catalogue.Version;
import dev.kludgeworks.eulaw.catalogue.application.ActStore;
import dev.kludgeworks.eulaw.language.Language;
import dev.kludgeworks.eulaw.testing.Kind;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tests that the store keeps a recorded act with every kind of fact whole, on Postgres in a
 * container. The transaction of the test is rolled back.
 */
@Kind.AdapterIT
@Import(OneActCellar.class)
@Transactional
class ActStoreAdapterIT {
  private static final Instant SEEN = Instant.parse("2026-11-12T10:00:00.123456Z");

  @Autowired ActStore store;

  @Test
  void keepsAnActWithEveryKindOfFact() {
    var act = everyKind(RecordedActs.act(new ActIdentifier("32015R1998")));
    assertThat(act.titles()).isNotEmpty();
    assertThat(act.dates().own()).isNotEmpty();
    assertThat(act.dates().amending()).isNotEmpty();
    assertThat(act.amendments()).isNotEmpty();
    assertThat(act.publications().values())
        .anySatisfy(each -> assertThat(each.journal()).isNotNull())
        .anySatisfy(each -> assertThat(each.titles()).isNotEmpty());
    var gone = act.timeline().versions().getLast().celex();

    store.add(act);
    store.update(act, Map.of(gone, SEEN));

    assertThat(store.find(act.id())).hasValue(act);
    assertThat(store.findByVersion(gone)).hasValue(act);
    assertThat(store.held(List.of(gone, "nothing")))
        .containsExactlyInAnyOrderEntriesOf(Map.of(gone, act.id()));
    assertThat(store.missing(act.id())).containsExactlyInAnyOrderEntriesOf(Map.of(gone, SEEN));
  }

  /** Returns {@code act} with a repeal, an end of validity and a Formex, which it lacks. */
  private static Act everyKind(Act act) {
    var versions = new ArrayList<>(act.timeline().versions());
    var first = versions.getFirst();
    versions.set(
        0,
        new Version(
            first.kind(),
            first.date(),
            first.celex(),
            first.interim(),
            first.integrates(),
            first.languages(),
            Map.of(Language.ENG, new Version.Formex("fixity", SEEN))));
    return new Act(
        act.id(),
        act.eli(),
        act.type(),
        act.titles(),
        act.dateOfDocument(),
        false,
        LocalDate.of(2030, 1, 1),
        List.of(new ActIdentifier("32030R0001")),
        new Timeline(versions),
        act.dates(),
        act.amendments(),
        act.publications());
  }
}
