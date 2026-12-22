// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Periods.Period;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheStateOnADay.Days;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheStateOnADay.DoesNotApplyYet;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheStateOnADay.LegalState;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/**
 * A rule of the state on a day ({@link TheStateOnADay#STATES}) alone. The dates are those of the
 * example of the feature: 2016/679 enters into force on 24 May 2016 and applies from 25 May 2018.
 */
class StateRulesTest {

  private static final LocalDate ENTRY_INTO_FORCE = LocalDate.of(2016, 5, 24);
  private static final LocalDate APPLIES = LocalDate.of(2018, 5, 25);
  private static final Applying FROM = new Applying.From(APPLIES, false, List.of());

  @Test
  void anActInForceDoesNotApplyBeforeTheDayFromWhichItApplies() {
    var days = new Days(ENTRY_INTO_FORCE, null, APPLIES, APPLIES, null, null, null);

    assertThat(new DoesNotApplyYet().of(facts(days, FROM)))
        .hasValue(new Period<>(ENTRY_INTO_FORCE, APPLIES, new LegalState.NotApplying(FROM)));
  }

  @Test
  void anActWithNoDayFromWhichItCanApplyHasNoSuchPeriod() {
    var days = new Days(ENTRY_INTO_FORCE, null, null, null, null, null, null);

    assertThat(new DoesNotApplyYet().of(facts(days, null))).isEmpty();
  }

  @Test
  void theProvisionalDateIsOnTheProvisionalDay() {
    var days = new Days(ENTRY_INTO_FORCE, null, APPLIES, APPLIES, null, APPLIES, null);
    var provisional =
        new ActDate(
            ENTRY_INTO_FORCE,
            ActDate.Kind.APPLICATION,
            false,
            true,
            new ActDate.Clause(null, null, List.of(), List.of(), List.of(), ""),
            ActDate.Source.CELLAR);

    assertThatIllegalArgumentException()
        .isThrownBy(() -> new StateFacts(days, FROM, null, provisional, List.of()));
  }

  private static StateFacts facts(Days days, @Nullable Applying applying) {
    return new StateFacts(days, applying, null, null, List.of());
  }
}
