// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.content;

import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import net.sf.saxon.s9api.XdmNode;

/**
 * The store of legal texts. It keeps one text for each version (by its CELEX) and language, known
 * by its {@link TextId}.
 */
public interface Content {

  /**
   * Stores the text of a version in a language, in the transaction of the caller.
   *
   * <ul>
   *   <li>If the same text is stored for the version and language already, nothing is written.
   *   <li>If another text is stored, it is removed, and the new text replaces it. This publishes
   *       {@link TextReplaced}.
   *   <li>If no text is stored, this publishes {@link TextStored}.
   * </ul>
   *
   * @param celex the CELEX of the version, for example {@code 02015R1998-20260322}
   * @param converter the version of the converter that made the text
   * @param legalText the output of the converter, a document whose element is {@code legalText}
   * @return the identity of the stored text
   */
  TextId store(String celex, Language language, String converter, XdmNode legalText);

  /**
   * Returns the text, as it was stored. The returned element is {@code legalText}. Returns none if
   * no such text is stored.
   */
  Optional<Element> read(TextId text);

  /** Returns the text in the public model. Returns none if no such text is stored. */
  Optional<PublicText> publicText(TextId text);

  /**
   * Returns the occurrence {@code eId} of the text in the public model, with the footnotes that it
   * refers to. Returns none if no such text is stored, or if the text has no occurrence {@code eId}
   * outside the kept deletions of a consolidation.
   */
  Optional<PublicText.OccurrenceWithFootnotes> publicOccurrence(TextId text, String eId);

  /**
   * Returns an occurrence in the public model. For example, an occurrence of a comparison, in which
   * {@code diff:ins} and {@code diff:del} show what changed.
   */
  PublicText.Occurrence publicOccurrence(Element occurrence);

  /**
   * Returns the wording of an occurrence of a comparison, in which {@code diff:ins} and {@code
   * diff:del} show what changed: the text before and after the change, and the runs of words.
   */
  PublicText.Edited publicWording(Element occurrence);

  /**
   * Returns the outline of the text, kept when the text was stored. Returns none if no such text is
   * stored.
   */
  Optional<Outline> outline(TextId text);

  /**
   * Returns the tags of the text, by the part of the text that each tag is on, kept when the text
   * was stored. Returns none if no such text is stored.
   */
  Optional<Tagging> tags(TextId text);

  /**
   * Returns the outline and the tags of the text, from one read, kept when the text was stored.
   * Returns none if no such text is stored. A caller that needs the two uses this, so that they are
   * of the same text also if the text is replaced between two reads.
   */
  Optional<Outlined> outlined(TextId text);

  /** Returns whether the text is stored. */
  boolean contains(TextId text);

  /** Returns the version and the language of the text. Returns none if no such text is stored. */
  Optional<TextOfAVersion> versionOf(TextId text);

  /** Returns the texts that are stored for these versions in the language, by CELEX. */
  Map<String, TextId> texts(Collection<String> celexes, Language language);
}
