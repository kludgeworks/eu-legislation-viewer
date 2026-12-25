// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.RuleBooks;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ChangesNotApplyingYet;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CitedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Inclusions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Laws;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.SampleTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Timeline;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.CatalogueApis;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Sibling;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Table;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Tag;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.Asking;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.WhoMadeIt;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/**
 * Tests who made a difference in 2015/1998, and from when each change applies ({@link
 * WhoMadeIt#attributed}). There are two sources. The first is the tags that the converter keeps on
 * the occurrences of the consolidations of 2015/1998. The second is Cellar's amendments of those
 * occurrences. The versions, dates and amendments are Cellar's, recorded.
 */
class AttributedTest {
  static final Act AVSEC = RecordedActs.act(new ActIdentifier("32015R1998"));
  private static final CitedActs CITATIONS =
      CatalogueApis.histories().cited(AVSEC, Language.ENG, List.of());
  private static final WhoMadeIt WHO = RuleBooks.comparison(WhoMadeIt.class);
  private static final Laws LAW = CatalogueApis.laws();
  static final Inclusions LISTED = Inclusions.listed(AVSEC.timeline());

  @Test
  void namesTheActBetweenTheVersionsAndThePartsItAppliesInWhereCellarDoesntSayWhich() {
    var c =
        changed(
            "anx/pnt_8.1.2.3/pnt_c",
            List.of(new Tag("32026R0449", Modification.REPLACED, null)),
            List.of());

    var attributed = of("02015R1998-20260322", "02015R1998-20261001", c, List.of());

    assertThat(steps(attributed)).containsExactly("replaced 2026/449");
    assertThat(applying(attributed.made().applies().getFirst()))
        .isInstanceOf(Applying.FromMoreThanOneDay.class);
  }

  @Test
  void namesAnActThatTheTextTagsFirstThoughCellarDoesNotListIt() {
    // As 767/2008 of 29 December 2017, which tags 2017/2226 before Cellar lists it.
    var tagged = new ActIdentifier("32017R2226");
    var c =
        changed(
            "anx/pnt_8.1.2.3/pnt_c",
            List.of(new Tag(tagged.celex(), Modification.REPLACED, null)),
            List.of());
    var from = version("02015R1998-20260322");
    var to = version("02015R1998-20261001");

    var listed = Asking.attributed(WHO, AVSEC, LISTED, from, to, c, List.of(), List.of());
    var included =
        Asking.attributed(
            WHO,
            AVSEC,
            new Inclusions(
                AVSEC.timeline(),
                Map.of(to, Stream.concat(to.integrates().stream(), Stream.of(tagged)).toList())),
            from,
            to,
            c,
            List.of(),
            List.of());

    assertThat(listed.made().attribution().acts()).doesNotContain(tagged);
    assertThat(included.made().attribution().acts()).containsExactly(tagged);
  }

  @Test
  void namesAnActThatAnEarlierVersionIncludedByItsNewTagWhereAPartOfItAppliesInTheStep() {
    // As 2024/1619 on 2013/36 on 11 January 2026, for which Cellar lists no act. Here 2026/449 on
    // 2015/1998: included from 22 March 2026, and a part from 1 October 2026. Cellar's listing of
    // it in October is taken away.
    var amending = new ActIdentifier("32026R0449");
    var from = version("02015R1998-20260322");
    var listed = version("02015R1998-20261001");
    var to =
        new Version(
            listed.kind(),
            listed.date(),
            listed.celex(),
            listed.interim(),
            List.of(),
            listed.languages(),
            listed.formex());
    var versions = new ArrayList<>(AVSEC.timeline().versions());
    versions.set(versions.indexOf(listed), to);
    var included = Inclusions.listed(new Timeline(versions));
    var newTag =
        changed(
            "anx/pnt_8.1.2.3/pnt_c",
            List.of(new Tag(amending.celex(), Modification.REPLACED, null)),
            List.of());
    var noPart =
        changed(
            "anx/pnt_8.1.2.3/pnt_c",
            List.of(new Tag("32019R0103", Modification.REPLACED, null)),
            List.of());

    var named = Asking.attributed(WHO, AVSEC, included, from, to, newTag, List.of(), List.of());

    assertThat(steps(named)).containsExactly("replaced 2026/449");
    assertThat(named.made().applies().getFirst().toString()).contains("2026-10-01");
    // No part of 2019/103 applies in the step: its tag is old, not new.
    assertThat(
            Asking.attributed(WHO, AVSEC, included, from, to, noPart, List.of(), List.of())
                .made()
                .attribution()
                .acts())
        .isEmpty();
  }

  @Test
  void datesACorrectionFromTheStartOfTheActItCorrectsAndTheVersionThatFirstHasIt() {
    var c =
        changed(
            "anx/pnt_11.3.2",
            List.of(new Tag("32019R0103R(01)", Modification.CORRECTED, null)),
            List.of());

    var attributed = of("02015R1998-20210701", "02015R1998-20211231", c, List.of());

    assertThat(steps(attributed)).containsExactly("corrected Corrigendum 1 to 2019/103");
    assertThat(attributed.made().applies())
        .containsExactly(
            new Applicability.Corrects(
                new ActIdentifier("32019R0103R(01)"),
                new ActIdentifier("32019R0103"),
                LocalDate.of(2021, 12, 31),
                LocalDate.of(2021, 12, 31)));
  }

  @Test
  void datesAChangeFromTheOneOfItsActsDatesCellarHasForTheOccurrence() {
    var c =
        changed(
            "anx/pnt_8.1.2.3/pnt_c",
            List.of(new Tag("32026R0449", Modification.REPLACED, null)),
            List.of());

    var attributed =
        of(
            "02015R1998-20260322",
            "02015R1998-20261001",
            c,
            amendments("32026R0449", "AN PO 8.1.2.3 PTA (c)"));

    assertThat(applying(attributed.made().applies().getFirst()))
        .isInstanceOfSatisfying(
            Applying.From.class,
            from -> assertThat(from.day()).isEqualTo(LocalDate.of(2026, 10, 1)));
  }

  @Test
  void takesNoDayFromCellarThatTheEarlierVersionWithoutTheChangeIsAlreadyFrom() {
    var point =
        changed(
            "anx/pnt_11.3.2",
            List.of(new Tag("32019R0103", Modification.REPLACED, null)),
            List.of());

    var attributed =
        of(
            "02015R1998-20210701",
            "02015R1998-20211231",
            point,
            // Cellar has 1 February 2019 for this amendment. The version of 1 July 2021 is
            // already after that date.
            amendments("32019R0103", "AN PO 11.3.2"));

    assertThat(applying(attributed.made().applies().getFirst()))
        .isInstanceOf(Applying.FromMoreThanOneDay.class);
  }

  @Test
  void chainsTheActsThatChangedAnOccurrenceInTheOrderTheVersionsIntegrateThem() {
    var inserted = inserted("anx/pnt_12.14.1", new Tag("32023R0566", Modification.REPLACED, null));

    var attributed =
        of(
            "02015R1998-20160229",
            "02015R1998-20261001",
            inserted,
            // The amendments are at point 12.14. legal-text keeps the points numbered under
            // 12.14 beside it.
            amendmentsAt("AN PO 12.14", "AN CHA 12.14"));

    // The tag names only the last act that changed the occurrence.
    assertThat(steps(attributed)).containsExactly("inserted 2019/103", "replaced 2023/566");
    assertThat(attributed.made().applies()).hasSize(2);
  }

  @Test
  void saysAnOccurrenceStillThereWasAmendedWhereWordsWereDeletedFromIt() {
    var indent =
        inserted(
            "anx/level_ATTACHMENT-3-B/level_1/idt_9",
            new Tag("32019R0413", Modification.INSERTED, "anx/level_ATTACHMENT-3-B"));

    var attributed =
        of(
            "02015R1998-20160229",
            "02015R1998-20261001",
            indent,
            // 2022/421 and 2025/920 changed words of appendix 3-B. The indent is in that
            // appendix.
            amendmentsAt("AN CHA 3 APP 3-B TXT"));

    assertThat(steps(attributed))
        .containsExactly("inserted 2019/413", "amended 2022/421", "amended 2025/920");
  }

  @Test
  void namesTheActCellarSaysDeletedAnOccurrenceWhichLeavesNoTag() {
    var deleted = untagged("anx/pnt_6.8.1.8", Kind.DELETED);

    var attributed =
        of(
            "02015R1998-20260101",
            "02015R1998-20260322",
            deleted,
            amendments("32026R0449", "AN PO 6.8.1.8"));

    assertThat(steps(attributed)).containsExactly("deleted 2026/449");
    assertThat(applying(attributed.made().applies().getFirst()))
        .isInstanceOfSatisfying(
            Applying.From.class,
            from -> {
              assertThat(from.day()).isEqualTo(LocalDate.of(2026, 3, 22));
              assertThat(from.entryIntoForce()).isTrue();
            });
  }

  @Test
  void datesAChangeFromTheActsOneDateOfApplication() {
    var attributed =
        of(
            "02015R1998-20160229",
            "02015R1998-20170607",
            changed(
                "anx/pnt_1.0.3",
                List.of(new Tag("32017R0815", Modification.REPLACED, null)),
                List.of()),
            List.of());

    assertThat(steps(attributed)).containsExactly("replaced 2017/815");
    assertThat(attributed.made().applies())
        .singleElement()
        .isInstanceOfSatisfying(
            Applicability.Applies.class,
            applies -> {
              assertThat(applies.applying())
                  .isInstanceOfSatisfying(
                      Applying.From.class,
                      from -> assertThat(from.day()).isEqualTo(LocalDate.of(2017, 6, 1)));
              assertThat(applies.clause()).isNotEmpty();
            });
  }

  @Test
  void datesAnActThatOnlyEntersIntoForceFromThatWithTheActThatMovedItsDate() {
    var inserted = inserted("anx/pnt_1.0.6", new Tag("32019R1583", Modification.INSERTED, null));

    var attributed = of("02015R1998-20210701", "02015R1998-20211231", inserted, List.of());

    assertThat(steps(attributed)).containsExactly("inserted 2019/1583");
    assertThat(attributed.made().applies().getFirst())
        .isInstanceOfSatisfying(
            Applicability.Applies.class,
            applies -> {
              assertThat(applies.applying())
                  .isInstanceOfSatisfying(
                      Applying.From.class,
                      from -> {
                        assertThat(from.day()).isEqualTo(LocalDate.of(2021, 12, 31));
                        assertThat(from.entryIntoForce()).isTrue();
                      });
              assertThat(applies.amendedBy()).containsExactly(new ActIdentifier("32020R0910"));
            });
  }

  @Test
  void namesTheActsThatChangedAPointInOneVersionTogether() {
    var attributed =
        of(
            "02015R1998-20210701",
            "02015R1998-20211231",
            changed(
                "anx/pnt_11.1.2",
                List.of(
                    new Tag("32019R0103", Modification.REPLACED, "anx/pnt_11.1"),
                    new Tag("32019R1583", Modification.REPLACED, null)),
                List.of()),
            List.of());

    assertThat(steps(attributed)).containsExactly("replaced 2019/103 and 2019/1583");
    assertThat(attributed.made().applies()).hasSize(2);
  }

  @Test
  void pointsToTheClauseWhereCellarHasNoDayForTheActsApplication() {
    var attributed =
        of(
            "02015R1998-20200702",
            "02015R1998-20210315",
            changed(
                "anx/pnt_1.1.3.4",
                List.of(new Tag("32019R0413", Modification.REPLACED, null)),
                List.of()),
            List.of());

    // Its date of application in Cellar is a placeholder. It enters into force on 16 March 2019.
    assertThat(attributed.made().applies().getFirst())
        .isInstanceOfSatisfying(
            Applicability.Applies.class,
            applies -> {
              assertThat(applies.applying()).isInstanceOf(Applying.SetBy.class);
              assertThat(applies.clause()).isNotEmpty();
            });
  }

  @Test
  void claimsNoActOutsideTheVersions() {
    var f =
        changed(
            "anx/pnt_8.1.2.3/pnt_f",
            List.of(new Tag("32023R0566", Modification.REPLACED, null)),
            List.of(new Tag("32023R0566", Modification.REPLACED, null)));

    var attributed = of("02015R1998-20260322", "02015R1998-20261001", f, List.of());

    assertThat(attributed.made().attribution().unattributed()).isTrue();
    assertThat(attributed.made().applies()).isEmpty();
  }

  @Test
  void placesActsThatReplacedAnOccurrenceTogetherInTheFirstVersionThatHasThemAll() {
    // 2019/103 applies from more than one day, in the versions of 1 February 2019 and 31 December
    // 2021. It
    // replaced 11.1.2 together with 2019/1583. Only the second version has 2019/1583.
    var point =
        changed(
            "anx/pnt_11.1.2",
            List.of(
                new Tag("32019R1583", Modification.REPLACED, null),
                new Tag("32019R0103", Modification.REPLACED, null)),
            List.of());

    var attributed = of("02015R1998-20160229", "02015R1998-20261001", point, List.of());

    assertThat(steps(attributed)).containsExactly("replaced 2019/103 and 2019/1583");
  }

  @Test
  void placesTheActTheTagNamesLastAfterThoseOnlyCellarNames() {
    // The text keeps 4.1.3.2 as a kept deletion, under the deletion by 2019/103. Cellar has
    // 2017/815 replacing it, and also 2019/413, as the data of the dev store has. 2019/103 applies
    // from more than one day, and its first part is before 2019/413.
    var kept = deleted("anx/pnt_4.1.3.2", new Tag("32019R0103", Modification.DELETED, null));
    var cellar = new ArrayList<>(amendments("32017R0815", "AN PO 4.1.3.2"));
    var replaced = cellar.getFirst();
    cellar.add(
        new Amendment(
            new ActIdentifier("32019R0413"),
            replaced.location(),
            replaced.place(),
            replaced.role(),
            null,
            null,
            replaced.languages()));

    var attributed = of("02015R1998-20160229", "02015R1998-20261001", kept, cellar);

    assertThat(steps(attributed))
        .containsExactly("replaced 2017/815", "replaced 2019/413", "deleted 2019/103");
  }

  @Test
  void namesTheActThatReplacedTheOccurrenceADeletedOneWasInWhole() {
    var a =
        deleted(
            "anx/level_PART-10/pnt_a",
            new Tag("32017R0815", Modification.REPLACED, "anx/level_PART-10"));

    var attributed = of("02015R1998-20160229", "02015R1998-20261001", a, List.of());

    assertThat(steps(attributed)).containsExactly("deleted 2017/815");
  }

  @Test
  void saysActsOfOneVersionTheTagsNameMadeItTogetherFollowingTheTagsOverCellar() {
    var point =
        changed(
            "anx/pnt_11.1.2",
            List.of(
                new Tag("32019R1583", Modification.REPLACED, null),
                new Tag("32019R0103", Modification.REPLACED, null)),
            List.of());

    var attributed =
        of(
            "02015R1998-20210701",
            "02015R1998-20211231",
            point,
            // Cellar also names 2020/910, which is in the same version. The tags do not name it.
            amendmentsAt("AN PO 11.1.2"));

    assertThat(steps(attributed)).containsExactly("replaced 2019/103 and 2019/1583");
    assertThat(attributed.made().attribution().acts())
        .containsExactly(new ActIdentifier("32019R0103"), new ActIdentifier("32019R1583"));
  }

  @Test
  void namesTheActCellarNamesWhereTheTextHasNoTag() {
    var deleted = untagged("anx/pnt_1.2.3.8", Kind.DELETED);

    var attributed =
        of("02015R1998-20210701", "02015R1998-20211231", deleted, amendmentsAt("AN PO 1.2.3"));

    assertThat(steps(attributed)).containsExactly("deleted 2019/103");
  }

  @Test
  void namesEachActCellarNamesForOneOccurrence() {
    var deleted = untagged("anx/pnt_12.3.1", Kind.DELETED);

    var attributed =
        of("02015R1998-20160229", "02015R1998-20261001", deleted, amendmentsAt("AN PO 12.3.1"));

    assertThat(attributed.made().attribution().acts())
        .extracting(CITATIONS::plain)
        .containsExactlyInAnyOrder("2021/255", "2022/421");
  }

  @Test
  void namesTheActThatReplacedWholeTheOccurrenceAnInsertedPointIsIn() {
    var d =
        inserted(
            "anx/pnt_11.1.3/pnt_d", new Tag("32019R0103", Modification.REPLACED, "anx/pnt_11.1.3"));

    var attributed = of("02015R1998-20210701", "02015R1998-20211231", d, List.of());

    assertThat(steps(attributed)).containsExactly("inserted 2019/103");
  }

  @Test
  void namesTheActsOfTheOneVersionOneOfWhichMadeItWhereNothingSaysWhich() {
    var point = changed("anx/pnt_11.3", List.of(), List.of());

    var attributed = of("02015R1998-20210701", "02015R1998-20211231", point, List.of());

    assertThat(attributed.made().attribution().acts()).isEmpty();
    assertThat(attributed.made().attribution().candidates())
        .extracting(CITATIONS::plain)
        .containsExactly("2019/103", "2019/1583", "2020/910");
  }

  @Test
  void namesTheTextWhereAChangeNothingAttributesFirstAppearsAndWhatItConsolidates() {
    // As points 12.9.3.14 and 12.9.3.15 of 2015/1998, deleted in the text of 22 March 2026.
    var deleted = deleted("anx/pnt_12.9.3.14", new Tag("32019R0103", Modification.REPLACED, null));
    var march = version("02015R1998-20260322");

    var attributed =
        WHO.appearedIn(
            new Attributed(
                deleted, Attributed.Made.by(new MadeBy.NotSaid(Modification.DELETED)), List.of()),
            march,
            LISTED);

    var appeared = Objects.requireNonNull(attributed.made().appeared());
    assertThat(appeared.version()).isEqualTo(march);
    assertThat(appeared.consolidates()).contains(new ActIdentifier("32026R0449"));
    // It names no act as the one that made it.
    assertThat(attributed.made().attribution()).isEqualTo(Attribution.NONE);
    assertThat(attributed.made().applies()).isEmpty();
  }

  @Test
  void saysThatAChangeAtItsOccurrenceDoesNotApplyYetWithItsActAndTheDay() {
    // 767/2008, text of 29 December 2017: 2017/2226 inserted point (da) of Article 10(1).
    var act = new ActIdentifier("32017R2226");
    var day = LocalDate.of(2018, 1, 1);
    var vis = RecordedActs.act(new ActIdentifier("32008R0767"));
    var version = vis.timeline().startingOn(LocalDate.of(2017, 12, 29)).orElseThrow();
    var prospective =
        LAW.notApplyingYet(
            LAW.of(vis, Language.ENG, SampleTexts.of(vis, null)),
            version,
            day,
            List.of("art_10/par_1/pnt_da", "art_10/par_1/pnt_da/sub_1", "art_10/par_1/pnt_db"));

    var at =
        new Attributed(
            untagged("art_10/par_1/pnt_da", Kind.INSERTED),
            Attributed.Made.by(new MadeBy.NotSaid(Modification.INSERTED)),
            List.of());
    var in =
        new Attributed(
            untagged("art_10/par_1/pnt_da/sub_1", Kind.CHANGED),
            Attributed.Made.by(new MadeBy.NotSaid(Modification.AMENDED)),
            List.of());
    var beside =
        new Attributed(
            untagged("art_10/par_1/pnt_db", Kind.CHANGED),
            Attributed.Made.by(new MadeBy.NotSaid(Modification.AMENDED)),
            List.of());

    assertThat(notApplying(at, prospective).made().notApplying())
        .isEqualTo(new Attributed.NotApplying(act, day));
    assertThat(notApplying(in, prospective).made().notApplying())
        .isEqualTo(new Attributed.NotApplying(act, day));
    assertThat(notApplying(beside, prospective).made().notApplying()).isNull();
  }

  @Test
  void aLineNamesTheColumnOfAChangeOfWordsAndOfAValueOnlyInARowOfMoreThanOneAct() {
    var words = cellLine("t0-r0", "t0-r0-c1", "Name", Difference.CellChange.CELL, "32019R0413");
    var alone = cellLine("t0-r1", "t0-r1-c1", "Fee", Difference.CellChange.VALUE, "32019R0413");
    var first = cellLine("t0-r2", "t0-r2-c1", "Fee", Difference.CellChange.VALUE, "32019R0413");
    var second = cellLine("t0-r2", "t0-r2-c2", "Date", Difference.CellChange.VALUE, "32019R1583");
    var row = cellLine("t0-r3", "t0-r3", null, Difference.CellChange.WHOLE_ROW, "32019R0413");
    var attributed =
        new Attributed(
            untagged("anx/pnt_1", Kind.CHANGED),
            Attributed.Made.by(new MadeBy.BySteps(Attribution.NONE, List.of())),
            List.of(words, alone, first, second, row),
            true);

    assertThat(Stream.of(words, alone, first, second, row).map(attributed::columnNamed))
        .containsExactly("Name", null, "Fee", "Date", null);
  }

  /** Returns the line of a cell or a row that the one act {@code act} made. Constructed. */
  private static Attributed.CellAttribution cellLine(
      String rowId,
      String cellId,
      @Nullable String column,
      Difference.CellChange change,
      String act) {
    var step =
        new Attribution.Step(
            version("02015R1998-20210701"),
            List.of(new ActIdentifier(act)),
            Modification.REPLACED,
            Set.of());
    return new Attributed.CellAttribution(
        rowId,
        cellId,
        column,
        change,
        Kind.CHANGED,
        Attributed.Made.by(new MadeBy.BySteps(Attribution.inSteps(List.of(step)), List.of())));
  }

  private static Attributed notApplying(Attributed attributed, ChangesNotApplyingYet prospective) {
    return prospective
        .at(attributed.difference().eId())
        .map(act -> attributed.notApplyingYet(act, prospective.day()))
        .orElse(attributed);
  }

  @Test
  void tracesTableCellsAcrossStepsEvenWhenRowsShiftAboveAndNeverLeaksCellarAmendments() {
    var s0 = version("02015R1998-20200702");
    var s1 = version("02015R1998-20210701");
    var s2 = version("02015R1998-20211231");

    var endpointTable =
        new Table(
            new Difference.Index(0, 0, -1),
            List.of(),
            List.of(
                new Difference.TableRow(
                    new Difference.Index(1, -1, -1),
                    Kind.INSERTED,
                    List.of(),
                    List.of(),
                    List.of()),
                new Difference.TableRow(
                    new Difference.Index(3, 2, -1),
                    Kind.CHANGED,
                    List.of(),
                    List.of(),
                    List.of(
                        new Difference.TableCell(
                            new Difference.Index(1, 1, -1),
                            Kind.CHANGED,
                            Difference.CellChange.CELL,
                            "Ethephon",
                            List.of(new Tag("32019R1583", Modification.REPLACED, null)),
                            List.of()),
                        new Difference.TableCell(
                            new Difference.Index(2, 2, -1),
                            Kind.CHANGED,
                            Difference.CellChange.VALUE,
                            "Picloram",
                            List.of(),
                            List.of())))));

    var step1 =
        new StepTables(
            s0,
            s1,
            Map.of(
                "anx_I",
                new Difference.OccurrenceTables(
                    "anx_I",
                    Kind.CHANGED,
                    List.of(),
                    List.of(
                        new Table(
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
                                            Difference.CellChange.CELL,
                                            "Ethephon",
                                            List.of(
                                                new Tag("32019R0413", Modification.REPLACED, null)),
                                            List.of())))))))));
    var step2 =
        new StepTables(
            s1,
            s2,
            Map.of(
                "anx_I",
                new Difference.OccurrenceTables(
                    "anx_I",
                    Kind.CHANGED,
                    List.of(),
                    List.of(
                        new Table(
                            new Difference.Index(0, 0, -1),
                            List.of(),
                            List.of(
                                // Row inserted above at row 1, shifting old row 2 -> row 3.
                                new Difference.TableRow(
                                    new Difference.Index(1, -1, -1),
                                    Kind.INSERTED,
                                    List.of(),
                                    List.of(),
                                    List.of()),
                                new Difference.TableRow(
                                    new Difference.Index(3, 2, -1),
                                    Kind.CHANGED,
                                    List.of(),
                                    List.of(),
                                    List.of(
                                        new Difference.TableCell(
                                            new Difference.Index(1, 1, -1),
                                            Kind.CHANGED,
                                            Difference.CellChange.CELL,
                                            "Ethephon",
                                            List.of(
                                                new Tag("32019R1583", Modification.REPLACED, null)),
                                            List.of()),
                                        new Difference.TableCell(
                                            new Difference.Index(2, 2, -1),
                                            Kind.CHANGED,
                                            Difference.CellChange.VALUE,
                                            "Picloram",
                                            List.of(),
                                            List.of())))))))));

    var tableDiff =
        new Difference(
            "anx_I",
            Kind.CHANGED,
            new Sibling("anx_I", "annex", "ANNEX I"),
            new Element("occurrence", Map.of("eId", "anx_I"), List.of(), ""),
            0,
            0,
            Difference.Where.outermost(),
            Difference.Before.nothing(),
            Difference.Tags.none(),
            null,
            List.of(endpointTable));

    var attributed =
        Asking.attributed(
            WHO,
            AVSEC,
            LISTED,
            s0,
            s2,
            tableDiff,
            amendmentsAt("AN CHA 3 APP 3-B TXT"),
            List.of(),
            List.of(step1, step2));

    assertThat(attributed.cells()).hasSize(3);
    var ethephon = attributed.cells().get(1);
    assertThat(ethephon.cellId()).isEqualTo("t0-r3-c1");
    assertThat(ethephon.column()).isEqualTo("Ethephon");
    assertThat(ethephon.made().attribution().acts())
        .extracting(CITATIONS::plain)
        .containsExactly("2019/413", "2019/1583");

    var picloram = attributed.cells().get(2);
    assertThat(picloram.cellId()).isEqualTo("t0-r3-c2");
    assertThat(picloram.change()).isEqualTo(Difference.CellChange.VALUE);
    // An unmarked cell takes no act from Cellar as the act that made it. Here Cellar names no act
    // between the two texts, so the candidates of no-act-named apply.
    assertThat(picloram.made().attribution().acts()).isEmpty();
    assertThat(picloram.made().attribution().candidates())
        .extracting(CITATIONS::plain)
        .containsExactly("2019/103", "2019/1583", "2020/910");
  }

  @Test
  void aCellWithoutTagsNamesCellarsActsOnlyAsTheActsOfWhichOneMadeIt() {
    var table =
        new Table(
            new Difference.Index(0, 0, -1),
            List.of(),
            List.of(changedRow(2, cell(1, 1, Kind.CHANGED, List.of()))));
    var between =
        AVSEC.amendments().stream()
            .filter(each -> each.act().equals(new ActIdentifier("32026R0449")))
            .toList();

    var attributed =
        Asking.attributed(
            WHO,
            AVSEC,
            LISTED,
            version("02015R1998-20260101"),
            version("02015R1998-20260322"),
            tableDifference(List.of(), table),
            between,
            List.of(),
            List.of());

    var line = attributed.cells().getFirst().made().attribution();
    assertThat(line.steps()).isEmpty();
    assertThat(line.candidates()).extracting(CITATIONS::plain).containsExactly("2026/449");
  }

  @Test
  void anInsertedRowWhoseCellsNameDifferentActsHasALineForEachTaggedCell() {
    var table = tableWithAnInsertedRowOfCellsThatNameDifferentActs();
    var attributed =
        Asking.attributed(
            WHO,
            AVSEC,
            LISTED,
            version("02015R1998-20200702"),
            version("02015R1998-20211231"),
            tableDifference(List.of(), table),
            List.of(),
            List.of(),
            List.of());

    assertThat(attributed.cells())
        .extracting(Attributed.CellAttribution::cellId)
        .containsExactly("t0-r1", "t0-r1-c0", "t0-r1-c1");
    assertThat(attributed.cells().get(1).made().attribution().acts())
        .extracting(CITATIONS::plain)
        .containsExactly("2019/1583");
    assertThat(attributed.cells().get(2).made().attribution().acts())
        .extracting(CITATIONS::plain)
        .containsExactly("2020/910");
  }

  private static Table tableWithAnInsertedRowOfCellsThatNameDifferentActs() {
    var row =
        new Difference.TableRow(
            new Difference.Index(1, -1, -1),
            Kind.INSERTED,
            List.of(),
            List.of(),
            List.of(
                new Difference.TableCell(
                    new Difference.Index(0, -1, -1),
                    Kind.INSERTED,
                    Difference.CellChange.WHOLE_ROW,
                    "Substance",
                    List.of(new Tag("32019R1583", Modification.INSERTED, null)),
                    List.of()),
                new Difference.TableCell(
                    new Difference.Index(1, -1, -1),
                    Kind.INSERTED,
                    Difference.CellChange.WHOLE_ROW,
                    "Limit",
                    List.of(new Tag("32020R0910", Modification.INSERTED, null)),
                    List.of())));
    return new Table(new Difference.Index(0, 0, -1), List.of(), List.of(row));
  }

  @Test
  void aRowThatNoTagNamesAnActForSaysWhatHappenedToTheRow() {
    var table =
        new Table(
            new Difference.Index(0, 0, -1),
            List.of(),
            List.of(insertedRow(1, insertedCell(0, "Substance", List.of()))));

    var row =
        of(
                "02015R1998-20200702",
                "02015R1998-20211231",
                tableDifference(List.of(), table),
                List.of())
            .cells()
            .getFirst();

    assertThat(row.made().by())
        .isInstanceOf(MadeBy.Appeared.class)
        .extracting("modification")
        .isEqualTo(Modification.INSERTED);
  }

  @Test
  void aDeletedCellIsFoundByTheEarlierPlaceOfItsTable() {
    var s0 = version("02015R1998-20200702");
    var s1 = version("02015R1998-20210315");
    var s2 = version("02015R1998-20211231");
    var replaced = List.of(new Tag("32021R0255", Modification.REPLACED, null));
    // A table inserted before this one moves it from place 0 to place 1.
    var inserted = new Table(new Difference.Index(0, -1, -1), List.of(), List.of());
    var moved =
        new Table(
            new Difference.Index(1, 0, -1),
            List.of(),
            List.of(changedRow(2, cell(-1, 1, Kind.DELETED, List.of()))));
    var step1 =
        new StepTables(
            s0,
            s1,
            Map.of(
                "anx_I",
                new Difference.OccurrenceTables(
                    "anx_I", Kind.CHANGED, replaced, List.of(inserted, moved))));
    var step2 = new StepTables(s1, s2, Map.of());

    var attributed =
        Asking.attributed(
            WHO,
            AVSEC,
            LISTED,
            s0,
            s2,
            // Only the step names the act: the trace must find the table at its earlier place.
            tableDifference(List.of(), inserted, moved),
            List.of(),
            List.of(),
            List.of(step1, step2));

    var line =
        attributed.cells().stream()
            .filter(each -> each.cellId().equals("del-t0-r2-c1"))
            .findFirst()
            .orElseThrow();
    assertThat(line.made().attribution().acts())
        .extracting(CITATIONS::plain)
        .containsExactly("2021/255");
    var step = line.made().attribution().steps().getFirst();
    assertThat(step.version()).isEqualTo(s1);
    assertThat(step.modification()).isEqualTo(Modification.DELETED);
  }

  @Test
  void aDeletedCellOfARowThatStaysNamesTheActThatDeletedItNotTheActThatMadeIt() {
    var s0 = version("02015R1998-20200702");
    var s1 = version("02015R1998-20210315");
    var s2 = version("02015R1998-20211231");
    // The earlier text tags the cell with the act that inserted it.
    var made = List.of(new Tag("32019R1583", Modification.INSERTED, null));
    var deleted = List.of(new Tag("32021R0255", Modification.DELETED, null));
    var table =
        new Table(
            new Difference.Index(0, 0, -1),
            List.of(),
            List.of(changedRow(2, cell(-1, 1, Kind.DELETED, made))));
    var step1 =
        new StepTables(
            s0,
            s1,
            Map.of(
                "anx_I",
                new Difference.OccurrenceTables("anx_I", Kind.CHANGED, deleted, List.of(table))));
    var step2 = new StepTables(s1, s2, Map.of());

    var attributed =
        Asking.attributed(
            WHO,
            AVSEC,
            LISTED,
            s0,
            s2,
            tableDifference(List.of(), table),
            List.of(),
            List.of(),
            List.of(step1, step2));

    assertThat(attributed.cells().getFirst().made().attribution().acts())
        .extracting(CITATIONS::plain)
        .containsExactly("2021/255");
  }

  @Test
  void aRowWhoseOneCellWithTagsNamesAnActTakesItInEachStep() {
    var s0 = version("02015R1998-20200702");
    var s1 = version("02015R1998-20210315");
    var s2 = version("02015R1998-20211231");
    var inserted = List.of(new Tag("32021R0255", Modification.INSERTED, null));
    var row =
        insertedRow(1, insertedCell(0, "Substance", inserted), insertedCell(1, "Limit", List.of()));
    var table = new Table(new Difference.Index(0, 0, -1), List.of(), List.of(row));
    var step1 =
        new StepTables(
            s0,
            s1,
            Map.of(
                "anx_I",
                new Difference.OccurrenceTables("anx_I", Kind.CHANGED, List.of(), List.of(table))));
    var step2 = new StepTables(s1, s2, Map.of());

    var attributed =
        Asking.attributed(
            WHO,
            AVSEC,
            LISTED,
            s0,
            s2,
            tableDifference(List.of(), table),
            List.of(),
            List.of(),
            List.of(step1, step2));

    assertThat(attributed.cells())
        .extracting(Attributed.CellAttribution::cellId)
        .containsExactly("t0-r1");
    var step = attributed.cells().getFirst().made().attribution().steps().getFirst();
    assertThat(step.version()).isEqualTo(s1);
    assertThat(step.acts()).extracting(CITATIONS::plain).containsExactly("2021/255");
    assertThat(step.modification()).isEqualTo(Modification.INSERTED);
  }

  @Test
  void anInsertedRowTakesTheTagsThatBothCellsShare() {
    var from = version("02015R1998-20200702");
    var insertedIn = version("02015R1998-20210315");
    var to = version("02015R1998-20211231");
    var tags = List.of(new Tag("32021R0255", Modification.INSERTED, null));
    var row = insertedRow(1, insertedCell(0, "Substance", tags), insertedCell(1, "Limit", tags));
    var table = new Table(new Difference.Index(0, 0, -1), List.of(), List.of(row));
    var difference = tableDifference(List.of(), table);
    var direct =
        Asking.attributed(
            WHO, AVSEC, LISTED, from, insertedIn, difference, List.of(), List.of(), List.of());
    var acrossSteps =
        Asking.attributed(
            WHO,
            AVSEC,
            LISTED,
            from,
            to,
            difference,
            List.of(),
            List.of(),
            List.of(stepOf(from, insertedIn, table), new StepTables(insertedIn, to, Map.of())));

    for (var attributed : List.of(direct, acrossSteps)) {
      assertThat(attributed.cells())
          .extracting(Attributed.CellAttribution::cellId)
          .containsExactly("t0-r1");
      var step = attributed.cells().getFirst().made().attribution().steps().getFirst();
      assertThat(step.version()).isEqualTo(insertedIn);
      assertThat(step.acts()).extracting(CITATIONS::plain).containsExactly("2021/255");
    }
  }

  @Test
  void aCellOfATaggedRowThatAnotherActTagsHasItsOwnLine() {
    var row =
        new Difference.TableRow(
            new Difference.Index(1, -1, -1),
            Kind.INSERTED,
            List.of(new Tag("32019R1583", Modification.INSERTED, null)),
            List.of(),
            List.of(
                insertedCell(
                    0, "Substance", List.of(new Tag("32020R0910", Modification.REPLACED, null))),
                insertedCell(1, "Limit", List.of())));

    var attributed =
        Asking.attributed(
            WHO,
            AVSEC,
            LISTED,
            version("02015R1998-20200702"),
            version("02015R1998-20211231"),
            tableDifference(
                List.of(), new Table(new Difference.Index(0, 0, -1), List.of(), List.of(row))),
            List.of(),
            List.of(),
            List.of());

    assertThat(attributed.cells())
        .extracting(Attributed.CellAttribution::cellId)
        .containsExactly("t0-r1", "t0-r1-c0");
    assertThat(attributed.cells().get(1).made().attribution().acts())
        .extracting(CITATIONS::plain)
        .containsExactly("2020/910");
  }

  @Test
  void aChangeOnlyInATableAmendsTheOccurrenceWithTheActsInTheOrderOfTheVersion() {
    var later =
        new Difference.TableRow(
            new Difference.Index(1, -1, -1),
            Kind.INSERTED,
            List.of(new Tag("32019R1583", Modification.INSERTED, null)),
            List.of(),
            List.of());
    var changed =
        new Difference.TableRow(
            new Difference.Index(3, 2, -1),
            Kind.CHANGED,
            List.of(),
            List.of(),
            List.of(
                new Difference.TableCell(
                    new Difference.Index(1, 1, -1),
                    Kind.CHANGED,
                    Difference.CellChange.CELL,
                    "Limit",
                    List.of(new Tag("32019R0103", Modification.REPLACED, null)),
                    List.of())));

    var attributed =
        Asking.attributed(
            WHO,
            AVSEC,
            LISTED,
            version("02015R1998-20210701"),
            version("02015R1998-20211231"),
            tableDifference(
                List.of(),
                new Table(new Difference.Index(0, 0, -1), List.of(), List.of(later, changed))),
            List.of(),
            List.of(),
            List.of());

    // The cells name 2019/1583 first. The version lists 2019/103 first: the step says what
    // 2019/103 did.
    assertThat(steps(attributed)).containsExactly("replaced 2019/103 and 2019/1583");
  }

  @Test
  void aDeletedCellInTwoTextsOnlyNamesTheActOfItsTableNotTheActOfItsRow() {
    var made = List.of(new Tag("32019R1583", Modification.INSERTED, null));
    var row =
        new Difference.TableRow(
            new Difference.Index(2, 2, -1),
            Kind.CHANGED,
            List.of(new Tag("32020R0910", Modification.REPLACED, null)),
            List.of(),
            List.of(cell(-1, 1, Kind.DELETED, made)));
    var table =
        new Table(
            new Difference.Index(0, 0, -1),
            List.of(new Tag("32021R0255", Modification.REPLACED, null)),
            List.of(row));

    var attributed =
        Asking.attributed(
            WHO,
            AVSEC,
            LISTED,
            version("02015R1998-20200702"),
            version("02015R1998-20211231"),
            tableDifference(List.of(), table),
            List.of(),
            List.of(),
            List.of());

    assertThat(attributed.cells().getFirst().made().attribution().acts())
        .extracting(CITATIONS::plain)
        .containsExactly("2021/255");
  }

  @Test
  void aCellOfAnInsertedRowKeepsTheActThatMadeItWhereALaterStepTagsEachCellTheSame() {
    var s0 = version("02015R1998-20210701");
    var s1 = version("02015R1998-20211231");
    var s2 = version("02015R1998-20261001");
    var later = List.of(new Tag("32023R0566", Modification.REPLACED, null));
    var made =
        new Table(
            new Difference.Index(0, 0, -1),
            List.of(),
            List.of(
                insertedRow(
                    1,
                    insertedCell(
                        0,
                        "Substance",
                        List.of(new Tag("32019R1583", Modification.INSERTED, null))),
                    insertedCell(
                        1, "Limit", List.of(new Tag("32020R0910", Modification.INSERTED, null))))));
    var edited =
        new Table(
            new Difference.Index(0, 0, -1),
            List.of(),
            List.of(
                new Difference.TableRow(
                    new Difference.Index(1, 1, -1),
                    Kind.CHANGED,
                    List.of(),
                    List.of(),
                    List.of(cell(0, 0, Kind.CHANGED, later), cell(1, 1, Kind.CHANGED, later)))));
    var endpoint =
        new Table(
            new Difference.Index(0, 0, -1),
            List.of(),
            List.of(
                insertedRow(
                    1, insertedCell(0, "Substance", later), insertedCell(1, "Limit", later))));

    var attributed =
        Asking.attributed(
            WHO,
            AVSEC,
            LISTED,
            s0,
            s2,
            tableDifference(List.of(), endpoint),
            List.of(),
            List.of(),
            List.of(stepOf(s0, s1, made), stepOf(s1, s2, edited)));

    assertThat(attributed.cells())
        .extracting(Attributed.CellAttribution::cellId)
        .containsExactly("t0-r1", "t0-r1-c0", "t0-r1-c1");
    assertThat(attributed.cells().get(1).made().attribution().acts())
        .extracting(CITATIONS::plain)
        .containsExactly("2019/1583", "2023/566");
    assertThat(attributed.cells().get(2).made().attribution().acts())
        .extracting(CITATIONS::plain)
        .containsExactly("2020/910", "2023/566");
  }

  private static StepTables stepOf(Version from, Version to, Table table) {
    return new StepTables(
        from,
        to,
        Map.of(
            "anx_I",
            new Difference.OccurrenceTables("anx_I", Kind.CHANGED, List.of(), List.of(table))));
  }

  private static Difference.TableRow insertedRow(int row, Difference.TableCell... cells) {
    return new Difference.TableRow(
        new Difference.Index(row, -1, -1), Kind.INSERTED, List.of(), List.of(), List.of(cells));
  }

  private static Difference.TableCell insertedCell(int at, String column, List<Tag> tags) {
    return new Difference.TableCell(
        new Difference.Index(at, -1, -1),
        Kind.INSERTED,
        Difference.CellChange.WHOLE_ROW,
        column,
        tags,
        List.of());
  }

  private static Difference.TableRow changedRow(int row, Difference.TableCell cell) {
    return new Difference.TableRow(
        new Difference.Index(row, row, -1), Kind.CHANGED, List.of(), List.of(), List.of(cell));
  }

  private static Difference.TableCell cell(int at, int earlier, Kind kind, List<Tag> tags) {
    return new Difference.TableCell(
        new Difference.Index(at, earlier, kind == Kind.DELETED ? 1 : -1),
        kind,
        Difference.CellChange.CELL,
        "Limit",
        tags,
        List.of());
  }

  /** A changed annex I with {@code tables}, whose words outside its tables have {@code tags}. */
  private static Difference tableDifference(List<Tag> tags, Table... tables) {
    return new Difference(
        "anx_I",
        Kind.CHANGED,
        new Sibling("anx_I", "annex", "ANNEX I"),
        new Element("occurrence", Map.of("eId", "anx_I"), List.of(), ""),
        0,
        0,
        Difference.Where.outermost(),
        Difference.Before.nothing(),
        new Difference.Tags(tags, List.of()),
        null,
        List.of(tables));
  }

  private static Attributed of(
      String from, String to, Difference difference, List<Amendment> amendments) {
    return Asking.attributed(
        WHO, AVSEC, LISTED, version(from), version(to), difference, amendments, List.of());
  }

  /** Returns the steps of {@code attributed} as words: the modification, then the acts. */
  private static List<String> steps(Attributed attributed) {
    return attributed.made().attribution().steps().stream()
        .map(step ->
            step.modification().word()
                + " "
                + step.acts().stream()
                    .map(each -> CITATIONS.cite(each))
                    .collect(Collectors.joining(" and ")))
        .toList();
  }

  private static Applying applying(Applicability applicability) {
    return ((Applicability.Applies) applicability).applying();
  }

  /** Cellar's amendments of 2015/1998 by {@code act} at {@code location}. */
  private static List<Amendment> amendments(String act, String location) {
    return AVSEC.amendments().stream()
        .filter(amendment -> amendment.act().celex().equals(act))
        .filter(amendment -> amendment.location().code().equals(location))
        .toList();
  }

  /** Cellar's amendments of 2015/1998 at {@code locations}, by any act. */
  private static List<Amendment> amendmentsAt(String... locations) {
    var codes = List.of(locations);
    return AVSEC.amendments().stream()
        .filter(amendment -> codes.contains(amendment.location().code()))
        .toList();
  }

  private static Difference inserted(String eId, Tag tag) {
    return difference(eId, Kind.INSERTED, List.of(tag), List.of());
  }

  private static Difference deleted(String eId, Tag tag) {
    return difference(eId, Kind.DELETED, List.of(tag), List.of());
  }

  private static Difference untagged(String eId, Kind kind) {
    return difference(eId, kind, List.of(), List.of());
  }

  private static Difference changed(String eId, List<Tag> tags, List<Tag> earlier) {
    return difference(eId, Kind.CHANGED, tags, earlier);
  }

  private static Difference difference(String eId, Kind kind, List<Tag> tags, List<Tag> earlier) {
    return new Difference(
        eId,
        kind,
        new Sibling(eId, "point", ""),
        new Element("occurrence", Map.of("eId", eId), List.of(), ""),
        0,
        0,
        Difference.Where.outermost(),
        Difference.Before.nothing(),
        new Difference.Tags(tags, earlier),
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
