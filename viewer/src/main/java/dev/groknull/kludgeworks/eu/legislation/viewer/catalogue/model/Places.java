// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Location.Found;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Place;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextOccurrences;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The metarule of the feature "Places". The answer is the occurrences of a text that a place is:
 * the answer of {@link WhereAPlaceIs.APlaceIsTheOccurrencesItNames}, else of {@link
 * WhereAPlaceIs.APlaceTheTextDoesNotHave}, the nearest occurrence that holds the place. The rules
 * of which occurrences of a text a place is are in {@link WhereAPlaceIs}. The rule of how a page
 * names a place is here.
 *
 * @param walk how far the place goes in the text ({@link WhereAPlaceIs.Walk#of})
 * @param role what the change did there
 * @param deletedByItsAct the eIds of the deleted provisions that the text keeps, and that the act
 *     of the change deleted
 * @param live whether the text has a live provision with an eId
 * @param text the occurrences of the text
 */
public record Places(
    WhereAPlaceIs.Walk walk,
    Amendment.Role role,
    Set<String> deletedByItsAct,
    Predicate<String> live,
    TextOccurrences text)
    implements Rule<Optional<Found>> {

  public Places {
    deletedByItsAct = Set.copyOf(deletedByItsAct);
  }

  @Override
  public Optional<Found> answer() {
    return new WhereAPlaceIs.APlaceIsTheOccurrencesItNames(walk, role, deletedByItsAct, live)
        .answer()
        .or(() -> new WhereAPlaceIs.APlaceTheTextDoesNotHave(walk, text).answer());
  }

  /**
   * A page names a place as EUR-Lex names it: each code in its words in Cellar's table of
   * subdivisions, from the outermost in, and each other word as Cellar writes it. A code without
   * words in {@code labels} keeps its code.
   *
   * @param location the location as Cellar writes it, with the URIs of its codes. For example,
   *     {@code {AN|…/fd_370/AN} {PO|…/fd_370/PO} 1.3.1.1 {PTA|…/fd_370/PTA} (g)}.
   * @param labels the English words of each code of the location, by the URI of its concept, as
   *     Cellar gives them. For example, "point" for {@code …/fd_370/PTA}.
   */
  public record APageNamesAPlaceAsEurLexDoes(String location, Map<String, String> labels)
      implements Rule<Place> {

    /**
     * A code as Cellar writes it in a location, with the URI of its concept in the table of
     * subdivisions. For example, {@code {AR|http://…/fd_370/AR}}.
     */
    private static final Pattern CODE = Pattern.compile("\\{([^|}]*)\\|([^}]*)}");

    public APageNamesAPlaceAsEurLexDoes {
      labels = Map.copyOf(labels);
    }

    @Override
    public Place answer() {
      var words =
          CODE.matcher(location)
              .replaceAll(code ->
                  Matcher.quoteReplacement(labels.getOrDefault(code.group(2), code.group(1))));
      return new Place(words.strip().replaceAll("\\s+", " "));
    }
  }
}
