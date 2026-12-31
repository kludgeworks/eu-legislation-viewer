// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.legaltext;

import static dev.kludgeworks.eulaw.content.AttributeName.DOCUMENT;
import static dev.kludgeworks.eulaw.content.AttributeName.NUMBER;
import static dev.kludgeworks.eulaw.content.AttributeName.PAGE;
import static dev.kludgeworks.eulaw.content.AttributeName.SERIES;
import static dev.kludgeworks.eulaw.content.AttributeName.XML_LANG;
import static dev.kludgeworks.eulaw.content.ElementName.PUBLICATION;
import static dev.kludgeworks.eulaw.content.ElementName.SOURCE;

import dev.kludgeworks.eulaw.content.AttributeName;
import dev.kludgeworks.eulaw.content.AttributeValues.DocumentKind;
import dev.kludgeworks.eulaw.content.Element;
import dev.kludgeworks.eulaw.content.ElementName;
import dev.kludgeworks.eulaw.language.Language;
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
  /** The letter of the series for information and notices. */
  private static final String INFORMATION = "C";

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
    var publication = child(child(text, SOURCE), PUBLICATION);
    var lang = text.attribute(XML_LANG);
    if (publication == null
        || lang == null
        || text.attribute(DocumentKind.KIND_KEY) != DocumentKind.ORIGINAL) {
      return null;
    }
    var series = publication.attribute(SERIES);
    var date = publication.attribute(AttributeName.DATE);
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
    var number = publication.attribute(NUMBER);
    var page = publication.attribute(PAGE);
    var document = publication.attribute(DOCUMENT);
    if (number != null) {
      return page == null ? null : series + " " + number + "/" + page;
    }
    if (document == null) {
      return null;
    }
    return language.series(series)
        + " "
        + (INFORMATION.equals(series) ? series + "/" + document : document);
  }

  private static @Nullable Element child(@Nullable Element element, ElementName name) {
    return element == null
        ? null
        : element.children().stream()
            .filter(child -> child.name() == name)
            .findFirst()
            .orElse(null);
  }
}
