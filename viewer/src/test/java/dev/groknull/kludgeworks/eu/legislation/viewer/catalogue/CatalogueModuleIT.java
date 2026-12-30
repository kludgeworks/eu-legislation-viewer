// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.DatesOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheLawOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.Kind;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Tests acts through the module's API, kept in Postgres in a container. The module reads an act
 * from Cellar the first time and from the store after that. Cellar is {@link OneActCellar}.
 */
@Kind.ModuleIT(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Import(OneActCellar.class)
class CatalogueModuleIT {
  static final ActIdentifier UNKNOWN = new ActIdentifier("32099R9999");

  @Autowired Acts acts;
  @Autowired Lookups lookups;
  @Autowired Laws laws;
  @Autowired DatesOfAnAct dates;
  @Autowired TheLawOfAnAct theLaw;
  @Autowired OneActCellar cellar;
  @Autowired JdbcClient jdbc;
  @Autowired TransactionTemplate transactions;

  @Test
  void keepsAnActReadFromCellarWhole() {
    var read = acts.find(OneActCellar.CELEX);
    var askedForTheFirst = List.copyOf(cellar.asked);
    var kept = acts.find(OneActCellar.CELEX);

    assertThat(read).hasValue(OneActCellar.ACT);
    assertThat(kept).hasValue(OneActCellar.ACT);
    assertThat(cellar.asked).containsExactlyElementsOf(askedForTheFirst);
  }

  @Test
  void findsAKeptActByItsEli() {
    acts.find(OneActCellar.CELEX);

    assertThat(acts.find(OneActCellar.ELI)).hasValue(OneActCellar.ACT);
    assertThat(cellar.asked).doesNotContain("ELI " + OneActCellar.ELI);
  }

  @Test
  void findsAnActByTheCelexNumberOfOneOfItsConsolidatedVersions() {
    assertThat(acts.findByVersion("02015R1998-20260322")).hasValue(OneActCellar.ACT);
    assertThat(acts.findByVersion("02099R9999-20260322")).isEmpty();
  }

  @Test
  void keepsNothingCellarDoesntHave() {
    assertThat(acts.find(UNKNOWN)).isEmpty();
    assertThat(acts.find(UNKNOWN)).isEmpty();
    assertThat(cellar.asked).containsSubsequence(UNKNOWN.celex(), UNKNOWN.celex());
  }

  @Test
  void answersAtOnceWithAnActThatTheCatalogueHas() {
    acts.find(OneActCellar.CELEX);
    var asked = cellar.asked.size();

    var lookup = lookups.lookUp(OneActCellar.ELI);

    assertThat(lookup).isCompletedWithValue(Optional.of(OneActCellar.ACT));
    assertThat(cellar.asked).hasSize(asked);
  }

  @Test
  void joinsTwoLookupsOfOneAct() throws Exception {
    jdbc.sql("truncate catalogued_act").update();
    // The lock lets the reads of the store pass and stops the write of the act that Cellar gave.
    var locked = new CountDownLatch(1);
    var release = new CountDownLatch(1);
    var lock =
        CompletableFuture.runAsync(() ->
            transactions.executeWithoutResult(status -> {
              jdbc.sql("lock table catalogued_act in exclusive mode").update();
              locked.countDown();
              await().until(() -> release.getCount() == 0);
            }));
    locked.await();

    var asked = cellar.asked.size();
    var first = lookups.lookUp(OneActCellar.ELI);
    await().until(this::aWriterWaitsForALock);
    var second = lookups.lookUp(OneActCellar.ELI);
    release.countDown();

    assertThat(second).isSameAs(first);
    assertThat(first.get(1, TimeUnit.MINUTES)).hasValue(OneActCellar.ACT);
    assertThat(cellar.asked.subList(asked, cellar.asked.size()))
        .containsExactly("ELI " + OneActCellar.ELI);
    lock.get(1, TimeUnit.MINUTES);
  }

  @Test
  void keepsTheAnswerThatNoActHasTheIdentifier() throws Exception {
    var asked = Collections.frequency(cellar.asked, UNKNOWN.celex());

    assertThat(lookups.lookUp(UNKNOWN).get(1, TimeUnit.MINUTES)).isEmpty();
    var again = lookups.lookUp(UNKNOWN);

    assertThat(again).isCompletedWithValue(Optional.empty());
    assertThat(Collections.frequency(cellar.asked, UNKNOWN.celex())).isEqualTo(asked + 1);
  }

  @Test
  void answersTheLawOnADayWithApplyingVersionsAndUntil() {
    var act = acts.find(OneActCellar.CELEX).orElseThrow();
    var day = LocalDate.of(2022, 2, 14);

    var law = laws.on(act, day).orElseThrow();

    assertThat(law.day()).isEqualTo(day);
    assertThat(law.until()).isEqualTo(LocalDate.of(2026, 3, 22));
    assertThat(law.applying()).isNotEmpty();
    assertThat(law.deferred()).isNull();
  }

  @Test
  void asksTheDomainServicesForAComparison() {
    var act = acts.find(OneActCellar.CELEX).orElseThrow();
    var day = LocalDate.of(2022, 2, 14);
    var law = laws.of(act, Language.ENG, Map.of());
    var version = act.timeline().versions().getLast();
    var changes = Set.of(new ChangeOfAnAct(act.id(), Set.of()));

    assertThat(laws.onADay(law, day)).isEqualTo(theLaw.on(law, day));
    assertThat(laws.notApplyingYet(law, version, day, List.of("art_1")))
        .isEqualTo(theLaw.notApplyingYet(law, version, day, List.of("art_1")));
    assertThat(laws.applying(act, changes))
        .isNotNull()
        .isEqualTo(dates.applying(act.dates(), changes));
  }

  private boolean aWriterWaitsForALock() {
    return jdbc.sql("select exists (select from pg_stat_activity where wait_event_type = 'Lock')")
        .query(Boolean.class)
        .single();
  }
}
