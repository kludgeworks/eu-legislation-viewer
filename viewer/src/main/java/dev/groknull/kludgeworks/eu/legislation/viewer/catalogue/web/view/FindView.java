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
 */
public record FindView(String typed, Answer answer) {

  /** The answer to what the reader typed. */
  public sealed interface Answer {}

  /** The reader typed nothing yet: the page has only the field. */
  public record Nothing() implements Answer {}

  /** No act has what the reader typed. */
  public record NotFound() implements Answer {}

  /** The Publications Office did not answer in the time limit. The reader can try again. */
  public record NotAnswered() implements Answer {}

  /**
   * The lookup of the act failed for a reason other than the time limit.
   *
   * @param unavailable true if the Publications Office gave an error: the reader can try again
   *     later. False if its answer was one that the viewer cannot read.
   */
  public record Failed(boolean unavailable) implements Answer {}

  /**
   * The reader typed the CELEX number of a document that is not a regulation, a directive or a
   * decision.
   */
  public record NotCovered(URI eurLex) implements Answer {}

  /**
   * The list of acts has no page with the number that the reader asked for.
   *
   * @param first the address of the first page of the list
   */
  public record NoSuchPage(String first) implements Answer {}

  /**
   * The acts that match what the reader typed, the closest match first.
   *
   * @param next the address of the next page of matches, or null if there is none
   */
  public record Matches(List<Entry> acts, @Nullable String next) implements Answer {
    public Matches {
      acts = List.copyOf(acts);
    }
  }

  /** One act that the viewer has no page for, because the act has no ELI. */
  public record NoPage(Entry act) implements Answer {}

  /**
   * An act in the answer.
   *
   * @param number the number of the act as the Official Journal writes it, without "No". Null for
   *     an act that has no such number.
   * @param page the address of the page of the act after its last amending act, or null if the act
   *     has no ELI
   */
  public record Entry(@Nullable String number, String title, @Nullable String page, URI eurLex) {}

  /** Returns the page with only the field. */
  public static FindView empty() {
    return new FindView("", new Nothing());
  }

  /** Returns the entry of an act that a search found, with its {@code number}. */
  public static Entry entry(Searches.Match match, @Nullable String number, Language language) {
    var eli = match.eli();
    return new Entry(
        number,
        match.title(),
        eli == null ? null : ActAddress.last(eli, language).href(),
        eli == null ? match.id().eurLex(language) : eli.eurLex(language));
  }

  /**
   * Returns the entry of {@code act}, with its {@code number} and its title in {@code language}, or
   * in English if it has none in that language.
   */
  public static Entry entry(Act act, @Nullable String number, Language language) {
    var eli = act.eli();
    return new Entry(
        number,
        act.title(language).or(() -> act.title(Language.ENG)).orElse(""),
        eli == null ? null : ActAddress.last(eli, language).href(),
        act.eurLex(act.id(), language));
  }
}
