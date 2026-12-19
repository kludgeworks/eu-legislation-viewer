// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * The head of the page of the Official Journal where a published act starts, as EUR-Lex prints it
 * in {@code oj-hd-*}. It holds:
 *
 * <ul>
 *   <li>the date, for example "14.11.2015"
 *   <li>the language, for example "EN"
 *   <li>the name of the Journal
 *   <li>the reference of the act in the Journal
 * </ul>
 *
 * <p>The reference has one of two forms:
 *
 * <ul>
 *   <li>The issue and page, for example "L 299/1". The Journal published an act in an issue until
 *       30 September 2023.
 *   <li>The series and the number of the act in the series, for example "L series 2024/2181". From
 *       1 October 2023, the Journal publishes each act on its own, without an issue. In the C
 *       series, the number starts with the letter of the series, for example "C series
 *       C/2024/4016".
 * </ul>
 */
@NullMarked
public record JournalHeader(String date, String language, String journal, String reference) {
  private static final LocalDate NICE = LocalDate.of(2003, 2, 1);
  private static final DateTimeFormatter DATE =
      DateTimeFormatter.ofPattern("d.M.yyyy", Locale.ROOT);

  /**
   * Returns the header of {@code text}, from the publication of its source. The reference has the
   * issue and page if the publication has an issue number. Else it has the series and the number of
   * the act in the series. Returns null in these cases:
   *
   * <ul>
   *   <li>a consolidated version
   *   <li>an act published before February 2003, when the Journal was the Journal of the
   *       Communities
   *   <li>an act whose series or date is not known
   *   <li>an act with an issue number and no page
   *   <li>an act with no issue number and no number in the series
   * </ul>
   */
  public static @Nullable JournalHeader of(Element text) {
    var publication = child(child(text, "source"), "publication");
    var lang = text.attribute("xml:lang");
    if (!"original".equals(text.attribute("kind")) || publication == null || lang == null) {
      return null;
    }
    var series = publication.attribute("series");
    var date = publication.attribute("date");
    if (series == null || date == null || LocalDate.parse(date).isBefore(NICE)) {
      return null;
    }
    var language = Language.ofIso(lang);
    var reference = reference(publication, series, language);
    return reference == null
        ? null
        : new JournalHeader(
            LocalDate.parse(date).format(DATE),
            lang.toUpperCase(Locale.ROOT),
            language.journal(),
            reference);
  }

  private static @Nullable String reference(Element publication, String series, Language language) {
    var number = publication.attribute("number");
    var page = publication.attribute("page");
    var document = publication.attribute("document");
    if (number != null) {
      return page == null ? null : series + " " + number + "/" + page;
    }
    if (document == null) {
      return null;
    }
    return language.series(series) + " " + ("C".equals(series) ? "C/" + document : document);
  }

  private static @Nullable Element child(@Nullable Element element, String name) {
    return element == null
        ? null
        : element.children().stream()
            .filter(child -> child.name().equals(name))
            .findFirst()
            .orElse(null);
  }
}
