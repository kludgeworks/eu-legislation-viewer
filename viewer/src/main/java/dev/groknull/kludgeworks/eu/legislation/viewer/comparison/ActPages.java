// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionId;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.util.Optional;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/** Reads the place The act, and the details that a reader can open in its text. */
public interface ActPages {
  sealed interface Selection {
    @ValueObject
    record Adopted() implements Selection {}

    @ValueObject
    record After(ActIdentifier amendment) implements Selection {}

    /**
     * The text after the last amending act that a text includes, in the order of the list of
     * amending acts. If a text includes none, the act as adopted.
     */
    @ValueObject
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

  /**
   * Returns the text of the page: the later text with the changes in their position, and the sign
   * of each change. Returns empty unless the texts of the page are ready and stored.
   */
  Optional<ActText<ActPage.Change>> text(ActPage page);

  /**
   * Returns the text after the selected act of the page as it reads: no removed words, no deleted
   * provisions and no signs. In a comparison, it is the text of the selected act, also when the
   * text of the compared act is the later one. Returns empty unless the text is ready and stored.
   */
  Optional<ActPage.PlainText> plainText(ActPage page);

  /**
   * Returns whether {@code provision} of the later text of the page has a history to open. A kept
   * deletion can have one. Returns false unless the texts of the page are ready.
   */
  boolean hasAHistory(ActPage page, ProvisionId provision);

  /** Returns whether {@code act} is an amending act of the page. The act itself is not one. */
  boolean amends(ActPage page, ActIdentifier act);

  /**
   * Returns whether the list of amending acts of the page names {@code act}: an amending act or the
   * act as adopted. The other text of a comparison is the text after such an act.
   */
  boolean lists(ActPage page, ActIdentifier act);

  Optional<ActPage.OpenChange> change(ActPage page, DifferenceId difference);

  Optional<ActPage.History> history(ActPage page, ProvisionId provision);

  /** Reads the provision in the two texts of the selected act of its history. */
  Optional<ActPage.HistoricalChange> historicalChange(
      ActPage historical, ActPage.History history, ActPage.HistoryEntry entry);
}
