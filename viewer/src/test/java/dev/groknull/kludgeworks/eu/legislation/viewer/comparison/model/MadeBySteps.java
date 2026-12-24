// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Inclusions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Place;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.Citations;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Applicability;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attributed;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attribution;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.CellChange;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.OccurrenceTables;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.DifferenceId;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.MadeBy;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.StepTables;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.Asking;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.WhenItApplies;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.WhoMadeIt;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * The steps of the rules about which acts made a difference, and in which steps. The difference is
 * the one that the Differ finds between the converter's sample texts of the comparison ({@link
 * Comparing}), with Cellar's recorded amendments of its occurrence. The steps reach the domain
 * only: {@link Attribution}, {@link WhoMadeIt}, {@link Differ} and the catalogue's acts.
 */
public class MadeBySteps {
  private final Comparing comparing;
  private final OneActSteps oneActSteps;
  private final Citations citations;
  private final TheHistory history;
  private final TheVersions versions;
  private final WhoMadeIt who;
  private final WhenItApplies whenItApplies;
  private final Differ differ;

  private @Nullable Difference difference;
  private @Nullable Set<LocalDate> built;
  private @Nullable Version appeared;
  private List<Amendment> amendments = List.of();
  private List<Amendment> atAndAround = List.of();
  private Attribution attribution = Attribution.NONE;
  private @Nullable Attributed attributed;
  private List<Difference.Tag> rowTags = List.of();
  private List<MadeBy> said = List.of();

  public MadeBySteps(
      Comparing comparing,
      OneActSteps oneActSteps,
      Citations citations,
      TheHistory history,
      TheVersions versions,
      WhoMadeIt who,
      WhenItApplies whenItApplies,
      Differ differ) {
    this.comparing = comparing;
    this.oneActSteps = oneActSteps;
    this.citations = citations;
    this.history = history;
    this.versions = versions;
    this.who = who;
    this.whenItApplies = whenItApplies;
    this.differ = differ;
  }

  @Then("one of {acts} made {int} difference, and the data does not identify the act")
  public void madeByOneOf(List<ActIdentifier> acts, int count) {
    oneActSteps.madeByOneOf(acts, count);
  }

  @Given("the difference at the {word} {place}")
  public void difference(String kind, Place place) {
    var earlier = Comparing.occurrences(comparing.earlier());
    var later = Comparing.occurrences(comparing.later());
    var expected = Kind.valueOf(kind.toUpperCase(Locale.ROOT));
    var eId = Comparing.eId(place, expected == Kind.DELETED ? earlier : later);
    differenceAtOccurrence(kind, eId);
  }

  @Given("the {word} difference with eId {string}")
  public void differenceAtOccurrence(String kind, String eId) {
    var expected = Kind.valueOf(kind.toUpperCase(Locale.ROOT));
    var found =
        Comparing.keptDifferences(differ, comparing.earlier(), comparing.later())
            .differences()
            .stream()
            .filter(each -> each.eId().equals(eId) && each.kind() == expected)
            .findFirst()
            .orElseThrow(() -> new AssertionError("No " + kind + " difference at " + eId));
    difference = found;
    var amended =
        history.amended(
            comparing.act(),
            comparing.from(),
            comparing.to(),
            Comparing.tags(comparing.earlier()),
            Comparing.tags(comparing.later()),
            Language.ENG);
    amendments =
        who.amendmentsOf(
            amended,
            found,
            Comparing.tags(comparing.later()),
            Inclusions.listed(comparing.act().timeline()),
            comparing.from(),
            comparing.to());
    atAndAround = who.atAndAround(amended, found);
  }

  @When("the reader asks which acts made the change")
  public void whoMadeIt() {
    var found = Objects.requireNonNull(difference, "no difference given");
    attribution =
        who.of(
            comparing.act(),
            Inclusions.listed(comparing.act().timeline()),
            comparing.from(),
            comparing.to(),
            Asking.between(
                Inclusions.listed(comparing.act().timeline()), comparing.from(), comparing.to()),
            found.kind(),
            found.tags().later(),
            amendments,
            atAndAround);
  }

  @Then("the tags of the difference are")
  public void theTagsOfTheDifferenceAre(List<Types.TagRow> rows) {
    assertThat(Objects.requireNonNull(difference, "no difference given").tags().later())
        .containsExactlyElementsOf(tags(rows));
  }

  /**
   * Reads the tags of the row {@code row} of the first table of the difference, a row that the
   * later text has: row 1 is the first {@code tr} of the table. The facts are those of the
   * difference: the tags on the row, in each of its cells that differ, on its table, and of the
   * occurrence outside its tables.
   */
  @When("the reader asks for the tags of row {int}")
  public void tagsOfARow(int row) {
    var found = Objects.requireNonNull(difference, "no difference given");
    var table = found.tables().getFirst();
    var tr =
        table.rows().stream()
            .filter(each -> each.index().later() == row - 1)
            .findFirst()
            .orElseThrow(() -> new AssertionError("Row " + row + " does not differ"));
    rowTags = who.tagsOfACellOrARow(null, tr, table.tags(), found.tags().later());
  }

  /**
   * Checks the tags of the row, each one time. The tags of a cell can name an act and a
   * modification more than one time: for example, the cell in row 5, column 2 of annex point 1 of
   * 2018/2019 of 23 June 2025 has 2025/1088, replaced, two times.
   */
  @Then("the tags of the row are")
  public void theTagsOfTheRowAre(List<Types.TagRow> rows) {
    assertThat(rowTags.stream().distinct().toList()).containsExactlyElementsOf(tags(rows));
  }

  /** Returns the tags of {@code rows}. A place that a tag was taken from is in the later text. */
  private List<Difference.Tag> tags(List<Types.TagRow> rows) {
    var later = Comparing.occurrences(comparing.later());
    return rows.stream()
        .map(row ->
            new Difference.Tag(
                row.act().celex(),
                row.modification(),
                row.takenFrom() == null
                    ? null
                    : Comparing.eId(Objects.requireNonNull(row.takenFrom()), later)))
        .toList();
  }

  @Then("the difference has no tags")
  public void theDifferenceHasNoTags() {
    assertThat(Objects.requireNonNull(difference, "no difference given").tags().later()).isEmpty();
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

  @Given("the viewer made only the texts of {days}")
  public void onlyBuilt(List<LocalDate> days) {
    built = Set.copyOf(days);
  }

  @When("the reader asks where the change first appears")
  public void whereItAppears() {
    var id = DifferenceId.of(Objects.requireNonNull(difference, "no difference given"));
    appeared =
        who.firstTexts(
                versions.in(comparing.act(), Language.ENG).orElseThrow(),
                comparing.from(),
                comparing.to(),
                Set.of(id),
                this::differing)
            .get(id);
  }

  @Then("the sidenote names no act")
  public void noActIsNamed() {
    assertThat(attribution.steps()).isEmpty();
    var included = Inclusions.listed(comparing.act().timeline());
    var between = Asking.between(included, comparing.from(), comparing.to());
    assertThat(who.oneOf(included, comparing.from(), comparing.to(), between)).isEmpty();
  }

  @Then("it first appears in the text of {day}, which consolidates {acts}")
  public void firstAppearsIn(LocalDate day, List<ActIdentifier> acts) {
    var version = Objects.requireNonNull(appeared, "the change appears in no text");
    assertThat(version.date()).isEqualTo(day);
    assertThat(
            Inclusions.listed(comparing.act().timeline()).of(version).stream()
                .map(citations::cited)
                .toList())
        .containsExactlyElementsOf(acts.stream().map(citations::cited).toList());
  }

  @When("the reader asks what the sidenote says")
  public void whatTheSidenoteSays() {
    var found = Objects.requireNonNull(difference, "no difference given");
    said = List.of(madeBy(attribution, appeared, found.kind()));
  }

  /**
   * Asks what the sidenote says of each difference that the data names no act for. Each of them has
   * a first text, so only the rule the-acts-before-the-first-text keeps the sidenote from naming
   * it.
   */
  @When("the reader asks what the sidenote says of each of them")
  public void whatTheSidenoteSaysOfEach() {
    var unnamed = oneActSteps.unnamedDifferences();
    var firsts =
        who.firstTexts(
            versions.in(comparing.act(), Language.ENG).orElseThrow(),
            comparing.from(),
            comparing.to(),
            unnamed.stream()
                .map(each -> DifferenceId.of(each.difference()))
                .collect(Collectors.toSet()),
            this::differing);
    said =
        unnamed.stream()
            .map(each -> {
              var first = firsts.get(DifferenceId.of(each.difference()));
              assertThat(first).as("the first text of %s", each.difference().eId()).isNotNull();
              return madeBy(each.made().attribution(), first, each.difference().kind());
            })
            .toList();
  }

  private MadeBy madeBy(Attribution attribution, @Nullable Version first, Kind kind) {
    var included = Inclusions.listed(comparing.act().timeline());
    return who.madeBy(attribution, List.of(), first, included, who.modificationWithoutAnAct(kind));
  }

  @Then("the sidenote names the text of {day}")
  public void namesTheText(LocalDate day) {
    assertThat(said)
        .singleElement()
        .isInstanceOfSatisfying(
            MadeBy.Appeared.class, made -> assertThat(made.version().date()).isEqualTo(day));
  }

  @Then("the sidenote names the acts of which one made it, and no first text")
  public void namesTheCandidates() {
    assertThat(said)
        .isNotEmpty()
        .allSatisfy(made -> assertThat(made).isInstanceOf(MadeBy.ByCandidates.class));
  }

  @Then("the sidenote gives the word {modification} for the change")
  public void saysTheChangeIs(Modification modification) {
    assertThat(
            who.modificationWithoutAnAct(
                Objects.requireNonNull(difference, "no difference given").kind()))
        .isEqualTo(modification);
  }

  /**
   * Returns the identities of the differences between the text of the version before {@code
   * version} and its own text, or empty if the two texts are not both built. A text is built if the
   * converter has its sample text, and if the scenario does not limit the built texts to others.
   */
  private Optional<Set<DifferenceId>> differing(Version version) {
    return versions
        .in(comparing.act(), Language.ENG)
        .orElseThrow()
        .predecessor(version)
        .filter(this::isBuilt)
        .filter(before -> isBuilt(version))
        .map(before ->
            Comparing.keptDifferences(differ, Comparing.text(before), Comparing.text(version))
                .differences()
                .stream()
                .map(DifferenceId::of)
                .collect(Collectors.toSet()));
  }

  private boolean isBuilt(Version version) {
    return (built == null || built.contains(version.date())) && Comparing.hasText(version);
  }

  @Then("the difference is a change of {act}")
  public void changedBy(ActIdentifier act) {
    assertThat(attribution.acts()).containsExactly(act);
  }

  /**
   * Each deleted level of an annex in {@code levels} has the tags of {@code act}, which replaced
   * whole a level around it, and the sidenote names only {@code act}. A level is written "level 1
   * in level 1 of Attachment 3-B" or "level 2 of Attachment 6-F".
   */
  @Then("{act} deleted each of these levels, by its tag on the level around it")
  public void deletedByTheLevelAround(ActIdentifier act, List<String> levels) {
    var differences =
        Comparing.keptDifferences(differ, comparing.earlier(), comparing.later()).differences();
    var amended =
        history.amended(
            comparing.act(),
            comparing.from(),
            comparing.to(),
            Comparing.tags(comparing.earlier()),
            Comparing.tags(comparing.later()),
            Language.ENG);
    var included = Inclusions.listed(comparing.act().timeline());
    for (var level : levels) {
      var eId = levelOfAnAttachment(level);
      var found =
          differences.stream()
              .filter(each -> each.eId().equals(eId) && each.kind() == Kind.DELETED)
              .findFirst()
              .orElseThrow(() -> new AssertionError("No deleted " + level));
      assertThat(found.tags().later())
          .as(level)
          .isNotEmpty()
          .allSatisfy(tag -> {
            assertThat(tag.act()).isEqualTo(act.celex());
            assertThat(tag.modification()).isEqualTo(Modification.REPLACED);
            assertThat(eId).startsWith(Objects.requireNonNull(tag.in()) + "/");
          });
      var made =
          who.of(
              comparing.act(),
              included,
              comparing.from(),
              comparing.to(),
              Asking.between(included, comparing.from(), comparing.to()),
              found.kind(),
              found.tags().later(),
              who.amendmentsOf(
                  amended,
                  found,
                  Comparing.tags(comparing.later()),
                  included,
                  comparing.from(),
                  comparing.to()),
              who.atAndAround(amended, found));
      assertThat(made.acts()).as(level).containsExactly(act);
      assertThat(made.candidates()).as(level).isEmpty();
    }
  }

  /** Returns the eId of a level of an attachment of the annex, as the steps write it. */
  private static String levelOfAnAttachment(String words) {
    var nested = Pattern.compile("level (\\d+) in level (\\d+) of Attachment (\\S+)");
    var matcher = nested.matcher(words);
    if (matcher.matches()) {
      return "anx/level_ATTACHMENT-%s/level_%s/level_%s"
          .formatted(matcher.group(3), matcher.group(2), matcher.group(1));
    }
    matcher = Pattern.compile("level (\\d+) of Attachment (\\S+)").matcher(words);
    if (matcher.matches()) {
      return "anx/level_ATTACHMENT-%s/level_%s".formatted(matcher.group(2), matcher.group(1));
    }
    throw new AssertionError("Not a level of an attachment: " + words);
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
            .orElseThrow(() -> new AssertionError(citations.cited(act) + " is not named"));
    assertThat(step.forPart()).contains(act);
    var applicability =
        Asking.of(
                whenItApplies,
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

  @When("the reader asks which acts made each cell and row")
  public void whoMadeEachCell() {
    var found = Objects.requireNonNull(difference, "no difference given");
    attributed =
        Asking.attributed(
            who,
            comparing.act(),
            Inclusions.listed(comparing.act().timeline()),
            comparing.from(),
            comparing.to(),
            found,
            amendments,
            atAndAround,
            tableSteps());
  }

  @Then("the line of the occurrence shows these steps")
  public void occurrenceLine(List<Types.StepRow> rows) {
    assertStepRows(attributed().made().attribution(), rows);
  }

  @Then("the sidenote has no line for the occurrence")
  public void noOccurrenceLine() {
    assertThat(attributed().byCells()).isTrue();
  }

  @Then("the acts of the difference are in these steps")
  public void actsOfTheDifference(List<Types.StepRow> rows) {
    assertStepRows(attributed().made().attribution(), rows);
  }

  @Then("the line of the occurrence does not name {act}")
  public void occurrenceLineDoesNotName(ActIdentifier act) {
    assertThat(attributed().made().attribution().acts()).doesNotContain(act);
  }

  @Then("the cell in row {int}, column {int} shows these steps")
  public void cellShows(int row, int column, List<Types.StepRow> rows) {
    assertStepRows(line("t0-r" + (row - 1) + "-c" + (column - 1)).made().attribution(), rows);
  }

  @Then("the cell in row {int}, column {int} of table {int} shows these steps")
  public void cellOfTableShows(int row, int column, int table, List<Types.StepRow> rows) {
    assertStepRows(
        line("t" + (table - 1) + "-r" + (row - 1) + "-c" + (column - 1)).made().attribution(),
        rows);
  }

  @Then("row {int} shows these steps")
  public void rowShows(int row, List<Types.StepRow> rows) {
    assertStepRows(line("t0-r" + (row - 1)).made().attribution(), rows);
  }

  @Then("row {int} of table {int} shows these steps")
  public void rowOfTableShows(int row, int table, List<Types.StepRow> rows) {
    assertStepRows(line("t" + (table - 1) + "-r" + (row - 1)).made().attribution(), rows);
  }

  @Then("the deleted row {int} of table {int} shows these steps")
  public void deletedRowShows(int row, int table, List<Types.StepRow> rows) {
    assertStepRows(line("del-t" + (table - 1) + "-r" + (row - 1)).made().attribution(), rows);
  }

  @Then("the deleted cell in row {int}, column {int} shows these steps")
  public void deletedCellShows(int row, int column, List<Types.StepRow> rows) {
    assertStepRows(line("del-t0-r" + (row - 1) + "-c" + (column - 1)).made().attribution(), rows);
  }

  @Then("the line of row {int} names no act")
  public void rowNamesNoAct(int row) {
    assertThat(line("t0-r" + (row - 1)).made().attribution().steps()).isEmpty();
  }

  @Then("the line of row {int} says {modification}")
  public void rowSays(int row, Modification modification) {
    assertThat(who.modificationWithoutAnAct(line("t0-r" + (row - 1)).kind()))
        .isEqualTo(modification);
  }

  @Then("the line of the cell in row {int}, column {int} names no act")
  public void cellNamesNoAct(int row, int column) {
    assertThat(line("t0-r" + (row - 1) + "-c" + (column - 1)).made().attribution().steps())
        .isEmpty();
  }

  @Then("the line of the cell in row {int}, column {int} says {modification}")
  public void cellSays(int row, int column, Modification modification) {
    assertThat(who.modificationWithoutAnAct(line("t0-r" + (row - 1) + "-c" + (column - 1)).kind()))
        .isEqualTo(modification);
  }

  @Then("the acts of which one made the change of row {int} are {acts}")
  public void oneOfMadeTheRow(int row, List<ActIdentifier> acts) {
    assertThat(line("t0-r" + (row - 1)).made().attribution().candidates())
        .containsExactlyElementsOf(acts);
  }

  @Then("the row has no line for a cell")
  public void noCellLines() {
    assertThat(attributed().cells())
        .extracting(Attributed.CellAttribution::change)
        .containsOnly(CellChange.WHOLE_ROW);
  }

  /** The row {@code row} of the first table has a line, and no cell of the row has a line. */
  @Then("row {int} has no line for a cell")
  public void rowHasNoCellLines(int row) {
    var rowId = "t0-r" + (row - 1);
    line(rowId);
    assertThat(attributed().cells())
        .extracting(Attributed.CellAttribution::cellId)
        .noneMatch(id -> id.startsWith(rowId + "-c"));
  }

  @Then("the cell in row {int}, column {int} gets or loses its value")
  public void cellGetsOrLosesItsValue(int row, int column) {
    assertThat(changedCell(row, column).change()).isEqualTo(CellChange.VALUE);
  }

  @Then("the cell in row {int}, column {int} has a change of its words")
  public void cellWordsChange(int row, int column) {
    assertThat(changedCell(row, column).change()).isEqualTo(CellChange.CELL);
  }

  @Then("the different cells of row {int} are")
  public void cellsThatDiffer(int row, List<Map<String, String>> expected) {
    var found = Objects.requireNonNull(difference, "no difference given");
    var actual =
        found.tables().getFirst().rows().stream()
            .filter(each -> each.kind() == Kind.CHANGED && each.index().later() == row - 1)
            .flatMap(each -> each.cells().stream())
            .map(cell ->
                Map.of(
                    "earlier column", column(cell.index().earlier()),
                    "later column", column(cell.index().later()),
                    "change", cell.kind().name().toLowerCase(Locale.ROOT)))
            .toList();
    assertThat(actual).containsExactlyElementsOf(expected);
  }

  /** Returns the column of a cell at {@code index}, from 1, or "none". */
  private static String column(int index) {
    return index < 0 ? "none" : String.valueOf(index + 1);
  }

  /** The changed cell in {@code row} and {@code column} of the first table of the difference. */
  private Difference.TableCell changedCell(int row, int column) {
    var found = Objects.requireNonNull(difference, "no difference given");
    return found.tables().getFirst().rows().stream()
        .filter(each -> each.index().later() == row - 1)
        .flatMap(each -> each.cells().stream())
        .filter(each -> each.kind() == Kind.CHANGED && each.index().later() == column - 1)
        .findFirst()
        .orElseThrow(
            () -> new AssertionError("No changed cell in row " + row + ", column " + column));
  }

  private Attributed attributed() {
    return Objects.requireNonNull(attributed, "no cells attributed");
  }

  /** The line of the cell or the row {@code id} ({@code t0-r3-c1}, {@code t0-r3}). */
  private Attributed.CellAttribution line(String id) {
    var cells = attributed().cells();
    return cells.stream()
        .filter(each -> each.cellId().equals(id))
        .findFirst()
        .orElseThrow(() ->
            new AssertionError(
                "No line for "
                    + id
                    + ". The lines are "
                    + cells.stream().map(Attributed.CellAttribution::cellId).toList()));
  }

  /**
   * The tables of each step between the two texts: one step for each pair of consecutive texts that
   * the converter has, as the viewer compares them. Two consecutive versions have no steps.
   */
  private List<StepTables> tableSteps() {
    var timeline = versions.in(comparing.act(), Language.ENG).orElseThrow();
    if (timeline.predecessor(comparing.to()).equals(Optional.of(comparing.from()))) {
      return List.of();
    }
    var steps = new ArrayList<StepTables>();
    var previous = comparing.from();
    for (var version : timeline.versions()) {
      if (!version.date().isAfter(comparing.from().date())
          || version.date().isAfter(comparing.to().date())
          || !Comparing.hasText(version)) {
        continue;
      }
      var byEId =
          Comparing.keptDifferences(differ, Comparing.text(previous), Comparing.text(version))
              .differences()
              .stream()
              .filter(each -> !each.tables().isEmpty())
              .collect(
                  Collectors.toMap(
                      Difference::eId,
                      each ->
                          new OccurrenceTables(
                              each.eId(), each.kind(), each.tags().later(), each.tables())));
      steps.add(new StepTables(previous, version, byEId));
      previous = version;
    }
    return List.copyOf(steps);
  }

  private static void assertStepRows(Attribution actual, List<Types.StepRow> rows) {
    assertThat(
            actual.steps().stream()
                .map(s -> new Types.StepRow(s.version().date(), s.modification(), s.acts()))
                .toList())
        .containsExactlyElementsOf(rows);
  }
}
