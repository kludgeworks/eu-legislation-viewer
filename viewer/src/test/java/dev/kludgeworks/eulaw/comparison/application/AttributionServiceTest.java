// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.comparison.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.AdditionalAnswers.delegatesTo;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.kludgeworks.eulaw.catalogue.Act;
import dev.kludgeworks.eulaw.catalogue.ActIdentifier;
import dev.kludgeworks.eulaw.catalogue.Histories;
import dev.kludgeworks.eulaw.catalogue.Inclusions;
import dev.kludgeworks.eulaw.catalogue.Laws;
import dev.kludgeworks.eulaw.catalogue.Preparation;
import dev.kludgeworks.eulaw.catalogue.Text;
import dev.kludgeworks.eulaw.catalogue.Version;
import dev.kludgeworks.eulaw.catalogue.application.CatalogueApis;
import dev.kludgeworks.eulaw.catalogue.infra.RecordedActs;
import dev.kludgeworks.eulaw.comparison.Comparison;
import dev.kludgeworks.eulaw.comparison.ComparisonServices;
import dev.kludgeworks.eulaw.comparison.Comparisons;
import dev.kludgeworks.eulaw.comparison.Difference;
import dev.kludgeworks.eulaw.comparison.Difference.Kind;
import dev.kludgeworks.eulaw.comparison.Difference.Sibling;
import dev.kludgeworks.eulaw.comparison.Difference.Tag;
import dev.kludgeworks.eulaw.comparison.DifferenceId;
import dev.kludgeworks.eulaw.comparison.Versions;
import dev.kludgeworks.eulaw.comparison.attribution.WhoMadeIt;
import dev.kludgeworks.eulaw.content.AttributeValues.OccurrenceKind;
import dev.kludgeworks.eulaw.content.Elements;
import dev.kludgeworks.eulaw.content.Modification;
import dev.kludgeworks.eulaw.content.TextId;
import dev.kludgeworks.eulaw.language.Language;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.SequencedMap;
import org.junit.jupiter.api.Test;

/**
 * Tests what {@code ComparisonsModuleIT} cannot show of {@link AttributionService}: how many times
 * it asks the catalogue, and two unnamed changes at one eId, which no recorded comparison has. The
 * comparison is given. The versions, dates and amendments are Cellar's, recorded.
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
  void asksTheCatalogueOneTimeForTheActsBetweenAndWhenTheChangesApply() {
    when(comparisons.between(EARLIER, LATER))
        .thenReturn(
            Optional.of(new Comparison(EARLIER, LATER, List.of(NAMED, UNNAMED), List.of(), null)));

    assertThat(service.of(AVSEC, versions(built()), FROM, TO, null)).isPresent();
    verify(histories).actsBetween(any(), anyCollection());
    verify(laws).applying(any(), anySet());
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
        AVSEC.id(), Language.ENG, Instant.parse("2026-11-06T08:00:00Z"), null, texts, 0);
  }

  private static Difference changed(String eId, Tag tag) {
    return of(eId, Kind.CHANGED, List.of(tag));
  }

  /** A difference at {@code eId}, of {@code kind}, with the tags {@code tags}. */
  private static Difference of(String eId, Kind kind, List<Tag> tags) {
    return new Difference(
        eId,
        kind,
        new Sibling(eId, OccurrenceKind.POINT, ""),
        Elements.element("occurrence", Map.of("eId", eId), List.of(), ""),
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
