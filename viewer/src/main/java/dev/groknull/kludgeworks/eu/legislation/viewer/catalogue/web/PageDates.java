// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.DatesOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.WhatTheDatesTell;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/** Asks {@link DatesOfAnAct} what a page of an act says of the dates of the act. */
public final class PageDates {
  private PageDates() {}

  /**
   * Returns what the dates of {@code act} tell the page of {@code version} for the day {@code
   * asked}.
   *
   * @param version the version of the page, or null if the page has none
   */
  public static WhatTheDatesTell of(
      DatesOfAnAct dates, Act act, @Nullable Version version, LocalDate asked) {
    var versions = act.timeline().versions();
    var provisional =
        versions.isEmpty()
            ? null
            : dates.provisionallyOn(act, versions.getFirst().date()).orElse(null);
    var appliesLater =
        version == null
            ? null
            : act.dates()
                .appliesLater(version)
                .map(from ->
                    new WhatTheDatesTell.AppliesLater(
                        from,
                        dates.inPartFrom(act, from),
                        dates.inFullAfter(act, from).orElse(null),
                        act.dates().unknownDays()))
                .orElse(null);
    return new WhatTheDatesTell(provisional, dates.adoptedBy(act, asked), appliesLater);
  }
}
