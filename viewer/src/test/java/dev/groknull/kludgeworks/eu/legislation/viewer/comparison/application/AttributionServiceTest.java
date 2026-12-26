// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.AdditionalAnswers.delegatesTo;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Histories;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Inclusions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Laws;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.CatalogueApis;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attribution;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparison;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ComparisonServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparisons;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Sibling;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Tag;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.DifferenceId;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Versions;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.WhoMadeIt;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.SequencedMap;
import org.junit.jupiter.api.Test;

/**
 * Tests how {@link AttributionService} finds who made each difference of a comparison of 2015/1998,
 * from 22 March 2026 to 1 October 2026. The comparison, the outlines and the tags are given. The
 * versions, dates and amendments are Cellar's, recorded.
 */
class AttributionServiceTest {
  static final Act AVSEC = RecordedActs.act(new ActIdentifier("32015R1998"));
  static final Inclusions LISTED = Inclusions.listed(AVSEC.timeline());
  static final Version FROM = version("02015R1998-20260322");
  static final Version TO = version("02015R1998-20261001");
  static final TextId EARLIER = new TextId(1);
  static final TextId LATER = new TextId(2);

  /** Point 8.1.2.3(c), which 2026/449 replaced. */
  static final Difference NAMED =
      changed("anx/pnt_8.1.2.3/pnt_c", new Tag("32026R0449", Modification.REPLACED, null));

  /** Point 8.1.2.3(f), whose tag names an act before the two versions. */
  static final Difference UNNAMED =
      changed("anx/pnt_8.1.2.3/pnt_f", new Tag("32023R0566", Modification.REPLACED, null));

  private final Comparisons comparisons = mock();
  private final Histories histories = mock(delegatesTo(CatalogueApis.histories()));
  private final Laws laws = mock(delegatesTo(CatalogueApis.laws()));

  /** The service, with no outline of a text, and no tags. */
  private final AttributionService service =
      new AttributionService(
          comparisons, mock(), mock(), laws, histories, ComparisonServices.get(WhoMadeIt.class));

  @Test
  void namesTheActsOfEachDifferenceAndTheTextWhereAnUnnamedChangeFirstAppears() {
    when(comparisons.between(EARLIER, LATER))
        .thenReturn(
            Optional.of(new Comparison(EARLIER, LATER, List.of(NAMED, UNNAMED), List.of(), null)));
    when(comparisons.appeared(any(), any(), any(), any(), any()))
        .thenReturn(Map.of(DifferenceId.of(UNNAMED), TO));

    var compared = service.of(AVSEC, versions(built()), FROM, TO, null).orElseThrow();

    var named = compared.of(NAMED);
    assertThat(named.made().attribution().acts()).containsExactly(new ActIdentifier("32026R0449"));
    assertThat(named.made().applies()).isNotEmpty();
    assertThat(named.made().appeared()).isNull();
    var unnamed = compared.of(UNNAMED);
    assertThat(unnamed.made().attribution()).isEqualTo(Attribution.NONE);
    var appeared = Objects.requireNonNull(unnamed.made().appeared());
    assertThat(appeared.version()).isEqualTo(TO);
    assertThat(appeared.consolidates()).containsExactlyElementsOf(LISTED.of(TO));
    assertThat(compared.each()).extracting(each -> each.made().notApplying()).containsOnlyNulls();
  }

  @Test
  void asksTheCatalogueOneTimeForTheActsBetweenAndWhenTheChangesApply() {
    when(comparisons.between(EARLIER, LATER))
        .thenReturn(
            Optional.of(new Comparison(EARLIER, LATER, List.of(NAMED, UNNAMED), List.of(), null)));

    assertThat(service.of(AVSEC, versions(built()), FROM, TO, null)).isPresent();
    verify(histories).actsBetween(any(), anyCollection());
    verify(laws).applying(any(), anySet());
  }

  @Test
  void findsWhoMadeEachOfTwoDifferencesAtOneEIdApart() {
    // From 15 November 2015 to 1 January 2026, the later text keeps point 6.1.3, which 2019/103
    // deleted, and has the point 6.1.3 that 2022/1174 inserted.
    var from = version("32015R1998");
    var to = version("02015R1998-20260101");
    var deleted =
        of(
            "anx/pnt_6.1.3",
            Kind.DELETED,
            List.of(new Tag("32019R0103", Modification.DELETED, null)));
    var inserted =
        of(
            "anx/pnt_6.1.3",
            Kind.INSERTED,
            List.of(new Tag("32022R1174", Modification.INSERTED, null)));
    when(comparisons.between(EARLIER, LATER))
        .thenReturn(
            Optional.of(
                new Comparison(EARLIER, LATER, List.of(deleted, inserted), List.of(), null)));

    var compared = service.of(AVSEC, versions(built(from, to)), from, to, null).orElseThrow();

    assertThat(compared.of(deleted).difference()).isSameAs(deleted);
    assertThat(compared.of(deleted).made().attribution().acts())
        .containsExactly(new ActIdentifier("32019R0103"));
    assertThat(compared.of(inserted).difference()).isSameAs(inserted);
    assertThat(compared.of(inserted).made().attribution().acts())
        .containsExactly(new ActIdentifier("32022R1174"));
  }

  @Test
  void findsWhereEachOfTwoUnnamedChangesAtOneEIdFirstAppears() {
    var from = version("32015R1998");
    var to = version("02015R1998-20260101");
    var deleted = of("anx/pnt_6.1.3", Kind.DELETED, List.of());
    var inserted = of("anx/pnt_6.1.3", Kind.INSERTED, List.of());
    var deletedIn = version("02015R1998-20190201");
    var insertedIn = version("02015R1998-20220701");
    when(comparisons.between(EARLIER, LATER))
        .thenReturn(
            Optional.of(
                new Comparison(EARLIER, LATER, List.of(deleted, inserted), List.of(), null)));
    when(comparisons.appeared(any(), any(), any(), any(), any()))
        .thenReturn(
            Map.of(DifferenceId.of(deleted), deletedIn, DifferenceId.of(inserted), insertedIn));

    var compared = service.of(AVSEC, versions(built(from, to)), from, to, null).orElseThrow();

    assertThat(Objects.requireNonNull(compared.of(deleted).made().appeared()).version())
        .isEqualTo(deletedIn);
    assertThat(Objects.requireNonNull(compared.of(inserted).made().appeared()).version())
        .isEqualTo(insertedIn);
  }

  @Test
  void findsNothingWhileATextIsNotBuilt() {
    var waiting = new LinkedHashMap<>(built().texts());
    waiting.put(TO, new Text.Waiting(0));

    assertThat(service.of(AVSEC, versions(preparation(waiting)), FROM, TO, null)).isEmpty();
  }

  /** The versions of 2015/1998 in English, with the texts of {@code preparation}. */
  private static Versions versions(Preparation preparation) {
    return new Versions(Language.ENG, AVSEC.timeline(), preparation, LISTED);
  }

  /** The preparation of 2015/1998 with its texts built: From as text 1, To as text 2. */
  private static Preparation built() {
    return built(FROM, TO);
  }

  /** The preparation of 2015/1998 with its texts built: {@code from} as text 1, {@code to} as 2. */
  private static Preparation built(Version from, Version to) {
    var built = new LinkedHashMap<Version, Text>();
    for (var version : AVSEC.timeline().versions()) {
      built.put(
          version,
          new Text.Ready(
              version.equals(from) ? EARLIER : version.equals(to) ? LATER : new TextId(9)));
    }
    return preparation(built);
  }

  private static Preparation preparation(SequencedMap<Version, Text> texts) {
    return new Preparation(
        AVSEC.id(), Language.ENG, Instant.parse("2026-11-06T08:00:00Z"), null, texts, List.of(), 0);
  }

  private static Difference changed(String eId, Tag tag) {
    return of(eId, Kind.CHANGED, List.of(tag));
  }

  /** A difference at {@code eId}, of {@code kind}, with the tags {@code tags}. */
  private static Difference of(String eId, Kind kind, List<Tag> tags) {
    return new Difference(
        eId,
        kind,
        new Sibling(eId, "point", ""),
        new Element("occurrence", Map.of("eId", eId), List.of(), ""),
        0,
        0,
        Difference.Where.outermost(),
        Difference.Before.nothing(),
        new Difference.Tags(tags, List.of()),
        null,
        List.of());
  }

  private static Version version(String celex) {
    return AVSEC.timeline().versions().stream()
        .filter(v -> v.celex().equals(celex))
        .findFirst()
        .orElseThrow();
  }
}
