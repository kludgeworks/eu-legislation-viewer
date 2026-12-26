// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.time.LocalDate;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * The original text of an act is its first version. It starts on the entry into force of the act.
 * If the whole act applies provisionally before it enters into force, it starts on the first day
 * from which the act applies provisionally: from that day, the act binds the parties. For example,
 * 22021A0430(01) from 1 January 2021. If no date of the act gives a day for its entry into force,
 * the earliest day that Cellar lists as its entry into force counts, else its date of document. For
 * example, 22026A00184 from 1 May 2026. The first case that is true gives the answer: the original
 * text as a version, or empty if the act has none.
 *
 * @param id the act
 * @param entryIntoForce the entry into force that the dates of the act give, or null
 * @param listed the days that Cellar lists as the entry into force of the act, with no placeholder
 * @param provisionallyFrom the first day from which the whole act applies provisionally, or null if
 *     it does not
 * @param dateOfDocument the date of the document. Null if Cellar does not give it.
 * @param consolidations the consolidated versions of the act, in the order of their dates
 * @param texts the Formex of the act as published, by language
 */
record TheOriginalTextOfAnAct(
    ActIdentifier id,
    @Nullable LocalDate entryIntoForce,
    List<LocalDate> listed,
    @Nullable LocalDate provisionallyFrom,
    @Nullable LocalDate dateOfDocument,
    List<Version> consolidations,
    Map<Language, Version.Formex> texts)
    implements Rule<Optional<Version>> {

  TheOriginalTextOfAnAct {
    listed = List.copyOf(listed);
    consolidations = List.copyOf(consolidations);
    texts = Collections.unmodifiableMap(new LinkedHashMap<>(texts));
  }

  @Override
  public Optional<Version> answer() {
    var from = from();
    // A consolidation that starts on the day of the original text replaces it only in the
    // languages that the consolidation has: for the other languages, the act keeps its original
    // text.
    if (consolidations.stream().anyMatch(v -> v.date().equals(from))) {
      var remaining = new EnumMap<Language, Version.Formex>(Language.class);
      remaining.putAll(texts);
      consolidations.stream()
          .filter(v -> v.date().equals(from))
          .forEach(v -> remaining.keySet().removeAll(v.languages()));
      return remaining.isEmpty()
          ? Optional.empty()
          : Optional.of(Version.original(from, id, remaining.keySet(), remaining));
    }
    // A consolidation can start before the original text: a corrigendum published before the
    // entry into force, for example 2020/1812. Then the original text starts from the date of the
    // document, if that is before the consolidation, so that a reader can compare the act as
    // published with it. If not, the act has no original text.
    var document = dateOfDocument;
    if (!consolidations.isEmpty()
        && consolidations.getFirst().date().isBefore(from)
        && document != null) {
      return consolidations.getFirst().date().isAfter(document)
          ? Optional.of(Version.original(document, id, texts.keySet(), texts))
          : Optional.empty();
    }
    // Else the original text starts on its first day.
    return Optional.of(Version.original(from, id, texts.keySet(), texts));
  }

  /**
   * Returns the entry into force, or the first day of provisional application if it is earlier. The
   * entry into force comes from the dates of the act, else from the days that Cellar lists, else it
   * is the date of document.
   *
   * @throws IllegalArgumentException if Cellar gives none of them
   */
  private LocalDate from() {
    var entry =
        first()
            .orElseThrow(() ->
                new IllegalArgumentException("neither an entry into force nor a date of document"));
    var provisionally = provisionallyFrom;
    return provisionally != null && provisionally.isBefore(entry) ? provisionally : entry;
  }

  /**
   * Returns the entry into force from the dates of the act, else the earliest day that Cellar
   * lists, else the date of document. Empty if Cellar gives none of them.
   */
  private Optional<LocalDate> first() {
    return Optional.ofNullable(entryIntoForce)
        .or(() -> listed.stream().min(Comparator.naturalOrder()))
        .or(() -> Optional.ofNullable(dateOfDocument));
  }
}
