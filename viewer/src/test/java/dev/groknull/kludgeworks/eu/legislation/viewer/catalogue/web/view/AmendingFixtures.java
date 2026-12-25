// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CatalogueServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.AmendingComponents;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * The fixtures of the components of the page of one amending act. Most of them are a real amending
 * act on a real day, from the recorded answers of Cellar ({@link RecordedActs}). Thus a fixture
 * shows what a reader sees. Today is 1 June 2026 for each of them.
 */
final class AmendingFixtures {
  private static final LocalDate TODAY = LocalDate.of(2026, 6, 1);
  private static final TheHistory HISTORY = CatalogueServices.get(TheHistory.class);

  private AmendingFixtures() {}

  /** Returns the fixtures. */
  static List<Fixture> all() {
    var phased = page("32018R1862", "32022R1190", LocalDate.of(2022, 8, 1));
    var setBy = page("32015R1998", "32019R0413", LocalDate.of(2021, 6, 1));
    var applies = page("32015R1998", "32017R0815", LocalDate.of(2026, 6, 1));
    var fixtures = new ArrayList<Fixture>();
    fixtures.add(status("An amending act that applied in part", phased));
    fixtures.add(status("An amending act with a link to the article that sets its day", setBy));
    fixtures.add(status("An amending act that applies", applies));
    var groups = phased.groups();
    fixtures.add(
        new Fixture(
            "catalogue",
            "changeGroups",
            "Groups, one that did not apply yet",
            Map.of("groups", groups),
            words -> AmendingComponents.changeGroups(words, groups)));
    for (var sequence : phased.sequences()) {
      fixtures.add(
          sequence(
              sequence.tone() == null
                  ? "A sequence that applied"
                  : "A sequence that did not apply yet",
              sequence,
              false));
    }
    fixtures.add(sequence("A sequence with no statement", setBy.sequences().getFirst(), false));
    fixtures.add(
        sequence(
            "A sequence whose changes have their wording to load",
            new AmendingPage.Sequence(
                Message.of("change.unknown.day"),
                Tone.UNKNOWN,
                List.of(
                    change("Article 3, point 8", Amendment.Role.REPLACEMENT, "/compare/place"),
                    change("Article 20(1)", Amendment.Role.DELETION, "/compare/place"),
                    change("Article 79(7)", Amendment.Role.ADDITION, null))),
            false));
    return fixtures;
  }

  private static AmendingPage page(String act, String amending, LocalDate day) {
    var of = RecordedActs.act(new ActIdentifier(act));
    var id = new ActIdentifier(amending);
    return AmendingPage.of(
        HISTORY.amendingHistory(of, id, Language.ENG, day, TODAY, Map.of()),
        null,
        Citing.title(of, id, Language.ENG),
        Citing.cite(of),
        Citing.plain());
  }

  private static Fixture status(String name, AmendingPage page) {
    var input = new HashMap<String, @Nullable Object>();
    input.put("day", page.day());
    input.put("state", page.state());
    input.put("clause", page.clause());
    return new Fixture(
        "catalogue",
        "amendingStatus",
        name,
        input,
        words -> AmendingComponents.amendingStatus(words, page.day(), page.state(), page.clause()));
  }

  private static Fixture sequence(String name, AmendingPage.Sequence sequence, boolean open) {
    return new Fixture(
        "catalogue",
        "changeSequence",
        name,
        Map.of("sequence", sequence, "open", open),
        words -> AmendingComponents.changeSequence(words, sequence, open));
  }

  private static AmendingPage.Change change(
      String place, Amendment.Role role, @Nullable String wording) {
    return new AmendingPage.Change(
        place,
        Message.of("amending.made").with("role", role),
        "at-" + place.replace(' ', '_'),
        wording);
  }
}
