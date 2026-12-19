// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * Where in an act an amendment acts, as Cellar codes it in {@code fd_370}. For example:
 *
 * <ul>
 *   <li>{@code AR 89 PA 1 ALN 1} is the first subparagraph of Article 89(1).
 *   <li>{@code AN PO 8.1.2.3 PTA (c)} is point 8.1.2.3(c) of the annex.
 *   <li>{@code AN I SCT I PTA (i)}.
 * </ul>
 *
 * <p>{@link #in} finds the location among the occurrences of a text, {@link TextOccurrences}.
 * {@link Place} names it in words, as EUR-Lex does.
 *
 * <p>A code finer than our occurrences, such as a sentence or an indent of a table, leaves the
 * location at the occurrence that it is in.
 *
 * @param code the location as Cellar writes it, with its codes but without their URIs
 */
@ValueObject
public record Location(String code) {

  /** The eId names for each code, in the order tried. */
  static final Map<String, List<String>> NAMES =
      Map.ofEntries(
          Map.entry("AR", List.of("art")),
          Map.entry("PA", List.of("par")),
          Map.entry("ALN", List.of("sub", "unp")),
          Map.entry("PO", List.of("pnt")),
          Map.entry("PTA", List.of("pnt")),
          Map.entry("PT", List.of("pnt")),
          Map.entry("PTI", List.of("pnt")),
          Map.entry("SCT", List.of("pnt", "sct", "level_SECTION", "level")),
          Map.entry("SECTION", List.of("pnt", "sct", "level_SECTION", "level")),
          Map.entry("SBS", List.of("pnt", "level")),
          Map.entry("PRT", List.of("prt", "level_PART", "level")),
          Map.entry("P", List.of("prt", "level_PART")),
          Map.entry("TIRE", List.of("idt")),
          Map.entry("AN", List.of("anx")),
          Map.entry("TIT", List.of("tis")),
          Map.entry("CHA", List.of("cpt", "chp", "pnt", "level_CHAPTER")),
          Map.entry("APP", List.of("level_ATTACHMENT", "app")));

  /** Codes finer than our occurrences. The location is in the occurrence that contains them. */
  static final Set<String> FINER =
      Set.of("TXT", "TEXT", "FR", "L", "TAB", "TABL", "COL", "FOOTNOTE", "FIGURE");

  /** Matches an authority code as Cellar writes it, for example {@code {AR|http://…/fd_370/AR}}. */
  private static final Pattern CODE = Pattern.compile("\\{([A-Z0-9/-]+)\\|[^}]*}");

  /**
   * Matches an article and a paragraph run together, for example {@code AR 11.5} or {@code AR 1.4}.
   */
  private static final Pattern ARTICLE_PARAGRAPH = Pattern.compile("(\\d+[a-z]*)\\.(\\d+[a-z]*)");

  /**
   * Matches a paragraph without its code, for example the {@code .3} in {@code AR 81 .3}. The
   * suffix {@code BI} means bis, so {@code 5BI} is paragraph 5a.
   */
  private static final Pattern PARAGRAPH = Pattern.compile("\\.(\\d+)(BI)?");

  /** Returns the location in Cellar's annotation, without the URIs of its codes. */
  public static Location parse(String annotation) {
    return new Location(CODE.matcher(annotation).replaceAll("$1").strip());
  }

  /**
   * Returns the occurrences of a text that it is, among {@code eIds} in document order. Returns
   * empty where a code finds no occurrence or several occurrences. A range of points, for example
   * {@code PO 11.3.2-11.3.5}, is each occurrence from the first to the last.
   */
  public Optional<Found> in(List<String> eIds) {
    return in(TextOccurrences.of(eIds));
  }

  /**
   * Returns the occurrences of a text that it is, as {@link #in(List)} does ({@link
   * Places#aPlaceIsTheOccurrencesItNames}). Use this to find many locations in one text: {@code
   * occurrences} are made one time. It does not know the change or the kept deletions of the text:
   * where the text keeps a deleted provision and has a live provision with the same number, use
   * {@link Act#place}.
   */
  public Optional<Found> in(TextOccurrences occurrences) {
    return Places.aPlaceIsTheOccurrencesItNames(
        this, Amendment.Role.OTHER, occurrences, Set.of(), eId -> false);
  }

  /**
   * Returns the occurrences of a text that it is, as {@link #in} does. If the text does not have
   * it, it returns the nearest occurrence that holds it, as within. For example, a point 4.1.3.4
   * that an act inserts is in point 4.1.3 of a text from before the act. Returns empty if the text
   * has no occurrence that holds it, or if a code finds several occurrences.
   */
  public Optional<Found> around(List<String> eIds) {
    return around(TextOccurrences.of(eIds));
  }

  /**
   * Returns the occurrences of a text that it is or that hold it, as {@link #around(List)} does
   * ({@link Places#aPlaceTheTextDoesNotHave}).
   */
  public Optional<Found> around(TextOccurrences occurrences) {
    return in(occurrences).or(() -> Places.aPlaceTheTextDoesNotHave(this, occurrences));
  }

  /**
   * Returns whether it is the title of the act: the code {@code TIT} alone. {@code TIT} with a
   * number is a title of the act's divisions, for example {@code TIT III}. A {@code TIT} after
   * other codes is the title of a provision, for example {@code AR 78 TIT}.
   */
  public boolean isTheTitle() {
    return tokens().equals(List.of("TIT"));
  }

  /**
   * Returns its codes and numbers. Codes that Cellar runs together are split. For example, {@code
   * AR 11.5} becomes {@code AR 11 PA 5}.
   */
  List<String> tokens() {
    var tokens = new ArrayList<String>();
    for (var word : code.replace("\"", "").split("\\s+", -1)) {
      var articleParagraph = ARTICLE_PARAGRAPH.matcher(word);
      var paragraph = PARAGRAPH.matcher(word);
      if (articleParagraph.matches() && !tokens.isEmpty() && tokens.getLast().equals("AR")) {
        tokens.addAll(List.of(articleParagraph.group(1), "PA", articleParagraph.group(2)));
      } else if (paragraph.matches()) {
        tokens.addAll(List.of("PA", paragraph.group(1) + (paragraph.group(2) == null ? "" : "a")));
      } else if (!word.isEmpty()) {
        tokens.add(word);
      }
    }
    return tokens;
  }

  /** Returns whether {@code token}, the token after a code, is the number of the code. */
  static boolean isNumber(@Nullable String token) {
    return token != null && !NAMES.containsKey(token) && !FINER.contains(token);
  }

  /** Returns a number without its brackets. For example, {@code (c)} and {@code C)} become c. */
  static String number(String value) {
    return value.replaceAll("[()]", "");
  }

  /**
   * The occurrences that a location is.
   *
   * @param eIds the occurrence, or for a range each occurrence in it, in document order
   * @param within whether the location is finer than the occurrence that it is in. For example, a
   *     sentence, or a subparagraph that our occurrences do not number.
   * @param keptDeletions the eIds of {@code eIds} where the location is a deleted provision that
   *     the text keeps, and not the live provision with the same eId
   */
  @ValueObject
  public record Found(List<String> eIds, boolean within, Set<String> keptDeletions) {
    public Found {
      eIds = List.copyOf(eIds);
      keptDeletions = Set.copyOf(keptDeletions);
    }

    /** The occurrences that a location is, with no kept deletion among them. */
    public Found(List<String> eIds, boolean within) {
      this(eIds, within, Set.of());
    }

    /**
     * Returns {@link #eIds} without {@link #keptDeletions}: the occurrences where the location is
     * not a kept deletion with the eId of a live provision.
     */
    public List<String> live() {
      return eIds.stream().filter(eId -> !keptDeletions.contains(eId)).toList();
    }
  }

  /** {@inheritDoc} It is the location as Cellar writes it, without the URIs of its codes. */
  @Override
  public String toString() {
    return code;
  }
}
