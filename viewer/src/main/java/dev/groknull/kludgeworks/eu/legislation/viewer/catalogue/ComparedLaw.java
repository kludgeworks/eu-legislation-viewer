// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Timeline.TwoDays;
import java.time.Instant;
import java.time.LocalDate;
import org.jmolecules.ddd.annotation.ValueObject;

/**
 * What a reader gets who asks to compare the law of an act on two days, in a language. {@link
 * ComparedLaws} gives it. A page only shows the case that it gets.
 */
public sealed interface ComparedLaw {

  /** Returns the two days of the comparison. */
  TwoDays days();

  /** Returns what the rules tell of the act for each day. */
  ActOverTime overTime();

  /** Returns today, for the tense of the words and the labels of the versions. */
  LocalDate today();

  /**
   * From is a day before the first version of the act: that day has no text.
   *
   * @param overTime what the rules tell of the act for each day
   * @param afterFirst the day on which a comparison from the first version can end
   * @param today today, for the tense of the words
   */
  @ValueObject
  record BeforeTheAct(ActOverTime overTime, TwoDays days, LocalDate afterFirst, LocalDate today)
      implements ComparedLaw {}

  /**
   * The viewer prepares the act in the language.
   *
   * @param overTime what the rules tell of the act for each day
   * @param preparation how far the preparation is
   * @param now this instant, which tells how long the preparation takes
   * @param today today, for the labels of the versions
   */
  @ValueObject
  record Preparing(
      ActOverTime overTime, TwoDays days, Preparation preparation, Instant now, LocalDate today)
      implements ComparedLaw {}

  /**
   * The act is prepared in the language.
   *
   * @param overTime what the rules tell of the act for each day
   * @param preparation the texts of the act, each built or not
   * @param earlier the version whose text shows the law on the earlier day
   * @param later the version whose text shows the law on the later day
   * @param compared what the comparison covers
   * @param today today, for the tense of the words and the links
   */
  @ValueObject
  record Prepared(
      ActOverTime overTime,
      TwoDays days,
      Preparation preparation,
      Version earlier,
      Version later,
      ComparedDays compared,
      LocalDate today)
      implements ComparedLaw {}
}
