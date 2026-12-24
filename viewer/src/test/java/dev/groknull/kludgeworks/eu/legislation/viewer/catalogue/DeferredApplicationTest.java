// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.RuleBooks;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheLawOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * Tests the deferred application of an act: the act is in force, but it does not apply in full on
 * the day yet. The acts are 2016/679, 2018/1862 and 2020/466, as Cellar has them.
 */
class DeferredApplicationTest {
  private static final TheLawOfAnAct LAW = RuleBooks.catalogue(TheLawOfAnAct.class);
  private static final LocalDate GDPR_IN_FULL = LocalDate.of(2018, 5, 25);
  private static final LocalDate SIS_IN_FULL = LocalDate.of(2023, 3, 7);

  /** 2016/679: in force on 24 May 2016, applies from 25 May 2018. */
  private static final Act GDPR = RecordedActs.act(new ActIdentifier("32016R0679"));

  /**
   * 2018/1862: in force on 27 December 2018, applies in part from that day, and in full from 7
   * March 2023.
   */
  private static final Act SIS = RecordedActs.act(new ActIdentifier("32018R1862"));

  /** 2020/466: Cellar gives only its entry into force, 1 April 2020. */
  private static final Act AT_ONCE = RecordedActs.act(new ActIdentifier("32020R0466"));

  @Test
  void anActInForceThatDoesNotApplyYetHasItsApplicationDeferredInFull() {
    var deferred = deferred(GDPR, LocalDate.of(2017, 3, 1));

    assertThat(deferred).isPresent();
    assertThat(deferred.orElseThrow().day()).isEqualTo(GDPR_IN_FULL);
    assertThat(deferred.orElseThrow().partial()).isFalse();
  }

  @Test
  void anActHasNoDeferredApplicationFromTheDayItAppliesInFull() {
    assertThat(deferred(GDPR, GDPR_IN_FULL)).isEmpty();
    assertThat(deferred(GDPR, GDPR_IN_FULL.minusDays(1))).isPresent();
  }

  @Test
  void anActThatAppliesInPartHasAPartialDeferredApplication() {
    var deferred = deferred(SIS, LocalDate.of(2022, 8, 1));

    assertThat(deferred).isPresent();
    assertThat(deferred.orElseThrow().day()).isEqualTo(SIS_IN_FULL);
    assertThat(deferred.orElseThrow().partial()).isTrue();
    // Cellar gives a part the day of the first version, so a part applies on that day.
    assertThat(deferred(SIS, LocalDate.of(2018, 12, 27)))
        .map(DeferredApplication::partial)
        .hasValue(true);
  }

  @Test
  void anActThatAppliesFromItsEntryIntoForceHasNoDeferredApplication() {
    assertThat(deferred(AT_ONCE, LocalDate.of(2020, 4, 1))).isEmpty();
    assertThat(deferred(AT_ONCE, LocalDate.of(2025, 1, 1))).isEmpty();
  }

  @Test
  void aDayBeforeTheFirstVersionHasNoDeferredApplication() {
    assertThat(deferred(GDPR, LocalDate.of(2016, 5, 23))).isEmpty();
  }

  private static Optional<DeferredApplication> deferred(Act act, LocalDate day) {
    return Optional.ofNullable(
        LAW.on(LAW.of(act, Language.ENG, Map.of()), day).deferredApplication());
  }
}
