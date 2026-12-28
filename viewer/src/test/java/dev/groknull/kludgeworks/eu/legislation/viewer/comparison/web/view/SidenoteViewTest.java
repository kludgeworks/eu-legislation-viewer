// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.CatalogueApis;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Applicability;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attributed;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attribution;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Sibling;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.MadeBy;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Rendering;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import org.jsoup.Jsoup;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/**
 * Tests how the sidenote of {@link SidenoteView} says who made a difference of 2015/1998, in words.
 * Who made it is given: {@code AttributedTest} tests how the domain finds it. The act's numbers and
 * Official Journal references are Cellar's, recorded.
 */
class SidenoteViewTest {
  static final Act AVSEC = RecordedActs.act(new ActIdentifier("32015R1998"));
  private static final Function<ActIdentifier, String> CITE =
      CatalogueApis.histories().cited(AVSEC, Language.ENG, List.of())::cite;
  static final LocalDate TODAY = LocalDate.of(2026, 11, 23);

  static final ActIdentifier A2017_815 = new ActIdentifier("32017R0815");
  static final ActIdentifier A2019_103 = new ActIdentifier("32019R0103");
  static final ActIdentifier A2019_413 = new ActIdentifier("32019R0413");
  static final ActIdentifier A2019_1583 = new ActIdentifier("32019R1583");
  static final ActIdentifier A2020_910 = new ActIdentifier("32020R0910");
  static final ActIdentifier A2026_449 = new ActIdentifier("32026R0449");

  @Test
  void saysTheActAndThePartsItAppliesIn() {
    var applies =
        new Applicability.Applies(
            A2026_449,
            new Applying.FromMoreThanOneDay(
                List.of(
                    new Applying.Start(LocalDate.of(2026, 3, 22), true, false),
                    new Applying.Start(LocalDate.of(2026, 10, 1), false, true)),
                LocalDate.of(2026, 3, 22),
                List.of()),
            List.of(article("2")),
            List.of(),
            List.of());

    var sidenote = sidenote(step(Modification.REPLACED, A2026_449), applies);

    assertThat(text(sidenote.made())).isEqualTo("Replaced by 2026/449");
    var line = sidenote.dates().getFirst();
    assertThat(text(line))
        .isEqualTo(
            "2026/449 · OJ L, 2026/449, 2.3.2026 · applies from more than one day: from 22 March"
                + " 2026, its entry into force and a part from 1 October 2026 · Article 2 of"
                + " 2026/449 says which part from when");
    // The clause leaves the viewer: it has the arrow, and the words for a reader who cannot see it.
    assertThat(html(line))
        .contains(
            "<a href=\"https://eur-lex.europa.eu/eli/reg_impl/2026/449/oj/eng#art_2\""
                + " rel=\"external\">Article 2 of 2026/449<span aria-hidden=\"true\"> ↗</span><span"
                + " class=\"visually-hidden\"> (opens EUR-Lex)</span></a>");
  }

  @Test
  void writesDateSourceNotesNextToEachDay() {
    var day1 = LocalDate.of(2026, 3, 22);
    var day2 = LocalDate.of(2026, 10, 1);
    var clause =
        new ActDate.Clause(
            ActDate.Anchor.PUBLICATION,
            1,
            List.of(article("2")),
            List.of(),
            List.of(),
            "DATPUB +1 V ART 2");
    var fromJournal =
        new ActDate(
            day1,
            ActDate.Kind.ENTRY_INTO_FORCE,
            false,
            false,
            clause,
            ActDate.Source.CLAUSE_AND_JOURNAL);
    var notConfirmed =
        new ActDate(
            day2, ActDate.Kind.APPLICATION, true, false, clause, ActDate.Source.NOT_CONFIRMED);

    var oneDay =
        sidenote(
            step(Modification.REPLACED, A2026_449),
            new Applicability.Applies(
                A2026_449,
                new Applying.From(day1, true, List.of(fromJournal)),
                List.of(article("2")),
                List.of(),
                List.of()));
    assertThat(text(oneDay.dates().getFirst()))
        .isEqualTo(
            "2026/449 · OJ L, 2026/449, 2.3.2026 · applies from 22 March 2026"
                + " (from the Official Journal), its entry into force · Article 2 of 2026/449");

    var twoDays =
        sidenote(
            step(Modification.REPLACED, A2026_449),
            new Applicability.Applies(
                A2026_449,
                new Applying.FromMoreThanOneDay(
                    List.of(
                        new Applying.Start(day1, true, false),
                        new Applying.Start(day2, false, true)),
                    day1,
                    List.of(fromJournal, notConfirmed)),
                List.of(article("2")),
                List.of(),
                List.of()));
    assertThat(text(twoDays.dates().getFirst()))
        .isEqualTo(
            "2026/449 · OJ L, 2026/449, 2.3.2026 · applies from more than one day: from 22 March"
                + " 2026 (from the Official Journal), its entry into force and a part from 1"
                + " October 2026 (the sources do not agree) · Article 2 of 2026/449 says which"
                + " part from when");
  }

  @Test
  void datesACorrectionFromTheStartOfTheActItCorrectsAndTheTextThatFirstHasIt() {
    var corrigendum = new ActIdentifier("32019R0103R(01)");
    var corrects =
        new Applicability.Corrects(
            corrigendum, A2019_103, LocalDate.of(2021, 12, 31), LocalDate.of(2021, 12, 31));

    var sidenote = sidenote(step(Modification.CORRECTED, corrigendum), corrects);

    assertThat(text(sidenote.made())).isEqualTo("Corrected by Corrigendum 1 to 2019/103");
    assertThat(sidenote.dates())
        .extracting(SidenoteViewTest::text)
        .containsExactly(
            "Corrigendum 1 to 2019/103 corrects 2019/103 from 31 December 2021 · first in the text"
                + " of 31 December 2021");
  }

  @Test
  void datesAChangeFromTheDayThatItsClauseOrAnotherActSets() {
    var sidenote =
        sidenote(
            step(Modification.REPLACED, A2017_815),
            from(A2017_815, LocalDate.of(2017, 6, 1), false, List.of()));

    assertThat(text(sidenote.made())).isEqualTo("Replaced by 2017/815");
    assertThat(sidenote.dates())
        .singleElement()
        .extracting(SidenoteViewTest::text)
        .isEqualTo(
            "2017/815 · OJ L 122, 13.5.2017 · applies from 1 June 2017 · Article 2 of 2017/815");

    var moved =
        sidenote(
            step(Modification.INSERTED, A2019_1583),
            from(A2019_1583, LocalDate.of(2021, 12, 31), true, List.of(A2020_910)));
    assertThat(text(moved.made())).isEqualTo("Inserted by 2019/1583");
    var movedLine = moved.dates().getFirst();
    assertThat(text(movedLine))
        .isEqualTo(
            "2019/1583 · OJ L 246, 26.9.2019 · applies from 31 December 2021, its entry into"
                + " force · Article 2 of 2019/1583, as amended by 2020/910");
    var amendedBy = links(movedLine).getLast();
    assertThat(amendedBy.attr("href"))
        .isEqualTo("https://eur-lex.europa.eu/eli/reg_impl/2020/910/oj/eng");
    assertThat(amendedBy.attr("title"))
        .startsWith("2020/910: Commission Implementing Regulation (EU) 2020/910");

    // The clause leaves the day to a later act, which the line names with its citation.
    var sis = RecordedActs.act(new ActIdentifier("32018R1862"));
    var amending = new ActIdentifier("32022R1190");
    var decision = new ActIdentifier("32026D2284");
    var setByDecision =
        new Applicability.Applies(
            amending,
            new Applying.From(LocalDate.of(2026, 10, 15), false, List.of()),
            List.of(article("2")),
            List.of(),
            List.of(decision));

    var line =
        SidenoteView.of(
                sis,
                new Attributed(
                    difference(Kind.CHANGED),
                    Attributed.Made.by(
                        new MadeBy.BySteps(
                            Attribution.inSteps(List.of(step(Modification.REPLACED, amending))),
                            List.of(setByDecision))),
                    List.of()),
                null,
                TODAY,
                Language.ENG,
                CatalogueApis.histories().cited(sis, Language.ENG, List.of())::cite)
            .dates()
            .getFirst();
    assertThat(text(line))
        .isEqualTo(
            "2022/1190 · OJ L 185, 12.7.2022 · applies from 15 October 2026 · Article 2 of"
                + " 2022/1190, on the day set by 2026/2284");
    assertThat(links(line).getLast().attr("title"))
        .startsWith("2026/2284: Commission Implementing Decision (EU) 2026/2284 of 15")
        .contains("setting the date from which Member States")
        .contains(" · OJ L");

    var setBy =
        new Applicability.Applies(
            A2019_413, new Applying.SetBy(List.of()), List.of(article("3")), List.of(), List.of());
    var clauseLine = sidenote(step(Modification.REPLACED, A2019_413), setBy).dates().getFirst();
    assertThat(text(clauseLine))
        .isEqualTo(
            "2019/413 · OJ L 73, 15.3.2019 · applies from a date set in Article 3 of 2019/413");
  }

  @Test
  void namesTheActsOfEachStepAndChainsTheStepsOldestFirst() {
    var attribution =
        Attribution.inSteps(
            List.of(
                step(Modification.INSERTED, A2019_413),
                step(Modification.AMENDED, new ActIdentifier("32022R0421")),
                step(Modification.AMENDED, new ActIdentifier("32025R0920"))));

    assertThat(text(sidenote(attribution, null).made()))
        .isEqualTo("Inserted by 2019/413, then amended by 2022/421, then amended by 2025/920");

    var together = Attribution.inSteps(List.of(step(Modification.REPLACED, A2019_103, A2019_1583)));
    assertThat(text(sidenote(together, null).made()))
        .isEqualTo("Replaced by 2019/103 and 2019/1583 together");
    assertThat(text(sidenote(together, A2019_1583).made()))
        .isEqualTo("Replaced by 2019/1583, together with 2019/103");

    var three =
        Attribution.inSteps(List.of(step(Modification.REPLACED, A2017_815, A2019_103, A2019_1583)));
    assertThat(text(sidenote(three, null).made()))
        .isEqualTo("Replaced by 2017/815, 2019/103 and 2019/1583 together");
  }

  @Test
  void saysThatTheDataNamesNoActWithTheCandidatesOrTheTextWhereTheChangeAppears() {
    var sidenote =
        SidenoteView.of(
            AVSEC,
            new Attributed(
                difference(Kind.CHANGED),
                Attributed.Made.by(new MadeBy.NotSaid(Modification.AMENDED)),
                List.of()),
            null,
            TODAY,
            Language.ENG,
            CITE);

    // The line is never empty. It says that no act is named.
    assertThat(text(sidenote.made())).isEqualTo("The data does not say which act amended this.");
    assertThat(sidenote.dates()).isEmpty();

    var candidates =
        SidenoteView.of(
            AVSEC,
            new Attributed(
                difference(Kind.CHANGED),
                Attributed.Made.by(
                    new MadeBy.ByCandidates(
                        List.of(A2019_103, A2019_1583, A2020_910),
                        List.of(),
                        Modification.AMENDED)),
                List.of()),
            null,
            TODAY,
            Language.ENG,
            CITE);

    assertThat(text(candidates.made()))
        .isEqualTo(
            "The data does not say which act amended this. It was 2019/103, 2019/1583 or"
                + " 2020/910.");

    var appeared =
        new Attributed(
            difference(Kind.DELETED),
            Attributed.Made.by(
                new MadeBy.Appeared(
                    version("02015R1998-20260322"),
                    List.of(A2026_449, new ActIdentifier("32026R0449R(01)")),
                    Modification.DELETED)),
            List.of());

    var first = SidenoteView.of(AVSEC, appeared, null, TODAY, Language.ENG, CITE);
    assertThat(text(first.made()))
        .isEqualTo(
            "Deleted in the text of 22 March 2026, which consolidates 2026/449 and Corrigendum 1"
                + " to 2026/449");
    assertThat(first.dates()).isEmpty();

    var consolidatesNoAct =
        new Attributed(
            difference(Kind.CHANGED),
            Attributed.Made.by(
                new MadeBy.Appeared(
                    version("02015R1998-20260322"), List.of(), Modification.AMENDED)),
            List.of());

    assertThat(
            text(SidenoteView.of(AVSEC, consolidatesNoAct, null, TODAY, Language.ENG, CITE).made()))
        .isEqualTo("Amended in the text of 22 March 2026");
  }

  @Test
  void saysAChangeDoesNotApplyYetInTheTenseOfTheDay() {
    var attributed =
        new Attributed(
            difference(Kind.CHANGED),
            Attributed.Made.by(
                new MadeBy.BySteps(
                    Attribution.inSteps(List.of(step(Modification.REPLACED, A2026_449))),
                    List.of())),
            List.of());

    var later =
        SidenoteView.of(
            AVSEC,
            attributed.notApplyingYet(A2026_449, LocalDate.of(2026, 12, 1)),
            null,
            TODAY,
            Language.ENG,
            CITE);
    var earlier =
        SidenoteView.of(
            AVSEC,
            attributed.notApplyingYet(A2026_449, LocalDate.of(2026, 10, 1)),
            null,
            TODAY,
            Language.ENG,
            CITE);

    assertThat(text(later.prospective()))
        .isEqualTo("2026/449 does not apply yet on 1 December 2026");
    assertThat(text(earlier.prospective()))
        .isEqualTo("2026/449 did not apply yet on 1 October 2026");
    assertThat(SidenoteView.of(AVSEC, attributed, null, TODAY, Language.ENG, CITE).prospective())
        .isNull();
  }

  @Test
  void showsColumnAndActWithLinksForTableCellsAndFollowsOneVsTwoActValueRule() {
    var step1 =
        new Attribution.Step(
            version("02015R1998-20210701"), List.of(A2019_413), Modification.REPLACED, Set.of());
    var step2 =
        new Attribution.Step(
            version("02015R1998-20211231"), List.of(A2019_1583), Modification.REPLACED, Set.of());
    var colCell =
        new Attributed.CellAttribution(
            "t0-r2",
            "t0-r2-c1",
            "Ethephon",
            Difference.CellChange.CELL,
            Kind.CHANGED,
            Attributed.Made.by(
                new MadeBy.BySteps(
                    Attribution.inSteps(List.of(step1, step2)),
                    List.of(from(A2019_1583, LocalDate.of(2021, 12, 31), false, List.of())))));
    var singleValue =
        new Attributed.CellAttribution(
            "t0-r3",
            "t0-r3-c1",
            "Picloram",
            Difference.CellChange.VALUE,
            Kind.CHANGED,
            Attributed.Made.by(new MadeBy.BySteps(Attribution.inSteps(List.of(step1)), List.of())));
    var multiRowA =
        new Attributed.CellAttribution(
            "t0-r4",
            "t0-r4-c1",
            "Ethephon",
            Difference.CellChange.VALUE,
            Kind.CHANGED,
            Attributed.Made.by(new MadeBy.BySteps(Attribution.inSteps(List.of(step1)), List.of())));
    var multiRowB =
        new Attributed.CellAttribution(
            "t0-r4",
            "t0-r4-c2",
            "Picloram",
            Difference.CellChange.VALUE,
            Kind.CHANGED,
            Attributed.Made.by(new MadeBy.BySteps(Attribution.inSteps(List.of(step2)), List.of())));
    var wholeRow =
        new Attributed.CellAttribution(
            "t0-r5",
            "t0-r5",
            null,
            Difference.CellChange.WHOLE_ROW,
            Kind.INSERTED,
            Attributed.Made.by(new MadeBy.BySteps(Attribution.inSteps(List.of(step1)), List.of())));

    var attributed =
        new Attributed(
            difference(Kind.CHANGED),
            Attributed.Made.by(
                new MadeBy.BySteps(Attribution.inSteps(List.of(step1, step2)), List.of())),
            List.of(colCell, singleValue, multiRowA, multiRowB, wholeRow),
            true);

    var sidenote = SidenoteView.of(AVSEC, attributed, null, TODAY, Language.ENG, CITE);

    // Table-only difference omits redundant occurrence-wide made line.
    assertThat(sidenote.made()).isNull();
    assertThat(sidenote.cells()).hasSize(3);
    assertThat(sidenote.cells().getFirst().cellIds()).containsExactly("t0-r2-c1");
    assertThat(text(sidenote.cells().getFirst().made()))
        .isEqualTo("Ethephon · 2019/413, then 2019/1583");
    assertThat(links(sidenote.cells().getFirst().made()))
        .extracting(a -> a.attr("href"))
        .allSatisfy(href -> assertThat(href).startsWith("https://eur-lex.europa.eu/"));
    // The cells and the row that 2019/413 alone made share one line, which counts them.
    assertThat(sidenote.cells().get(1).cellIds()).containsExactly("t0-r3-c1", "t0-r4-c1", "t0-r5");
    assertThat(text(sidenote.cells().get(1).made()))
        .isEqualTo("2 cells changed, 1 row inserted · 2019/413");
    // Row 4 has two acts: the cell of the other act names its column.
    assertThat(sidenote.cells().get(2).cellIds()).containsExactly("t0-r4-c2");
    assertThat(text(sidenote.cells().get(2).made())).isEqualTo("Picloram · 2019/1583");
  }

  @Test
  void showsProseLineFirstWhenBothProseAndTableChangedInOneOccurrence() {
    var diffWithProseAndTable =
        new Difference(
            "anx_I",
            Kind.CHANGED,
            new Sibling("anx_I", "annex", "ANNEX I"),
            new Element(
                "occurrence",
                Map.of("eId", "anx_I"),
                List.of(
                    new Element(
                        "p",
                        Map.of(),
                        List.of(
                            new Element(
                                "diff:ins",
                                Map.of(),
                                List.of(new Element("t", Map.of("v", "New intro"), List.of(), "")),
                                "")),
                        "")),
                ""),
            2,
            0,
            Difference.Where.outermost(),
            Difference.Before.nothing(),
            Difference.Tags.none(),
            null,
            List.of());
    var proseStep = step(Modification.AMENDED, A2026_449);
    var cell =
        new Attributed.CellAttribution(
            "t0-r1",
            "t0-r1-c1",
            "Ethephon",
            Difference.CellChange.CELL,
            Kind.CHANGED,
            Attributed.Made.by(
                new MadeBy.BySteps(Attribution.inSteps(List.of(proseStep)), List.of())));
    var attributed =
        new Attributed(
            diffWithProseAndTable,
            Attributed.Made.by(
                new MadeBy.BySteps(Attribution.inSteps(List.of(proseStep)), List.of())),
            List.of(cell));

    var sidenote = SidenoteView.of(AVSEC, attributed, null, TODAY, Language.ENG, CITE);

    assertThat(text(sidenote.made())).isEqualTo("Amended by 2026/449");
    assertThat(sidenote.cells()).hasSize(1);
    assertThat(text(sidenote.cells().getFirst().made())).isEqualTo("Ethephon · 2026/449");
  }

  @Test
  void aTableChangeThatDoesNotApplyYetGivesTheSidenoteItsWarningOnTheCellLine() {
    var cell =
        cellLine(
            Kind.CHANGED,
            new MadeBy.BySteps(
                Attribution.inSteps(List.of(step(Modification.REPLACED, A2026_449))), List.of()));
    var attributed =
        new Attributed(
                difference(Kind.CHANGED),
                Attributed.Made.by(
                    new MadeBy.BySteps(
                        Attribution.inSteps(List.of(step(Modification.REPLACED, A2026_449))),
                        List.of())),
                List.of(cell),
                true)
            .notApplyingYet(A2026_449, LocalDate.of(2026, 12, 1));

    var sidenote = SidenoteView.of(AVSEC, attributed, null, TODAY, Language.ENG, CITE);

    assertThat(sidenote.warns()).isTrue();
    assertThat(sidenote.prospective()).isNull();
    assertThat(text(sidenote.cells().getFirst().prospective()))
        .isEqualTo("2026/449 does not apply yet on 1 December 2026");
  }

  @Test
  void aTableChangeWhoseActIsOnNoCellLineSaysItOnTheTopLine() {
    var cell =
        cellLine(
            Kind.CHANGED,
            new MadeBy.BySteps(
                Attribution.inSteps(List.of(step(Modification.REPLACED, A2019_1583))), List.of()));
    var attributed =
        new Attributed(
                difference(Kind.CHANGED),
                Attributed.Made.by(
                    new MadeBy.BySteps(
                        Attribution.inSteps(List.of(step(Modification.REPLACED, A2019_1583))),
                        List.of())),
                List.of(cell),
                true)
            .notApplyingYet(A2026_449, LocalDate.of(2026, 12, 1));

    var sidenote = SidenoteView.of(AVSEC, attributed, null, TODAY, Language.ENG, CITE);

    assertThat(sidenote.warns()).isTrue();
    assertThat(text(sidenote.prospective()))
        .isEqualTo("2026/449 does not apply yet on 1 December 2026");
  }

  @Test
  void aRowThatNoActIsNamedForSaysWhatHappenedToTheRow() {
    var row = cellLine(Kind.INSERTED, new MadeBy.NotSaid(Modification.INSERTED));
    var attributed =
        new Attributed(
            difference(Kind.CHANGED),
            Attributed.Made.by(new MadeBy.NotSaid(Modification.AMENDED)),
            List.of(row),
            true);

    var sidenote = SidenoteView.of(AVSEC, attributed, null, TODAY, Language.ENG, CITE);

    assertThat(text(sidenote.cells().getFirst().made()))
        .contains("inserted")
        .doesNotContain("amended");
  }

  @Test
  void oneLineNamesOrCountsTheCellsAndTheRowsThatTheSameActsMade() {
    var replaced = Attribution.inSteps(List.of(step(Modification.REPLACED, A2017_815)));
    var sidenote =
        tableSidenote(
            place(
                "t0-r1", null, Difference.CellChange.WHOLE_ROW, Kind.DELETED, replaced, List.of()),
            place(
                "t0-r2", null, Difference.CellChange.WHOLE_ROW, Kind.DELETED, replaced, List.of()),
            place(
                "t0-r3",
                null,
                Difference.CellChange.WHOLE_ROW,
                Kind.INSERTED,
                replaced,
                List.of()));

    assertThat(sidenote.cells()).hasSize(1);
    assertThat(sidenote.cells().getFirst().cellIds()).containsExactly("t0-r1", "t0-r2", "t0-r3");
    assertThat(text(sidenote.cells().getFirst().made()))
        .isEqualTo("2 rows deleted, 1 row inserted · 2017/815");

    var a = place("t0-r1-c1", "A", Difference.CellChange.CELL, Kind.CHANGED, replaced, List.of());
    var b = place("t0-r1-c2", "B", Difference.CellChange.CELL, Kind.INSERTED, replaced, List.of());
    var c = place("t0-r2-c3", "C", Difference.CellChange.CELL, Kind.CHANGED, replaced, List.of());
    var d = place("t0-r2-c4", "D", Difference.CellChange.CELL, Kind.CHANGED, replaced, List.of());

    assertThat(text(tableSidenote(a, b, c).cells().getFirst().made()))
        .isEqualTo("A, B, C · 2017/815");
    assertThat(text(tableSidenote(a, b, c, d).cells().getFirst().made()))
        .isEqualTo("3 cells changed, 1 cell inserted · 2017/815");

    var sameColumn =
        tableSidenote(
            place("t0-r1-c1", "A", Difference.CellChange.CELL, Kind.CHANGED, replaced, List.of()),
            place("t0-r2-c1", "A", Difference.CellChange.CELL, Kind.CHANGED, replaced, List.of()));
    assertThat(text(sameColumn.cells().getFirst().made())).isEqualTo("2 cells changed · 2017/815");
  }

  @Test
  void keepsALineForEachDayFromWhichTheSameActApplies() {
    var replaced = Attribution.inSteps(List.of(step(Modification.REPLACED, A2017_815)));
    var june = List.of(from(A2017_815, LocalDate.of(2017, 6, 1), false, List.of()));
    var september = List.of(from(A2017_815, LocalDate.of(2017, 9, 1), false, List.of()));
    var sidenote =
        tableSidenote(
            place("t0-r1", null, Difference.CellChange.WHOLE_ROW, Kind.INSERTED, replaced, june),
            place("t0-r2", null, Difference.CellChange.WHOLE_ROW, Kind.INSERTED, replaced, june),
            place(
                "t0-r3",
                null,
                Difference.CellChange.WHOLE_ROW,
                Kind.INSERTED,
                replaced,
                september));

    assertThat(sidenote.cells())
        .extracting(SidenoteView.CellNote::cellIds)
        .containsExactly(List.of("t0-r1", "t0-r2"), List.of("t0-r3"));
  }

  @Test
  void keepsALineForTheCellThatDoesNotApplyYet() {
    var replaced = Attribution.inSteps(List.of(step(Modification.REPLACED, A2026_449)));
    var applying =
        place("t0-r1-c1", "A", Difference.CellChange.CELL, Kind.CHANGED, replaced, List.of());
    var later =
        new Attributed.CellAttribution(
            "t0-r2",
            "t0-r2-c1",
            "A",
            Difference.CellChange.CELL,
            Kind.CHANGED,
            new Attributed.Made(
                new MadeBy.BySteps(replaced, List.of()),
                new Attributed.NotApplying(A2026_449, LocalDate.of(2026, 12, 1))));

    var sidenote = tableSidenote(applying, later);

    assertThat(sidenote.cells()).hasSize(2);
    assertThat(sidenote.cells().getFirst().prospective()).isNull();
    assertThat(text(sidenote.cells().get(1).prospective()))
        .isEqualTo("2026/449 does not apply yet on 1 December 2026");
  }

  @Test
  void warnsOfAChangeThatDidNotApplyYetOnTheLaterDay() {
    var sidenote =
        RecordedComparison.of(
                "/eli/reg/2018/1862/eng/compare",
                "32018R1862",
                LocalDate.of(2021, 8, 3),
                LocalDate.of(2022, 8, 1))
            .differencesView()
            .expectFirst("#difference-6 > aside.sidenote");
    var applying =
        RecordedComparison.marchToOctober()
            .differencesView()
            .expectFirst("#difference-1 > aside.sidenote");

    assertThat(sidenote.expectFirst("span.named").text()).isEqualTo("Paragraph 1");
    assertThat(sidenote.attr("data-kind")).isEqualTo("changed");
    assertThat(sidenote.attr("data-tone")).isEqualTo("warn");
    assertThat(sidenote.select("> span.prospective").eachText())
        .containsExactly("2022/1190 did not apply yet on 1 August 2022");
    assertThat(applying.hasAttr("data-tone")).isFalse();
    assertThat(applying.select("span.prospective")).isEmpty();
  }

  @Test
  void namesTheOccurrenceOnlyWhereItHasANumberAndNotInTheSynopsis() {
    var avsec = RecordedComparison.marchToOctober();
    var deletedSubparagraph =
        RecordedComparison.of(
                "/eli/dir/2013/36/eng/compare",
                "32013L0036",
                LocalDate.of(2025, 1, 17),
                LocalDate.of(2026, 1, 11))
            .differencesView()
            .expectFirst("#difference-89 > aside.sidenote");
    var synopsis = avsec.synopsisView().expectFirst("#difference-1 > div.what");

    assertThat(avsec.differencesView().select("#difference-1 > aside.sidenote span.named").text())
        .isEqualTo("Point 8.1.2.3(c)");
    assertThat(synopsis.select("aside.sidenote")).hasSize(1);
    assertThat(synopsis.select("span.named")).isEmpty();
    assertThat(deletedSubparagraph.text()).contains("Deleted by 2024/1619");
    assertThat(deletedSubparagraph.select("span.named")).isEmpty();
  }

  /** Returns the sidenote of a difference that changed only in a table, in {@code places}. */
  private static SidenoteView tableSidenote(Attributed.CellAttribution... places) {
    return SidenoteView.of(
        AVSEC,
        new Attributed(
            difference(Kind.CHANGED),
            Attributed.Made.by(new MadeBy.NotSaid(Modification.AMENDED)),
            Arrays.asList(places),
            true),
        null,
        TODAY,
        Language.ENG,
        CITE);
  }

  /** A changed cell or row of a table, with who made it and from when it applies. */
  private static Attributed.CellAttribution place(
      String id,
      @Nullable String column,
      Difference.CellChange change,
      Kind kind,
      Attribution attribution,
      List<Applicability> applies) {
    var row = id.contains("-c") ? id.substring(0, id.lastIndexOf("-c")) : id;
    return new Attributed.CellAttribution(
        row,
        id,
        column,
        change,
        kind,
        Attributed.Made.by(new MadeBy.BySteps(attribution, applies)));
  }

  /** A line of a whole row of a table, with the kind of its change and who made it. */
  private static Attributed.CellAttribution cellLine(Kind kind, MadeBy made) {
    return new Attributed.CellAttribution(
        "t0-r3", "t0-r3", null, Difference.CellChange.WHOLE_ROW, kind, Attributed.Made.by(made));
  }

  /** Returns the sidenote of a changed difference that the acts of {@code attribution} made. */
  private static SidenoteView sidenote(Attribution attribution, @Nullable ActIdentifier only) {
    return SidenoteView.of(
        AVSEC,
        new Attributed(
            difference(Kind.CHANGED),
            Attributed.Made.by(new MadeBy.BySteps(attribution, List.of())),
            List.of()),
        only,
        TODAY,
        Language.ENG,
        CITE);
  }

  /** Returns the sidenote of a changed difference that the act of {@code step} made. */
  private static SidenoteView sidenote(Attribution.Step step, Applicability applies) {
    return SidenoteView.of(
        AVSEC,
        new Attributed(
            difference(Kind.CHANGED),
            Attributed.Made.by(
                new MadeBy.BySteps(Attribution.inSteps(List.of(step)), List.of(applies))),
            List.of()),
        null,
        TODAY,
        Language.ENG,
        CITE);
  }

  private static Attribution.Step step(Modification modification, ActIdentifier... acts) {
    return new Attribution.Step(
        version("02015R1998-20260322"), Arrays.asList(acts), modification, Set.of());
  }

  /** Returns that {@code act} applies from {@code day}, as Article 2 of it sets. */
  private static Applicability from(
      ActIdentifier act, LocalDate day, boolean entryIntoForce, List<ActIdentifier> amendedBy) {
    return new Applicability.Applies(
        act,
        new Applying.From(day, entryIntoForce, List.of()),
        List.of(article("2")),
        amendedBy,
        List.of());
  }

  private static ActDate.Provision article(String number) {
    return new ActDate.Provision(ActDate.Provision.Type.ARTICLE, number);
  }

  private static Difference difference(Kind kind) {
    var eId = "anx/pnt_8.1.2.3/pnt_c";
    return new Difference(
        eId,
        kind,
        new Sibling(eId, "point", ""),
        new Element("occurrence", Map.of("eId", eId), List.of(), ""),
        0,
        0,
        Difference.Where.outermost(),
        Difference.Before.nothing(),
        Difference.Tags.none(),
        null,
        List.of());
  }

  private static Version version(String celex) {
    return AVSEC.timeline().versions().stream()
        .filter(v -> v.celex().equals(celex))
        .findFirst()
        .orElseThrow();
  }

  /** Returns {@code message} as the page says it, without the arrow of a link that leaves. */
  private static String text(@Nullable Message message) {
    var said = Jsoup.parseBodyFragment(html(message));
    said.select("a > span").remove();
    return said.text();
  }

  /** Returns the links of {@code message}, in their order. */
  private static List<org.jsoup.nodes.Element> links(Message message) {
    return Jsoup.parseBodyFragment(html(message)).select("a");
  }

  private static String html(@Nullable Message message) {
    assertThat(message).isNotNull();
    return Rendering.said(Words.in(Locale.UK), message);
  }
}
