// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionId;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** Reads the place The act, and the details that a reader can open in its text. */
public interface ActPages {
  sealed interface Selection {
    record Adopted() implements Selection {}

    record After(ActIdentifier amendment) implements Selection {}

    /**
     * The text after the last amending act that a text includes, in the order of the list of
     * amending acts. If a text includes none, the act as adopted.
     */
    record Last() implements Selection {}
  }

  /**
   * Opens the selected text. If supplied, comparedWith names the amending act of the other text of
   * a comparison: the later text of that act. The two texts are in the order of the texts, so the
   * text of comparedWith can be the earlier or the later text. It can name an act with the same
   * text as the selection.
   */
  ActPage open(
      ActIdentifier act,
      Language language,
      Selection selection,
      @Nullable ActIdentifier comparedWith);

  Optional<ActPage.OpenChange> change(ActPage page, DifferenceId difference);

  Optional<ActPage.History> history(ActPage page, ProvisionId provision);
}
