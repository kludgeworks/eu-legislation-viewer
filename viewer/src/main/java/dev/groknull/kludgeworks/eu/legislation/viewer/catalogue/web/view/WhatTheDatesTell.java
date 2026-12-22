// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheStateOnADay.LegalState;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * What the dates of an act tell a page, as the domain gives them to the controller. A view reads
 * them.
 *
 * @param provisional the provisional application of the act on the day of its first version, or
 *     null if it does not apply provisionally on that day
 * @param adopted whether the act was adopted on or before the day asked
 * @param appliesLater how the act as published applies, if the version of the page is the act as
 *     published and it first applies after the day on which it starts. Null if not.
 */
public record WhatTheDatesTell(
    LegalState.@Nullable AppliesProvisionally provisional,
    boolean adopted,
    @Nullable AppliesLater appliesLater) {

  /**
   * How the act as published applies, when it first applies after the day on which it starts.
   *
   * @param from the day from which it first applies
   * @param inPart whether it applies only in part from {@code from}
   * @param inFull the day from which the whole act applies, if that is after {@code from}, or null
   * @param unknownDays the provisions that set a day from which the act applies, where Cellar does
   *     not know the day
   */
  public record AppliesLater(
      LocalDate from,
      boolean inPart,
      @Nullable LocalDate inFull,
      List<ActDate.Provision> unknownDays) {
    public AppliesLater {
      unknownDays = List.copyOf(unknownDays);
    }
  }
}
