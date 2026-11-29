// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Inclusions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Place;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Applicability;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attribution;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.CellChange;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.OccurrenceTables;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Table;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.TableCell;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.TableRow;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Tag;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Modification;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.WhoMadeAChange;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.Outlines;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * The steps of the rules about which acts made a difference, and in which steps. The difference is
 * the one that the Differ finds between the converter's sample texts of the comparison ({@link
 * Comparing}), with Cellar's recorded amendments of its occurrence. The steps reach the domain
 * only: {@link Attribution}, {@link Differ} and the catalogue's acts.
 */
public class MadeBySteps {
  private final Comparing comparing;

  private @Nullable Difference difference;
  private @Nullable Set<LocalDate> built;
  private @Nullable Version appeared;
  private List<Amendment> amendments = List.of();
  private List<Amendment> removals = List.of();
  private Attribution attribution = Attribution.NONE;
  private List<WhoMadeAChange.StepTables> tableSteps = List.of();
  private List<WhoMadeAChange.CellStep> cell1Steps = List.of();
  private List<WhoMadeAChange.CellStep> cell2Steps = List.of();
  private Attribution cell1Attribution = Attribution.NONE;
  private Attribution cell2Attribution = Attribution.NONE;
  private @Nullable Version stepFrom;
  private @Nullable Version stepTo;

  public MadeBySteps(Comparing comparing) {
    this.comparing = comparing;
  }

  @Given("the difference at the {word} {place}")
  public void difference(String kind, Place place) {
    var earlier = Occurrences.of(comparing.earlier());
    var later = Occurrences.of(comparing.later());
    var expected = Kind.valueOf(kind.toUpperCase(Locale.ROOT));
    var eId = Comparing.eId(place, expected == Kind.DELETED ? earlier : later);
    var found =
        Differ.differences(comparing.earlier(), comparing.later()).differences().stream()
            .filter(each -> each.eId().equals(eId))
            .findFirst()
            .orElseThrow(() -> new AssertionError("No difference at " + place.words()));
    assertThat(found.kind()).as(place.words()).isEqualTo(expected);
    difference = found;
    var amended =
        comparing
            .act()
            .amended(
                comparing.from(),
                comparing.to(),
                Outlines.of(comparing.earlier()).eIds(),
                Outlines.of(comparing.later()).eIds(),
                Language.ENG);
    amendments = WhoMadeAChange.amendmentsAroundAndInside(amended, found);
    removals = Attribution.removalsOf(amended, found);
  }

  @When("the reader asks which acts made the change")
  public void whoMadeIt() {
    attribution =
        Attribution.of(
            comparing.act(),
            Inclusions.listed(comparing.act().timeline()),
            comparing.from(),
            comparing.to(),
            Objects.requireNonNull(difference, "no difference given"),
            amendments,
            removals);
  }

  @Then("the tags of the difference are")
  public void theTagsOfTheDifferenceAre(List<Types.TagRow> rows) {
    var later = Occurrences.of(comparing.later());
    assertThat(Objects.requireNonNull(difference, "no difference given").tags())
        .containsExactlyElementsOf(
            rows.stream()
                .map(row ->
                    new Difference.Tag(
                        row.act().celex(),
                        row.modification(),
                        row.takenFrom() == null
                            ? null
                            : Comparing.eId(Objects.requireNonNull(row.takenFrom()), later)))
                .toList());
  }

  @Then("the difference has no tags")
  public void theDifferenceHasNoTags() {
    assertThat(Objects.requireNonNull(difference, "no difference given").tags()).isEmpty();
  }

  @Then("the sidenote shows these steps")
  public void theStepsAre(List<Types.StepRow> rows) {
    assertThat(
            attribution.steps().stream()
                .map(step ->
                    new Types.StepRow(step.version().date(), step.modification(), step.acts()))
                .toList())
        .containsExactlyElementsOf(rows);
  }

  @Given("the viewer built only the texts of {days}")
  public void onlyBuilt(List<LocalDate> days) {
    built = Set.copyOf(days);
  }

  @When("the reader asks where the change first appears")
  public void whereItAppears() {
    var eId = Objects.requireNonNull(difference, "no difference given").eId();
    appeared =
        WhoMadeAChange.firstTextWithTheChange(
                comparing.act().timeline(),
                comparing.from(),
                comparing.to(),
                Set.of(eId),
                this::differing)
            .get(eId);
  }

  @Then("the sidenote names no act")
  public void noActIsNamed() {
    assertThat(attribution.steps()).isEmpty();
    assertThat(
            WhoMadeAChange.noActNamed(
                Inclusions.listed(comparing.act().timeline()), comparing.from(), comparing.to()))
        .isEmpty();
  }

  @Then("it first appears in the text of {day}, which consolidates {acts}")
  public void firstAppearsIn(LocalDate day, List<ActIdentifier> acts) {
    var version = Objects.requireNonNull(appeared, "the change appears in no text");
    assertThat(version.date()).isEqualTo(day);
    assertThat(
            Inclusions.listed(comparing.act().timeline()).of(version).stream()
                .map(ActIdentifier::cited)
                .toList())
        .isEqualTo(acts.stream().map(ActIdentifier::cited).toList());
  }

  /**
   * Returns the eIds of the differences between the text of the version before {@code version} and
   * its own text, or empty if the two texts are not both built. A text is built if the converter
   * has its sample text, and if the scenario does not limit the built texts to others.
   */
  private Optional<Set<String>> differing(Version version) {
    return comparing
        .act()
        .timeline()
        .predecessor(version)
        .filter(this::isBuilt)
        .filter(before -> isBuilt(version))
        .map(before ->
            Differ.differences(Comparing.text(before), Comparing.text(version))
                .differences()
                .stream()
                .map(Difference::eId)
                .collect(Collectors.toSet()));
  }

  private boolean isBuilt(Version version) {
    return (built == null || built.contains(version.date())) && Comparing.hasText(version);
  }

  @Then("the sidenote does not name {act}")
  public void notNamed(ActIdentifier act) {
    assertThat(attribution.acts()).doesNotContain(act);
  }

  @Then("the sidenote names {act} for its part that applies from {day}")
  public void namedForItsPart(ActIdentifier act, LocalDate day) {
    var step =
        attribution.steps().stream()
            .filter(each -> each.acts().contains(act))
            .findFirst()
            .orElseThrow(() -> new AssertionError(act.cited() + " is not named"));
    assertThat(step.forPart()).contains(act);
    var applicability =
        Applicability.of(
                comparing.act(),
                Inclusions.listed(comparing.act().timeline()),
                comparing.from(),
                comparing.to(),
                act,
                amendments,
                true)
            .orElseThrow();
    assertThat(applicability)
        .isInstanceOfSatisfying(
            Applicability.Applies.class,
            applies ->
                assertThat(applies.applying())
                    .isInstanceOfSatisfying(
                        Applying.From.class, from -> assertThat(from.day()).isEqualTo(day)));
  }

  @Given("two steps of {act} where an inserted row shifts row {int} to row {int}")
  public void stepsWithShiftedRow(ActIdentifier actId, int wasRow, int isRow) {
    comparing.comparison(actId, LocalDate.of(2020, 7, 2), LocalDate.of(2021, 12, 31));
    var s0 = stepVersion(LocalDate.of(2020, 7, 2));
    var s1 = stepVersion(LocalDate.of(2021, 3, 15));
    var s2 = stepVersion(LocalDate.of(2021, 12, 31));
    var t1 =
        stepTable(
            s0,
            s1,
            new TableRow(
                wasRow,
                wasRow,
                Kind.CHANGED,
                -1,
                List.of(),
                List.of(),
                List.of(
                    new TableCell(
                        1,
                        1,
                        -1,
                        Kind.CHANGED,
                        CellChange.CELL,
                        "Ethephon",
                        List.of(new Tag("32019R0413", Modification.REPLACED, null)),
                        List.of()))));
    var t2 =
        stepTable(
            s1,
            s2,
            new TableRow(1, -1, Kind.INSERTED, -1, List.of(), List.of(), List.of()),
            new TableRow(
                isRow,
                wasRow,
                Kind.CHANGED,
                -1,
                List.of(),
                List.of(),
                List.of(
                    new TableCell(
                        1,
                        1,
                        -1,
                        Kind.CHANGED,
                        CellChange.CELL,
                        "Ethephon",
                        List.of(new Tag("32019R1583", Modification.REPLACED, null)),
                        List.of()))));
    tableSteps = List.of(t1, t2);
    stepFrom = s0;
    stepTo = s2;
  }

  @When("the reader traces the changed cell at row {int} and column {int}")
  public void traceChangedCell(int row, int col) {
    var cellSteps =
        WhoMadeAChange.tableCellSteps(
            "anx",
            0,
            row,
            col,
            false,
            Kind.CHANGED,
            List.of(),
            List.of(),
            tableSteps,
            Objects.requireNonNull(stepFrom),
            Objects.requireNonNull(stepTo));
    cell1Attribution =
        WhoMadeAChange.actsOfATableCell(
                comparing.act(), Inclusions.listed(comparing.act().timeline()), "anx", cellSteps)
            .attribution();
  }

  @Then("the cell steps show")
  public void cellStepsShow(List<Types.StepRow> rows) {
    assertStepRows(cell1Attribution, rows);
  }

  @Given(
      "two steps of {act} where a renamed column replaces column {int} without a marker on the old"
          + " column")
  public void stepsWithRenamedColumn(ActIdentifier actId, int col) {
    comparing.comparison(actId, LocalDate.of(2020, 7, 2), LocalDate.of(2021, 12, 31));
    var s0 = stepVersion(LocalDate.of(2020, 7, 2));
    var s1 = stepVersion(LocalDate.of(2021, 3, 15));
    var s2 = stepVersion(LocalDate.of(2021, 12, 31));
    var t1 =
        stepTable(
            s0,
            s1,
            new TableRow(
                1,
                1,
                Kind.CHANGED,
                -1,
                List.of(),
                List.of(),
                List.of(
                    new TableCell(
                        col,
                        col,
                        -1,
                        Kind.CHANGED,
                        CellChange.CELL,
                        "Metalaxyl",
                        List.of(new Tag("32019R0413", Modification.REPLACED, null)),
                        List.of()))));
    var t2 =
        stepTable(
            s1,
            s2,
            new TableRow(
                1,
                1,
                Kind.CHANGED,
                -1,
                List.of(),
                List.of(),
                List.of(
                    new TableCell(
                        -1,
                        col,
                        col,
                        Kind.DELETED,
                        CellChange.CELL,
                        "Metalaxyl",
                        List.of(),
                        List.of()),
                    new TableCell(
                        col,
                        -1,
                        -1,
                        Kind.INSERTED,
                        CellChange.CELL,
                        "Picloram",
                        List.of(new Tag("32019R1583", Modification.INSERTED, null)),
                        List.of()))));
    tableSteps = List.of(t1, t2);
    stepFrom = s0;
    stepTo = s2;
  }

  @When("the reader traces the new column cell and the removed column cell at row {int}")
  public void traceRenamedColumnCells(int row) {
    var included = Inclusions.listed(comparing.act().timeline());
    var newSteps =
        WhoMadeAChange.tableCellSteps(
            "anx",
            0,
            row,
            1,
            false,
            Kind.INSERTED,
            List.of(),
            List.of(),
            tableSteps,
            Objects.requireNonNull(stepFrom),
            Objects.requireNonNull(stepTo));
    var oldSteps =
        WhoMadeAChange.tableCellSteps(
            "anx",
            0,
            row,
            1,
            true,
            Kind.DELETED,
            List.of(),
            List.of(),
            List.of(tableSteps.get(1)),
            stepTablesFrom(tableSteps.get(1)),
            Objects.requireNonNull(stepTo));
    cell1Attribution =
        WhoMadeAChange.actsOfATableCell(comparing.act(), included, "anx", newSteps).attribution();
    cell2Attribution =
        WhoMadeAChange.actsOfATableCell(comparing.act(), included, "anx", oldSteps).attribution();
  }

  @Then("the new cell shows these steps")
  public void newCellShows(List<Types.StepRow> rows) {
    assertStepRows(cell1Attribution, rows);
  }

  @Then("the removed cell names no act from tags")
  public void removedCellNoAct() {
    assertThat(cell2Attribution.acts()).isEmpty();
  }

  @Given("a table row in {act} of {day} where {act} tags cell {int} and {act} tags cell {int}")
  public void rowWithSeparateCellTags(
      ActIdentifier actId, LocalDate day, ActIdentifier a1, int c1, ActIdentifier a2, int c2) {
    var baseline = LocalDate.of(2021, 7, 1);
    comparing.comparison(actId, baseline, day);
    var from = stepVersion(baseline);
    var to = stepVersion(day);
    cell1Steps =
        List.of(
            new WhoMadeAChange.CellStep(
                from,
                to,
                Kind.CHANGED,
                List.of(new Tag(a1.celex(), Modification.REPLACED, null)),
                List.of()));
    cell2Steps =
        List.of(
            new WhoMadeAChange.CellStep(
                from,
                to,
                Kind.CHANGED,
                List.of(new Tag(a2.celex(), Modification.REPLACED, null)),
                List.of()));
  }

  @Given("a table cell in {act} of {day} where {act} and {act} both tag cell {int}")
  public void cellWithSharedTags(
      ActIdentifier actId, LocalDate day, ActIdentifier a1, ActIdentifier a2, int cellIdx) {
    var baseline = LocalDate.of(2021, 7, 1);
    comparing.comparison(actId, baseline, day);
    var from = stepVersion(baseline);
    var to = stepVersion(day);
    cell1Steps =
        List.of(
            new WhoMadeAChange.CellStep(
                from,
                to,
                Kind.CHANGED,
                List.of(
                    new Tag(a1.celex(), Modification.REPLACED, null),
                    new Tag(a2.celex(), Modification.REPLACED, null)),
                List.of()));
    cell2Steps = List.of();
  }

  @Given("an untagged table cell change in {act} between {day} and {day}")
  public void untaggedCellBetween(ActIdentifier actId, LocalDate fromDay, LocalDate toDay) {
    comparing.comparison(actId, fromDay, toDay);
    var from = stepVersion(fromDay);
    var to = stepVersion(toDay);
    cell1Steps = List.of(new WhoMadeAChange.CellStep(from, to, Kind.CHANGED, List.of(), List.of()));
    cell2Steps = List.of();
  }

  @When("the reader asks which acts made each cell")
  public void whoMadeEachCell() {
    var included = Inclusions.listed(comparing.act().timeline());
    cell1Attribution =
        WhoMadeAChange.actsOfATableCell(comparing.act(), included, "anx", cell1Steps).attribution();
    cell2Attribution =
        WhoMadeAChange.actsOfATableCell(comparing.act(), included, "anx", cell2Steps).attribution();
  }

  @Then("cell {int} names only {act} and cell {int} names only {act}")
  public void cellsNameOnly(int c1, ActIdentifier a1, int c2, ActIdentifier a2) {
    assertThat(cell1Attribution.acts()).containsExactly(a1);
    assertThat(cell2Attribution.acts()).containsExactly(a2);
  }

  @Then("cell {int} shows these steps")
  public void cell1ShowsSteps(int c1, List<Types.StepRow> rows) {
    assertStepRows(cell1Attribution, rows);
  }

  @Then("cell {int} names no act from tags")
  public void cell1NamesNoAct(int c1) {
    assertThat(cell1Attribution.acts()).isEmpty();
  }

  private Version stepVersion(LocalDate day) {
    return comparing.act().timeline().versions().stream()
        .filter(v -> v.date().equals(day))
        .findFirst()
        .orElseThrow();
  }

  private static WhoMadeAChange.StepTables stepTable(Version from, Version to, TableRow... rows) {
    return new WhoMadeAChange.StepTables(
        from,
        to,
        Map.of(
            "anx",
            new OccurrenceTables(
                "anx", Kind.CHANGED, List.of(new Table(0, 0, -1, List.of(), List.of(rows))))));
  }

  private static Version stepTablesFrom(WhoMadeAChange.StepTables s) {
    return s.from();
  }

  private static void assertStepRows(Attribution actual, List<Types.StepRow> rows) {
    assertThat(
            actual.steps().stream()
                .map(s -> new Types.StepRow(s.version().date(), s.modification(), s.acts()))
                .toList())
        .containsExactlyElementsOf(rows);
  }
}
