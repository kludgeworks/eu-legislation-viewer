// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.content.application;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outlined;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextOfAVersion;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;

/**
 * The store of texts. It keeps one text for each version and language: its JSON, the digest of the
 * JSON, its outline and its tags ({@link Outlined}), the version of the outline rules that made
 * them and the converter that made the text. All of it is written once, with the text. Only an
 * outline that other outline rules made is written again, with its tags.
 */
public interface TextStore {

  /**
   * Returns the text stored for the version in the language, if there is one. The version and
   * language stay locked until the transaction ends, also when no text is stored yet, so that two
   * writers do not store or replace it at the same time.
   */
  Optional<Kept> lock(String celex, Language language);

  /**
   * Keeps a text. There must be no text for the version in the language.
   *
   * @param rules the version of the outline rules that made {@code outlined}
   * @param json the text as {@code Encoder} writes it
   */
  Added add(
      String celex,
      Language language,
      String converter,
      byte[] digest,
      Outlined outlined,
      String rules,
      byte[] json);

  /** Removes the text. */
  void remove(TextId text);

  /**
   * Removes the texts of the version, in every language.
   *
   * @return the texts removed, by language
   */
  Map<Language, TextId> remove(String celex);

  /** Returns the JSON of the text, if it is kept. */
  Optional<byte[]> json(TextId text);

  /**
   * Returns the outline and the tags of the text, if it is kept and the outline rules of {@code
   * rules} made them. Returns empty for an outline that other rules made.
   */
  Optional<Outlined> outline(TextId text, String rules);

  /**
   * Replaces the outline and the tags of the text, which must be kept, with those that {@code
   * rules} made.
   */
  void outline(TextId text, Outlined outlined, String rules);

  /** Returns whether the text is kept. */
  boolean contains(TextId text);

  /** Returns the version and the language of the text, if it is kept. */
  Optional<TextOfAVersion> versionOf(TextId text);

  /** Returns the texts kept for these versions in the language, by CELEX. */
  Map<String, TextId> texts(Collection<String> celexes, Language language);

  /**
   * A text as it is kept.
   *
   * @param digest the SHA-256 of its JSON
   */
  @SuppressWarnings("ArrayRecordComponent") // a digest is bytes, and no caller compares records
  record Kept(TextId id, byte[] digest) {}

  /**
   * A text that was added.
   *
   * @param bytes how many bytes it takes in the store
   */
  record Added(TextId id, int bytes) {}
}
