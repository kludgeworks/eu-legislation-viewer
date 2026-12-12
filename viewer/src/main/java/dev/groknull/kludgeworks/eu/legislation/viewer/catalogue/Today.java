// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import java.time.LocalDate;

/** Tells the API which day is today: the day in Brussels ({@link TheVersionsOfAnAct#today}). */
public interface Today {

  /** Returns today. */
  LocalDate today();
}
