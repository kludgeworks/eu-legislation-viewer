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
 * The original text of an act is its first version. The first case that is true gives the answer:
 * the original text as a version, or empty if the act has none.
 *
 * {@snippet
 *  lang="properties" file="catalogue/the-versions-of-an-act.feature" region="the-original-text-of-an-act"
 * }
 *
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
    // A corrigendum published before the entry into force can start a consolidation before the
    // original text.
    var document = dateOfDocument;
    if (!consolidations.isEmpty()
        && consolidations.getFirst().date().isBefore(from)
        && document != null) {
      return consolidations.getFirst().date().isAfter(document)
          ? Optional.of(Version.original(document, id, texts.keySet(), texts))
          : Optional.empty();
    }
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
