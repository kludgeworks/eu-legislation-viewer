// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.RuleBooks;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.TagsView.Tag;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.junit.jupiter.api.Test;

/** Tests what the tags of 2015/1998 in Read say. The versions and dates are Cellar's, recorded. */
class TagsViewTest {
  private static final TheHistory HISTORY = RuleBooks.catalogue(TheHistory.class);
  private static final TheVersions VERSIONS = RuleBooks.catalogue(TheVersions.class);

  static final Act AVSEC = RecordedActs.act(new ActIdentifier("32015R1998"));

  @Test
  void listsEachActUpToTheVersionReadWithWhenItApplies() {
    var reading = AVSEC.timeline().startingOn(LocalDate.of(2026, 10, 1)).orElseThrow();

    var tags = TagsView.of(HISTORY.of(AVSEC, Language.ENG), listed(reading), Citing.plain()).tags();

    assertThat(tags).extracting(Tag::act).doesNotHaveDuplicates().contains("32026R0449");
    var applies =
        tags.stream()
            .filter(tag -> tag.act().equals("32026R0449"))
            .map(Tag::applies)
            .filter(Objects::nonNull)
            .map(Words.in(Locale.UK)::text);
    assertThat(applies)
        .containsExactly(
            "applies from more than one day, first from 22 March 2026 · Article 2 of 2026/449");
  }

  @Test
  void leavesOutTheActsOfLaterVersions() {
    var reading = AVSEC.timeline().startingOn(LocalDate.of(2016, 2, 29)).orElseThrow();

    assertThat(TagsView.of(HISTORY.of(AVSEC, Language.ENG), listed(reading), Citing.plain()).tags())
        .hasSameSizeAs(AVSEC.timeline().versions().get(1).integrates());
  }

  private static List<ActIdentifier> listed(Version reading) {
    return List.copyOf(VERSIONS.listedUpTo(AVSEC, Language.ENG, reading));
  }
}
