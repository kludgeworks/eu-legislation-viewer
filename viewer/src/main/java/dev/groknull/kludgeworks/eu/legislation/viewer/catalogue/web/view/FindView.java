// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActAddress;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Searches;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.net.URI;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * What the page Find shows: the field, with what the reader typed, and the answer to it.
 *
 * @param typed what the reader typed, kept in the field. Empty before the reader types.
 * @param answer the answer, below the field
 */
public record FindView(String typed, Answer answer) {

  /** The answer to what the reader typed. */
  public sealed interface Answer {}

  /** The reader typed nothing yet: the page has only the field. */
  public record Nothing() implements Answer {}

  /** No act has what the reader typed. */
  public record NotFound() implements Answer {}

  /** The Publications Office did not answer in time. The reader can try again. */
  public record NotAnswered() implements Answer {}

  /**
   * The acts that match what the reader typed, the closest match first.
   *
   * @param acts the acts of this page of matches
   * @param next the address of the next page of matches, or null if there is none
   */
  public record Matches(List<Entry> acts, @Nullable String next) implements Answer {
    public Matches {
      acts = List.copyOf(acts);
    }
  }

  /**
   * One act that the viewer has no page for yet, because the act has no ELI.
   *
   * @param act the act
   */
  public record NoPage(Entry act) implements Answer {}

  /**
   * An act in the answer.
   *
   * @param number the number of the act, for example {@code 2015/1998}. Null for an act that has no
   *     number, such as an agreement: its CELEX number is an identifier of the data, which a page
   *     does not show.
   * @param title the full title of the act, as the Official Journal gives it
   * @param page the address of the page of the act after its last amending act, or null if the
   *     viewer has no page for the act yet
   * @param eurLex the address of the act on EUR-Lex
   */
  public record Entry(@Nullable String number, String title, @Nullable String page, URI eurLex) {}

  /** Returns the page with only the field. */
  public static FindView empty() {
    return new FindView("", new Nothing());
  }

  /**
   * Returns the entry of an act that a search found, in {@code language}. The page of an act with
   * no ELI is null.
   */
  public static Entry entry(Searches.Match match, Language language) {
    var eli = match.eli();
    return new Entry(
        match.id().number().orElse(null),
        match.title(),
        eli == null ? null : ActAddress.last(eli, language).href(),
        eli == null ? match.id().eurLex(language) : eli.eurLex(language));
  }

  /**
   * Returns the entry of {@code act}, with its title in {@code language}, or in English if it has
   * none in that language, or empty if Cellar has neither. The page of an act with no ELI is null.
   */
  public static Entry entry(Act act, Language language) {
    var title = act.title(language).or(() -> act.title(Language.ENG)).orElse("");
    var eli = act.eli();
    return new Entry(
        act.id().number().isPresent() ? act.cited(act.id()) : null,
        title,
        eli == null ? null : ActAddress.last(eli, language).href(),
        act.eurLex(act.id(), language));
  }
}
