// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import java.time.LocalDate;

/**
 * The tense of the words about a day: the tense obeys the day. A message chooses its form from it:
 * {@code {tense, select, past {applied} other {applies}}}.
 */
public enum Tense {
  /** The day is before today: "did not apply yet". */
  PAST,
  /** The day is today or a later day: "does not apply yet". */
  PRESENT;

  /** Returns the tense for {@code day}, where today is {@code today}. */
  public static Tense of(LocalDate day, LocalDate today) {
    return day.isBefore(today) ? PAST : PRESENT;
  }
}
