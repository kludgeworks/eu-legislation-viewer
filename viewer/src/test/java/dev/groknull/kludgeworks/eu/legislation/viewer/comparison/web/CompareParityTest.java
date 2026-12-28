// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amended;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CitedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ComparedDays;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Histories;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Inclusions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Publication;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.CatalogueApis;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Applicability;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attributed;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attributions;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparison;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ComparisonServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Sibling;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Tag;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.MadeBy;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.Asking;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.TheChangesOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.WhoMadeIt;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.ApiComparisonController.ActModel;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.ApiComparisonController.AppliesModel;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.ApiComparisonController.ComparisonModel;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.ApiComparisonController.CorrectsModel;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.ApiComparisonController.DifferenceSummary;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.ApiComparisonController.StartModel;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outline;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Tagging;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/**
 * Tests that the API gives each fact that the Compare page shows. The page reads these facts from
 * the domain: who made each difference and from when each change applies ({@link Attributed}), the
 * amending acts between the two texts ({@link ComparedDays}), and the one act that made every
 * difference ({@link Summary}). The test makes the answer of the API from the same facts, and looks
 * for each fact in it.
 *
 * <p>The act is 2015/1998, as Cellar's recorded answers make it. For each two versions in sequence,
 * the differences are one for each act between them, with the tag of that act, and one with no tag.
 * The rules of the domain find who made each.
 */
class CompareParityTest {
  private static final Histories HISTORIES = CatalogueApis.histories();
  private static final WhoMadeIt WHO = ComparisonServices.get(WhoMadeIt.class);
  private static final TheChangesOfAnAct CHANGES = ComparisonServices.get(TheChangesOfAnAct.class);

  private static final Act AVSEC = RecordedActs.act(new ActIdentifier("32015R1998"));
  private static final Inclusions LISTED = Inclusions.listed(AVSEC.timeline());
  private static final CitedActs CITATIONS =
      HISTORIES.cited(AVSEC, Language.ENG, LISTED.through(AVSEC.timeline().latest()));
  private static final Amended NONE =
      HISTORIES.amended(
          AVSEC,
          AVSEC.timeline().versions().getFirst(),
          AVSEC.timeline().versions().getFirst(),
          TextTags.of(Outline.empty(), Tagging.none()),
          TextTags.of(Outline.empty(), Tagging.none()),
          Language.ENG);

  /** A difference of a comparison of two versions in sequence, with who made it. */
  record Made(Version from, Version to, Attributed attributed) {}

  private static final List<Made> MADE = made();

  @Test
  void theDifferencesHaveEachKindOfFact() {
    var attributed = MADE.stream().map(Made::attributed).toList();

    assertThat(attributed).anyMatch(each -> !each.made().attribution().steps().isEmpty());
    assertThat(attributed).anyMatch(each -> !each.made().attribution().candidates().isEmpty());
    assertThat(attributed).anyMatch(each -> each.made().attribution().unattributed());
    assertThat(attributed).anyMatch(each -> each.made().appeared() != null);
    assertThat(attributed).anyMatch(each -> each.made().notApplying() != null);
    var applies = attributed.stream().flatMap(each -> each.made().applies().stream()).toList();
    assertThat(applies).hasAtLeastOneElementOfType(Applicability.Corrects.class);
    var applying =
        applies.stream()
            .filter(Applicability.Applies.class::isInstance)
            .map(Applicability.Applies.class::cast)
            .toList();
    assertThat(applying).anyMatch(each -> each.applying() instanceof Applying.From);
    assertThat(applying).anyMatch(each -> each.applying() instanceof Applying.FromMoreThanOneDay);
    assertThat(applying).anyMatch(each -> !each.clause().isEmpty());
  }

  @Test
  void theApiGivesWhoMadeEachDifference() {
    for (var made : MADE) {
      var attribution = made.attributed().made().attribution();
      var given = model(made).madeBy();

      assertThat(given.acts()).as("%s", made).isEqualTo(acts(attribution.acts()));
      assertThat(given.candidates()).as("%s", made).isEqualTo(acts(attribution.candidates()));
      assertThat(given.steps()).as("%s", made).hasSameSizeAs(attribution.steps());
      for (var i = 0; i < attribution.steps().size(); i++) {
        var step = attribution.steps().get(i);
        var said = given.steps().get(i);
        assertThat(said.text()).isEqualTo(step.version().date());
        assertThat(said.acts()).containsExactlyElementsOf(celex(step.acts()));
        assertThat(said.modification()).isEqualTo(step.modification().word());
        assertThat(said.forPart()).containsExactlyInAnyOrderElementsOf(celex(step.forPart()));
      }
      assertThat(given.modification())
          .as("%s", made)
          .isEqualTo(
              attribution.acts().isEmpty()
                  ? WHO.modificationWithoutAnAct(made.attributed().difference().kind()).word()
                  : null);
    }
  }

  @Test
  void theApiGivesFromWhenTheChangeOfEachActApplies() {
    for (var made : MADE) {
      var applies = made.attributed().made().applies();
      var given = model(made).applies();

      assertThat(given).as("%s", made).hasSameSizeAs(applies);
      for (var i = 0; i < applies.size(); i++) {
        switch (applies.get(i)) {
          case Applicability.Corrects corrects ->
              assertThat(given.get(i))
                  .isEqualTo(
                      new CorrectsModel(
                          "corrects",
                          corrects.act().celex(),
                          corrects.corrected().celex(),
                          corrects.from(),
                          corrects.firstIn()));
          case Applicability.Applies each -> {
            var said = (AppliesModel) given.get(i);
            assertThat(said.kind()).isEqualTo("applies");
            assertThat(said.act()).isEqualTo(each.act().celex());
            assertThat(said.clause())
                .containsExactlyElementsOf(
                    each.clause().stream().map(ActDate.Provision::cited).toList());
            assertThat(said.amendedBy()).containsExactlyElementsOf(celex(each.amendedBy()));
            assertThat(said.setBy()).containsExactlyElementsOf(celex(each.setBy()));
            switch (each.applying()) {
              case Applying.From from -> {
                assertThat(said.when()).isEqualTo("from");
                assertThat(said.day()).isEqualTo(from.day());
                assertThat(said.entryIntoForce()).isEqualTo(from.entryIntoForce());
                assertThat(said.source()).isEqualTo(source(from.dates(), from.day()));
              }
              case Applying.FromMoreThanOneDay parts -> {
                assertThat(said.when()).isEqualTo("fromMoreThanOneDay");
                assertThat(said.day()).isEqualTo(parts.first());
                assertThat(said.source()).isEqualTo(source(parts.dates(), parts.first()));
                assertThat(said.starts())
                    .containsExactlyElementsOf(
                        parts.starts().stream()
                            .map(start ->
                                new StartModel(
                                    start.day(),
                                    start.entryIntoForce(),
                                    start.forPart(),
                                    source(parts.dates(), start.day())))
                            .toList());
              }
              case Applying.SetBy _ -> {
                assertThat(said.when()).isEqualTo("setBy");
                assertThat(said.day()).isNull();
                assertThat(said.source()).isNull();
              }
              case Applying.InForce inForce -> {
                assertThat(said.when()).isEqualTo("inForce");
                assertThat(said.day()).isEqualTo(inForce.day());
                assertThat(said.source()).isEqualTo(source(inForce.dates(), inForce.day()));
              }
            }
          }
        }
      }
    }
  }

  /** Returns the source of {@code day} as the API names it, or null if no date has the day. */
  private static @Nullable String source(List<ActDate> dates, LocalDate day) {
    return ActDate.Source.on(dates, day)
        .map(source -> source.name().toLowerCase(Locale.ROOT))
        .orElse(null);
  }

  @Test
  void theApiGivesTheTextWhereAnUnnamedChangeAppearsAndTheChangeThatDoesNotApplyYet() {
    for (var made : MADE) {
      var appeared = made.attributed().made().appeared();
      var notApplying = made.attributed().made().notApplying();
      var given = model(made);

      if (appeared == null) {
        assertThat(given.appeared()).isNull();
      } else {
        assertThat(given.appeared()).isNotNull();
        assertThat(given.appeared().text()).isEqualTo(appeared.version().date());
        assertThat(given.appeared().consolidates())
            .containsExactlyElementsOf(acts(appeared.consolidates()));
      }
      if (notApplying == null) {
        assertThat(given.notApplying()).isNull();
      } else {
        assertThat(given.notApplying()).isNotNull();
        assertThat(given.notApplying().act())
            .isEqualTo(ActModel.of(AVSEC, notApplying.act(), CITATIONS));
        assertThat(given.notApplying().day()).isEqualTo(notApplying.day());
      }
    }
  }

  @Test
  void theApiGivesTheAmendingActsBetweenTheTextsAndTheOneActThatMadeEveryDifference() {
    var versions = Asking.versions(AVSEC);
    var overTime = HISTORIES.overTime(AVSEC, Language.ENG);
    var named = 0;
    for (var i = 1; i < versions.size(); i++) {
      var from = versions.get(i - 1);
      var to = versions.get(i);
      var each =
          MADE.stream()
              .filter(made -> made.from().equals(from) && made.to().equals(to))
              .map(Made::attributed)
              .filter(attributed -> !attributed.made().attribution().acts().isEmpty())
              .toList();
      var between = HISTORIES.compared(overTime, from, to, null, to.date(), Map.of()).acts();
      var address =
          new ApiComparisonAddress(
              AVSEC.id(), from.date(), to.date(), Language.ENG, null, to.date().plusDays(1));

      var summary = CHANGES.summary(each);
      var given =
          ComparisonModel.of(
              address,
              CHANGES.ends(
                  AVSEC,
                  Language.ENG,
                  HISTORIES
                      .versions(AVSEC, Language.ENG, from.date(), to.date(), null, Map.of())
                      .orElseThrow(),
                  new Preparation(
                      AVSEC.id(),
                      Language.ENG,
                      Instant.parse("2026-11-06T08:00:00Z"),
                      null,
                      new LinkedHashMap<>(),
                      List.of(),
                      0),
                  null),
              new Attributions.Compared(
                  new Comparison(new TextId(1), new TextId(2), List.of(), List.of(), null),
                  new TextId(2),
                  Outline.empty(),
                  Outline.empty(),
                  NONE,
                  each),
              between,
              CITATIONS,
              summary);

      assertThat(given.fromDay()).isEqualTo(from.date());
      assertThat(given.toDay()).isEqualTo(to.date().plusDays(1));
      assertThat(given.amendingActs())
          .as("%s to %s", from.date(), to.date())
          .isEqualTo(acts(between));
      var by = summary.by();
      assertThat(given.madeBy()).isEqualTo(by == null ? null : by.celex());
      named += by == null ? 0 : 1;
    }
    assertThat(named).isPositive();
  }

  @Test
  void theApiGivesPerCellTableAttributionsMatchingTheAttributedDifference() {
    var versions = Asking.versions(AVSEC);
    var from = versions.getFirst();
    var to = versions.get(1);
    var act = Asking.between(LISTED, from, to).getFirst();
    var tableDiff =
        new Difference(
            "anx_I",
            Kind.CHANGED,
            new Sibling("anx_I", "annex", ""),
            new Element("occurrence", Map.of("eId", "anx_I"), List.of(), ""),
            0,
            0,
            Difference.Where.outermost(),
            Difference.Before.nothing(),
            Difference.Tags.none(),
            null,
            List.of(
                new Difference.Table(
                    new Difference.Index(0, 0, -1),
                    List.of(),
                    List.of(
                        new Difference.TableRow(
                            new Difference.Index(2, 2, -1),
                            Kind.CHANGED,
                            List.of(),
                            List.of(),
                            List.of(
                                new Difference.TableCell(
                                    new Difference.Index(1, 1, -1),
                                    Kind.CHANGED,
                                    Difference.CellChange.VALUE,
                                    "Ethephon",
                                    List.of(new Tag(act.celex(), Modification.REPLACED, null)),
                                    List.of())))))));
    var attributed =
        Asking.attributed(WHO, AVSEC, LISTED, from, to, tableDiff, List.of(), List.of());
    var given =
        DifferenceSummary.of(
            AVSEC, attributed, WHO.amendmentsAroundAndIn(NONE, tableDiff), CITATIONS);

    assertThat(given.cells()).hasSameSizeAs(attributed.cells());
    var cell = given.cells().getFirst();
    var expected = attributed.cells().getFirst();
    assertThat(cell.rowId()).isEqualTo(expected.rowId());
    assertThat(cell.cellId()).isEqualTo(expected.cellId()).isEqualTo("t0-r2-c1");
    assertThat(cell.column()).isEqualTo("Ethephon");
    assertThat(cell.change()).isEqualTo("value");
    assertThat(cell.madeBy().acts()).containsExactly(ActModel.of(AVSEC, act, CITATIONS));
    var wholeCell =
        new Attributed.CellAttribution(
            expected.rowId(),
            expected.cellId(),
            expected.column(),
            Difference.CellChange.CELL,
            expected.kind(),
            expected.made());
    assertThat(
            ApiComparisonController.CellAttributionModel.of(AVSEC, wholeCell, CITATIONS).change())
        .isEqualTo("cell");
  }

  @Test
  void saysWhatHappenedToARowThatNoActIsNamedFor() {
    var row =
        new Attributed.CellAttribution(
            "t0-r3",
            "t0-r3",
            null,
            Difference.CellChange.WHOLE_ROW,
            Kind.INSERTED,
            Attributed.Made.by(new MadeBy.NotSaid(Modification.INSERTED)));

    var given = ApiComparisonController.CellAttributionModel.of(AVSEC, row, CITATIONS);

    assertThat(given.change()).isEqualTo("wholeRow");
    assertThat(given.madeBy().acts()).isEmpty();
    assertThat(given.madeBy().modification()).isEqualTo("inserted");
  }

  private static DifferenceSummary model(Made made) {
    var attributed = made.attributed();
    return DifferenceSummary.of(
        AVSEC, attributed, WHO.amendmentsAroundAndIn(NONE, attributed.difference()), CITATIONS);
  }

  /** Returns the acts as the API names them, with what the page says of each. */
  private static List<ActModel> acts(List<ActIdentifier> acts) {
    return acts.stream()
        .map(each ->
            new ActModel(
                each.celex(),
                CITATIONS.cite(each),
                AVSEC
                    .publication(each)
                    .map(Publication::journal)
                    .map(Publication.Journal::reference)
                    .orElse(null)))
        .toList();
  }

  private static List<String> celex(Collection<ActIdentifier> acts) {
    return acts.stream().map(ActIdentifier::celex).toList();
  }

  /**
   * Returns the differences of each two versions in sequence, with who made each. A difference with
   * no known act names the text where it first appears. The first difference of each two versions
   * has a change that does not apply on the day after the later version starts.
   */
  private static List<Made> made() {
    var versions = Asking.versions(AVSEC);
    var made = new ArrayList<Made>();
    for (var i = 1; i < versions.size(); i++) {
      var from = versions.get(i - 1);
      var to = versions.get(i);
      var between = Asking.between(LISTED, from, to);
      var first = true;
      for (var act : between) {
        var attributed =
            Asking.attributed(
                WHO,
                AVSEC,
                LISTED,
                from,
                to,
                changed("art_" + made.size(), new Tag(act.celex(), Modification.REPLACED, null)),
                List.of(),
                List.of());
        made.add(
            new Made(
                from,
                to,
                first ? attributed.notApplyingYet(act, to.date().plusDays(1)) : attributed));
        first = false;
      }
      var untagged =
          Asking.attributed(
              WHO, AVSEC, LISTED, from, to, changed("art_" + made.size()), List.of(), List.of());
      made.add(new Made(from, to, WHO.appearedIn(untagged, to, LISTED)));
    }
    return List.copyOf(made);
  }

  private static Difference changed(String eId, Tag... tags) {
    return new Difference(
        eId,
        Kind.CHANGED,
        new Sibling(eId, "article", ""),
        new Element("occurrence", Map.of("eId", eId), List.of(), ""),
        0,
        0,
        Difference.Where.outermost(),
        Difference.Before.nothing(),
        new Difference.Tags(List.of(tags), List.of()),
        null,
        List.of());
  }
}
