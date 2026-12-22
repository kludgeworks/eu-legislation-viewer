// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Eli;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ResourceType;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Searches;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.HomeComponents;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import java.util.List;
import java.util.Map;

/**
 * The fixtures of the components of the home page and of the lookup of an act. The acts of the
 * results are real acts, with their titles as Cellar has them.
 */
final class HomeFixtures {
  private static final ActIdentifier AVSEC = new ActIdentifier("32015R1998");
  private static final Searches.Match ACT =
      new Searches.Match(
          AVSEC,
          new Eli("reg_impl/2015/1998"),
          new ResourceType("REG_IMPL"),
          "Commission Implementing Regulation (EU) 2015/1998 of 5 November 2015 laying down"
              + " detailed measures for the implementation of the common basic standards on"
              + " aviation security (Text with EEA relevance)",
          true,
          List.of());
  private static final Searches.Match AMENDING =
      new Searches.Match(
          new ActIdentifier("32026R0449"),
          new Eli("reg_impl/2026/449"),
          new ResourceType("REG_IMPL"),
          "Commission Implementing Regulation (EU) 2026/449 of 27 February 2026 amending"
              + " Implementing Regulation (EU) 2015/1998 as regards certain detailed measures for"
              + " the implementation of the common basic standards on aviation security",
          true,
          List.of(new Searches.Amends(AVSEC, new Eli("reg_impl/2015/1998"))));
  private static final Searches.Match NO_ELI =
      new Searches.Match(
          new ActIdentifier("31991D0396"),
          null,
          null,
          "91/396/EEC: Council Decision of 29 July 1991 on the introduction of a single European"
              + " emergency call number",
          false,
          List.of());

  private HomeFixtures() {}

  /** Returns the fixtures. */
  static List<Fixture> all() {
    var examples = HomePage.empty().examples();
    var line = ActLookupPage.looking("reg/2005/396");
    return List.of(
        findAct("The box before a search", "", examples),
        findAct("The box with what the reader typed", "aviation security", examples),
        new Fixture(
            "catalogue",
            "looking",
            "The viewer looks an act up",
            Map.of("line", line),
            words -> HomeComponents.looking(words, line)),
        results(
            "Results: an act, an amending act and an act without an ELI",
            1,
            new Searches.Found(List.of(ACT, AMENDING, NO_ELI), true)),
        results("The second page of the results", 2, new Searches.Found(List.of(ACT), false)),
        results("No act of the kind", 1, new Searches.Found(List.of(), false)),
        results("A page after the last act", 2, new Searches.Found(List.of(), false)));
  }

  private static Fixture findAct(String name, String typed, Message examples) {
    return new Fixture(
        "catalogue",
        "findAct",
        name,
        Map.of("typed", typed, "examples", examples),
        words -> HomeComponents.findAct(words, typed, examples));
  }

  private static Fixture results(String name, int page, Searches.Found found) {
    var results =
        (HomePage.Results)
            HomePage.found(
                "aviation security", Searches.Kind.REGULATION, page, 20, found, Citing.number());
    return new Fixture(
        "catalogue",
        "searchResults",
        name,
        Map.of("results", results),
        words -> HomeComponents.searchResults(words, results));
  }
}
