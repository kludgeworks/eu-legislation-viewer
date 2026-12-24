// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Place;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jmolecules.ddd.annotation.ValueObject;

/**
 * The feature "Places". The rules of which occurrences of a text a place is are in {@link
 * WhereAPlaceIs}. The rule of how a page names a place is here.
 */
public final class Places {

  private Places() {}

  /**
   * A page names a place as EUR-Lex names it: each code in its words in Cellar's table of
   * subdivisions, from the outermost in, and each other word as Cellar writes it. A code without
   * words in {@code labels} keeps its code.
   */
  @Kludgement(group = RuleGroup.PLACES, name = "a-page-names-a-place-as-eur-lex-does")
  public static final class APageNamesAPlaceAsEurLexDoes
      implements Rule<APageNamesAPlaceAsEurLexDoes.Facts, Place> {

    /**
     * A code as Cellar writes it in a location, with the URI of its concept in the table of
     * subdivisions. For example, {@code {AR|http://…/fd_370/AR}}.
     */
    private static final Pattern CODE = Pattern.compile("\\{([^|}]*)\\|([^}]*)}");

    /**
     * The facts that the rule reads.
     *
     * @param location the location as Cellar writes it, with the URIs of its codes. For example,
     *     {@code {AN|…/fd_370/AN} {PO|…/fd_370/PO} 1.3.1.1 {PTA|…/fd_370/PTA} (g)}.
     * @param labels the English words of each code of the location, by the URI of its concept, as
     *     Cellar gives them. For example, "point" for {@code …/fd_370/PTA}.
     */
    @ValueObject
    public record Facts(String location, Map<String, String> labels) {
      public Facts {
        labels = Map.copyOf(labels);
      }
    }

    @Override
    public Place answer(Facts facts) {
      var words =
          CODE.matcher(facts.location())
              .replaceAll(code ->
                  Matcher.quoteReplacement(
                      facts.labels().getOrDefault(code.group(2), code.group(1))));
      return new Place(words.strip().replaceAll("\\s+", " "));
    }
  }
}
