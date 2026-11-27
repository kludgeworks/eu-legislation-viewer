// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/**
 * A notice that the act of an open page changed while the reader reads it. The server pushes it to
 * the page. The page does not change by itself: the notice says what changed, and the reader loads
 * the page again to see it.
 *
 * @param notice what changed. For example, "A newer version exists: it applies from 1 December
 *     2026. Load this page again to see it."
 */
public record NoticeView(Message notice) {

  /** Returns the notice that a newer version exists, which applies from {@code date}. */
  public static NoticeView newerVersion(LocalDate date) {
    return new NoticeView(Message.of("notice.newer").with("day", date));
  }

  /**
   * Returns the notice that the text of the page was replaced. {@code republished} is the day the
   * Publications Office published it again, or null if the viewer prepared it again.
   */
  public static NoticeView replaced(@Nullable LocalDate republished) {
    return new NoticeView(
        republished == null
            ? Message.of("notice.prepared")
            : Message.of("notice.republished").with("day", republished));
  }
}
