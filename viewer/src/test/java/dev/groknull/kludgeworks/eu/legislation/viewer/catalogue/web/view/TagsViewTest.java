// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CatalogueServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.SampleTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.TagsView.Tag;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import org.junit.jupiter.api.Test;

/** Tests what the tags of 2015/1998 in Read say. The versions and dates are Cellar's, recorded. */
class TagsViewTest {
  private static final TheHistory HISTORY = CatalogueServices.get(TheHistory.class);
  private static final TheVersions VERSIONS = CatalogueServices.get(TheVersions.class);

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

  @Test
  void hasAnEntryForAnActThatTheTextTagsBeforeCellarListsIt() {
    // The text of 767/2008 of 29 December 2017 tags 2017/2226. Cellar lists it from 11 June 2019.
    var vis = RecordedActs.act(new ActIdentifier("32008R0767"));
    var reading = vis.timeline().startingOn(LocalDate.of(2017, 12, 29)).orElseThrow();
    var included =
        VERSIONS.includedUpTo(vis, Language.ENG, reading, SampleTexts.of(vis, null)).stream()
            .toList();

    var applies =
        TagsView.of(HISTORY.of(vis, Language.ENG), included, Citing.plain()).tags().stream()
            .filter(tag -> tag.act().equals("32017R2226"))
            .map(Tag::applies)
            .filter(Objects::nonNull)
            .map(Words.in(Locale.UK)::text);
    assertThat(applies)
        .containsExactly(
            "applies from more than one day, first from 29 December 2017 · Article 73 of"
                + " 2017/2226");
  }

  private static List<ActIdentifier> listed(Version reading) {
    return List.copyOf(VERSIONS.includedUpTo(AVSEC, Language.ENG, reading, Map.of()));
  }
}
