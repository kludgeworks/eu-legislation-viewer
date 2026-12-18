// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * The pieces that many sidenotes of one view repeat, each sent once. An act amended by many acts in
 * one range has thousands of differences, and their sidenotes name the same acts: 2005/396 from
 * December 2024 to August 2026 has 2,685 sidenotes but 12 hover texts and 9 lists of dates, 17 MB
 * of its 35 MB.
 *
 * <p>The view sends the pieces in a template before the differences (comparison/web/Sidenote.kt),
 * and each sidenote names its pieces by id. js/sidenotes.js sets the hover text of who made the
 * difference from them, and fills a fold of dates when the reader opens it. A list of dates is a
 * piece only if it is long enough to fold ({@link #FOLDED}). A shorter one shows as it is.
 */
public final class SidenotePieces {

  /** The fewest dates that fold. Fewer show as they are. */
  public static final int FOLDED = 6;

  private final Map<String, String> published = new LinkedHashMap<>();
  private final Map<List<Message>, String> dates = new LinkedHashMap<>();

  private SidenotePieces() {}

  /** Returns the pieces of {@code sidenotes}, each once, numbered in the order of the sidenotes. */
  public static SidenotePieces of(Collection<SidenoteView> sidenotes) {
    var pieces = new SidenotePieces();
    for (var sidenote : sidenotes) {
      pieces.record(sidenote.published(), sidenote.dates());
      for (var cell : sidenote.cells()) {
        pieces.record(cell.published(), cell.dates());
      }
    }
    return pieces;
  }

  private void record(@Nullable String hover, List<Message> dateList) {
    if (hover != null) {
      published.computeIfAbsent(hover, each -> "published-" + (published.size() + 1));
    }
    if (dateList.size() >= FOLDED) {
      dates.computeIfAbsent(dateList, each -> "dates-" + (dates.size() + 1));
    }
  }

  /** Returns the hover texts of who made the differences, each by its id. */
  public Map<String, String> published() {
    var byId = new LinkedHashMap<String, String>();
    published.forEach((hover, id) -> byId.put(id, hover));
    return Collections.unmodifiableMap(byId);
  }

  /** Returns the lists of dates that fold, each by its id. */
  public Map<String, List<Message>> dates() {
    var byId = new LinkedHashMap<String, List<Message>>();
    dates.forEach((list, id) -> byId.put(id, list));
    return Collections.unmodifiableMap(byId);
  }

  /** Returns the id of the hover text of {@code sidenote}, or null if it has none. */
  public @Nullable String published(SidenoteView sidenote) {
    var hover = sidenote.published();
    return hover == null ? null : published.get(hover);
  }

  /** Returns the id of the hover text of {@code cell}, or null if it has none. */
  public @Nullable String published(SidenoteView.CellNote cell) {
    var hover = cell.published();
    return hover == null ? null : published.get(hover);
  }

  /** Returns the id of the dates of {@code sidenote}, or null if they are too few to fold. */
  public @Nullable String dates(SidenoteView sidenote) {
    return dates.get(sidenote.dates());
  }

  /** Returns the id of the dates of {@code cell}, or null if they are too few to fold. */
  public @Nullable String dates(SidenoteView.CellNote cell) {
    return dates.get(cell.dates());
  }
}
