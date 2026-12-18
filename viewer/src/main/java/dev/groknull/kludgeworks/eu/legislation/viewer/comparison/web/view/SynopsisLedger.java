// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import java.time.LocalDate;
import java.util.Map;

/**
 * What the ledger of the Synopsis view adds to the views of a comparison: the neighbours of the
 * differences, what last made each neighbour as it is, the two days of its column heads and the
 * address from which a fold loads its rows. It only holds these values.
 *
 * @param neighbours each occurrence beside a fold, as the later text has it, by eId
 * @param histories what last made each neighbour as it is, by eId
 * @param from the day of the earlier text, in the head of its column
 * @param to the day of the later text, in the head of its column
 * @param same the address from which a fold loads its rows, or empty when a fold does not open
 */
public record SynopsisLedger(
    Map<String, Element> neighbours,
    Map<String, SidenoteView.History> histories,
    LocalDate from,
    LocalDate to,
    String same) {

  /** Returns true if every occurrence beside the {@code fold} is one of the neighbours. */
  public boolean known(DifferencesView.Fold fold) {
    return fold.beside().stream().allMatch(occurrence -> neighbours.containsKey(occurrence.eId()));
  }
}
