// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import org.jmolecules.ddd.annotation.Repository;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * Acts by the words of their title. Search uses the local English index after its first successful
 * build. The closest match comes first. It finds only regulations, directives and decisions. These
 * are the acts whose versions, or whose changes, a reader compares.
 */
@Repository
public interface Searches {
  /**
   * Returns the acts that {@code typed} names as the number of an act, in a citation ({@link
   * Citation#read}, {@link Search#aCitationGoesToOneAct}). The acts with the number as typed come
   * first. In each group, acts whose "No" agrees with the citation come first, then CELEX order.
   * The list is empty if no act has the number. Returns empty if {@code typed} is no citation, or
   * if this search cannot read numbers.
   */
  default Optional<List<Match>> numbered(String typed) {
    return Optional.empty();
  }

  /** Returns the first act that the citation names. */
  default Optional<ActIdentifier> identified(String typed) {
    return numbered(typed).flatMap(acts -> acts.stream().findFirst()).map(Match::id);
  }

  /** Returns a page of the acts that match {@code query}. */
  Found matching(Query query);

  /**
   * What kind of act a search is for, as the link of its filter names it. For example, {@code
   * ?type=regulation}.
   */
  enum Kind {
    ALL("all"),
    REGULATION("regulation"),
    DIRECTIVE("directive"),
    DECISION("decision"),
    AMENDING("amending");

    private final String code;

    Kind(String code) {
      this.code = code;
    }

    public String code() {
      return code;
    }

    /** Returns the kind with this code, or empty if there is no such kind. */
    public static Optional<Kind> of(String code) {
      for (var kind : values()) {
        if (kind.code.equals(code)) {
          return Optional.of(kind);
        }
      }
      return Optional.empty();
    }
  }

  /**
   * A search.
   *
   * @param words the words of the title, as a reader typed them, in lower case. Each word has only
   *     letters and digits.
   * @param kind the kind of act
   * @param offset how many matches come before the page
   * @param typed the trimmed original input, including punctuation
   * @param size the most matches that the page has
   */
  @ValueObject
  record Query(List<String> words, Kind kind, int offset, int size, String typed) {

    public Query(List<String> words, Kind kind, int offset, int size) {
      this(words, kind, offset, size, String.join(" ", words));
    }

    public Query {
      words = List.copyOf(words);
      if (words.isEmpty() || words.stream().anyMatch(w -> !WORD.matcher(w).matches())) {
        throw new IllegalArgumentException("Not a search's words: " + words);
      }
      if (offset < 0 || size < 1) {
        throw new IllegalArgumentException("Not a page: " + offset + ", " + size);
      }
    }

    /** Matches a word of letters and digits, in any script. */
    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}]+");

    /** The most words that a search takes. Words after them are left out. */
    public static final int MOST_WORDS = 10;

    /**
     * Returns the search for the words in {@code text}. What is between the words, such as
     * punctuation or a hyphen, is left out. Returns empty if the text has no words.
     */
    public static Optional<Query> of(String text, Kind kind, int offset, int size) {
      var lower = text.strip().toLowerCase(Locale.ROOT);
      var tokens = WORD.matcher(lower).results().limit(MOST_WORDS).toList();
      if (tokens.isEmpty()) {
        return Optional.empty();
      }
      var words = tokens.stream().map(MatchResult::group).toList();
      return Optional.of(new Query(words, kind, offset, size, text.strip()));
    }
  }

  /**
   * A page of matches.
   *
   * @param acts the acts, the closest match first
   * @param more whether there are more matches after them
   */
  @ValueObject
  record Found(List<Match> acts, boolean more) {
    public Found {
      acts = List.copyOf(acts);
    }
  }

  /**
   * An act matching a search.
   *
   * @param id its CELEX
   * @param eli its ELI, if Cellar has one
   * @param type its resource type, if Cellar has one
   * @param title its English title
   * @param inForce whether it is in force
   * @param amends the acts it amends, or an empty list for an act that amends none
   */
  @ValueObject
  record Match(
      ActIdentifier id,
      @Nullable Eli eli,
      @Nullable ResourceType type,
      String title,
      boolean inForce,
      List<Amends> amends) {
    public Match {
      amends = List.copyOf(amends);
    }

    /**
     * Returns the number of the act as the Official Journal writes it, without "No". For example,
     * 2531/98 for Regulation (EC) No 2531/98 ({@link Search#theNumberAsWritten}). Empty for an act
     * whose number the rule does not give.
     */
    public Optional<String> number() {
      return Search.theNumberAsWritten(id, title).map(WrittenNumber::number);
    }

    /** Returns whether the act is an amending act: it amends one act or more. */
    public boolean amending() {
      return !amends.isEmpty();
    }
  }

  /**
   * An act a match amends.
   *
   * @param id its CELEX
   * @param eli its ELI, if Cellar has one
   */
  @ValueObject
  record Amends(ActIdentifier id, @Nullable Eli eli) {}
}
