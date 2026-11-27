// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActOverTime;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * Tests the messages of the state line of an act itself on a day, as the English bundle says them.
 * The act is 185/2010, which 2015/1998 repealed: Cellar gives 14 November 2015 as its end of
 * validity.
 */
class HistoryMessagesTest {
  private static final Act REPEALED = RecordedActs.act(new ActIdentifier("32010R0185"));
  private static final Words WORDS = Words.in(Locale.UK);

  @Test
  void saysThatARepealedActIsNoLongerInForceAndWhichActRepealedIt() {
    assertThat(own(LocalDate.of(2020, 1, 1), Tense.PRESENT))
        .isEqualTo(
            "Reg. (EU) 185/2010 is no longer in force. Its end of validity is 14 November 2015."
                + " 2015/1998 repealed it.");
  }

  @Test
  void saysItInThePastTenseForADayInThePast() {
    assertThat(own(LocalDate.of(2016, 1, 1), Tense.PAST))
        .startsWith("Reg. (EU) 185/2010 was no longer in force.");
  }

  @Test
  void givesTheStateFromTheDatesOnTheLastDayOfValidity() {
    assertThat(own(LocalDate.of(2015, 11, 14), Tense.PRESENT))
        .startsWith("Reg. (EU) 185/2010 applies.");
  }

  @Test
  void theTenseObeysTheDay() {
    var today = LocalDate.of(2021, 6, 1);

    assertThat(Tense.of(today.minusDays(1), today)).isEqualTo(Tense.PAST);
    assertThat(Tense.of(today, today)).isEqualTo(Tense.PRESENT);
    assertThat(Tense.of(today.plusDays(1), today)).isEqualTo(Tense.PRESENT);
  }

  private static String own(LocalDate day, Tense tense) {
    var history = ActOverTime.of(REPEALED, Language.ENG).on(day, day);
    return HistoryMessages.own(history, Objects.requireNonNull(history.state()), tense).stream()
        .map(WORDS::text)
        .collect(Collectors.joining(" "));
  }
}
