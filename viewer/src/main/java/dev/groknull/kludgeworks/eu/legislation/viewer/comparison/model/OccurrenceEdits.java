// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Table;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import java.util.List;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * How the own blocks and footnotes of an occurrence differ from those of the occurrence that it
 * was.
 *
 * @param blocks its own blocks as they show: a changed block with its edits word by word, an
 *     inserted block whole as an insertion, and each deleted block whole as a deletion, where it
 *     stood. It counts the edited words of the blocks and of the footnotes.
 * @param footnotes its footnotes, with their edits against the footnotes that it had, with the
 *     deleted footnotes where they stood. Null if the footnotes say the same.
 * @param tables differing tables of the occurrence's own blocks, in order
 */
@ValueObject
record OccurrenceEdits(Pieces.Shown blocks, @Nullable Element footnotes, List<Table> tables) {
  OccurrenceEdits {
    tables = List.copyOf(tables);
  }
}
