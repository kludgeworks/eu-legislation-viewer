// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * What the three views of a comparison (Differences, Whole text and Synopsis) have in common: the
 * differences, the outline of the later text beside them, the sidenotes, the pieces that the
 * sidenotes repeat and the controls. It only holds these values.
 *
 * @param differences the differences of the comparison
 * @param outline the outline of the later text
 * @param sidenotes the sidenote of each difference, by the number of the difference
 * @param pieces the pieces that the sidenotes repeat, each one time
 * @param page the address of the comparison in the view that shows
 * @param views the links to the views of the comparison
 * @param legend what the summary and the legend of the controls say
 */
public record ComparedView(
    DifferencesView differences,
    OutlineView outline,
    Map<Integer, SidenoteView> sidenotes,
    SidenotePieces pieces,
    CompareAddress page,
    List<ControlsView.ViewLink> views,
    ControlsView.Legend legend) {

  /** Returns the number of the differences. */
  public int total() {
    return differences.numbers().size();
  }

  /** Returns the sidenote of the difference {@code shown}. Each difference has one. */
  public SidenoteView sidenote(DifferencesView.Shown shown) {
    return Objects.requireNonNull(sidenotes.get(shown.number()));
  }
}
