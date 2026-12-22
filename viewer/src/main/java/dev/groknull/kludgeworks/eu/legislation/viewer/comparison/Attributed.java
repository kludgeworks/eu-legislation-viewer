// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Inclusions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Prospective;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.CellChange;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Table;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.TableCell;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.TableRow;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.WhoMadeAChange.CellInAStep;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.WhoMadeAChange.StepTables;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * A difference with who made it, and from when the change of each of its acts applies. The sidenote
 * of the difference says it in words.
 *
 * @param difference the difference
 * @param made who made it, and from when the change of each act applies
 * @param cells per-cell and per-row attributions for differing tables in this difference, in table,
 *     row and column order
 */
@ValueObject
public record Attributed(Difference difference, Made made, List<CellAttribution> cells) {

  public Attributed {
    cells = List.copyOf(cells);
  }

  /**
   * Who made a difference, or the change of a cell or a row of a table, and from when the change of
   * each act applies.
   *
   * @param attribution who made it ({@link Attribution#of}). {@link Attribution#NONE} where no act
   *     is named.
   * @param applies from when the change of each act of {@code attribution} applies ({@link
   *     Applicability}), in the order of its steps, or of its candidates. An act whose date is not
   *     known has no entry.
   * @param appeared the text where the change first appears, where no act is named ({@link
   *     WhoMadeAChange#firstTextWithTheChange}). Null where an act is named, or where nothing shows
   *     where it appears.
   * @param notApplying the act whose change does not apply on the later day of the comparison yet,
   *     a prospective amendment. Null where each change applies.
   */
  @ValueObject
  public record Made(
      Attribution attribution,
      List<Applicability> applies,
      @Nullable Appeared appeared,
      @Nullable NotApplying notApplying) {
    public Made {
      applies = List.copyOf(applies);
    }

    /** Returns who made it only, by {@code attribution}. */
    public static Made by(Attribution attribution) {
      return new Made(attribution, List.of(), null, null);
    }

    /** Returns this with the change of {@code act}, which does not apply on {@code day} yet. */
    Made notApplyingYet(ActIdentifier act, LocalDate day) {
      return new Made(attribution, applies, appeared, new NotApplying(act, day));
    }
  }

  /**
   * Attribution for one changed cell or whole row of a table in a difference.
   *
   * @param rowId shared-text row id ({@code t{t}-r{r}} or {@code del-t{t}-r{r}})
   * @param cellId shared-text cell or row id matching {@code data-cell} ({@code t{t}-r{r}-c{c}},
   *     {@code del-t{t}-r{r}-c{c}}, {@code t{t}-r{r}}, or {@code del-t{t}-r{r}})
   * @param column resolved column header wording, or null if none (for example, whole row)
   * @param change whether it is a cell change, blank-value change, or whole row
   * @param kind whether the later text inserted the cell or the row, deleted it, or changed it
   * @param made who made the change of this cell or row, and from when the change of each act
   *     applies
   */
  @ValueObject
  public record CellAttribution(
      String rowId,
      String cellId,
      @Nullable String column,
      CellChange change,
      Kind kind,
      Made made) {

    CellAttribution notApplyingYet(ActIdentifier act, LocalDate day) {
      return new CellAttribution(
          rowId, cellId, column, change, kind, made.notApplyingYet(act, day));
    }
  }

  /**
   * The text where a change that no act is known to have made first appears.
   *
   * @param version the version of the text
   * @param consolidates the acts that the version includes ({@link Inclusions#of})
   */
  @ValueObject
  public record Appeared(Version version, List<ActIdentifier> consolidates) {
    public Appeared {
      consolidates = List.copyOf(consolidates);
    }
  }

  /**
   * A change that does not apply on the later day of the comparison yet.
   *
   * @param act the act of the change
   * @param day the later day of the comparison
   */
  @ValueObject
  public record NotApplying(ActIdentifier act, LocalDate day) {}

  /**
   * Returns who made {@code difference} in the comparison of the version {@code from} of {@code
   * act} with the version {@code to}, and from when the change of each of its acts applies.
   *
   * @param included the acts that each version includes: Cellar's lists, and the acts that the
   *     built texts tag first
   * @param amendments Cellar's amendments of the occurrence, by the acts between the two versions
   *     ({@link Attribution#amendmentsOf})
   * @param removals Cellar's amendments that take the occurrence out of the text ({@link
   *     Attribution#removalsOf})
   * @param versions the rules of the versions of the act
   */
  public static Attributed of(
      Act act,
      Inclusions included,
      Version from,
      Version to,
      Difference difference,
      List<Amendment> amendments,
      List<Amendment> removals,
      TheVersions versions) {
    return of(act, included, from, to, difference, amendments, removals, List.of(), versions);
  }

  /**
   * Returns who made {@code difference} in the comparison of {@code from} with {@code to}, tracing
   * any differing tables step by step across {@code tableSteps} using {@code (difference eId, cell
   * position)}.
   */
  public static Attributed of(
      Act act,
      Inclusions included,
      Version from,
      Version to,
      Difference difference,
      List<Amendment> amendments,
      List<Amendment> removals,
      List<StepTables> tableSteps,
      TheVersions versions) {
    var cells =
        difference.tables().isEmpty()
            ? List.<CellAttribution>of()
            : resolveCells(
                new CellFacts(
                    act, included, from, to, difference, amendments, tableSteps, versions));

    if (difference.tables().isEmpty() || difference.proseEdited()) {
      var attribution =
          Attribution.of(
              act,
              included,
              from,
              to,
              difference.kind(),
              difference.tags().later(),
              amendments,
              removals,
              versions);
      var applies = appliesFor(act, included, from, to, attribution, amendments);
      return new Attributed(
          difference, new Attributed.Made(attribution, applies, null, null), cells);
    }

    var aggregated = aggregateCellAttribution(cells, included, difference.kind());
    if (!aggregated.steps().isEmpty() || !aggregated.candidates().isEmpty()) {
      var applies = appliesFor(act, included, from, to, aggregated, List.of());
      return new Attributed(
          difference, new Attributed.Made(aggregated, applies, null, null), cells);
    }
    var earliestAppeared =
        cells.stream()
            .map(cell -> cell.made().appeared())
            .filter(Objects::nonNull)
            .min(Comparator.comparing(a -> a.version().date()))
            .orElse(null);
    return new Attributed(
        difference,
        new Attributed.Made(Attribution.NONE, List.of(), earliestAppeared, null),
        cells);
  }

  /**
   * Returns what a step did to an occurrence of {@code kind}, from what it did to a cell or a row
   * of it. A cell or a row that a step inserted in, or deleted from, an occurrence that is still
   * there amended the occurrence.
   */
  private static Modification ofTheOccurrence(Kind kind, Modification ofAPart) {
    return kind == Kind.CHANGED
            && (ofAPart == Modification.INSERTED || ofAPart == Modification.DELETED)
        ? Modification.AMENDED
        : ofAPart;
  }

  /** Returns {@code acts} in the order of {@code listed}, then the others as they come. */
  private static List<ActIdentifier> inTheOrderOf(
      List<ActIdentifier> listed, Set<ActIdentifier> acts) {
    var ordered = new ArrayList<ActIdentifier>(acts.size());
    listed.stream().filter(acts::contains).forEach(ordered::add);
    acts.stream().filter(each -> !ordered.contains(each)).forEach(ordered::add);
    return List.copyOf(ordered);
  }

  private static List<Applicability> appliesFor(
      Act act,
      Inclusions included,
      Version from,
      Version to,
      Attribution attribution,
      List<Amendment> amendments) {
    var applies = new ArrayList<Applicability>();
    if (attribution.steps().isEmpty()) {
      for (var each : attribution.candidates()) {
        Applicability.of(act, each, Set.of()).ifPresent(applies::add);
      }
    } else {
      for (var step : attribution.steps()) {
        for (var each : step.acts()) {
          Applicability.of(act, included, from, to, each, amendments, step.forPart().contains(each))
              .ifPresent(applies::add);
        }
      }
    }
    return applies;
  }

  /**
   * The facts that the cells of one difference share: the comparison, the occurrence, Cellar's
   * amendments of the occurrence and the steps of its tables.
   */
  private record CellFacts(
      Act act,
      Inclusions included,
      Version from,
      Version to,
      Difference difference,
      List<Amendment> amendments,
      List<StepTables> tableSteps,
      TheVersions versions) {}

  private static List<CellAttribution> resolveCells(CellFacts facts) {
    var difference = facts.difference();
    var resolved = new ArrayList<CellAttribution>();
    for (var table : difference.tables()) {
      for (var row : table.rows()) {
        if (row.kind() == Kind.INSERTED || row.kind() == Kind.DELETED) {
          resolveWholeRow(facts, table, row, resolved);
        } else {
          for (var cell : row.cells()) {
            resolved.add(changedCell(facts, table, row, cell));
          }
        }
      }
    }
    return List.copyOf(resolved);
  }

  /** Who made a cell of a row that both texts have. */
  private static CellAttribution changedCell(
      CellFacts facts, Table table, TableRow row, TableCell cell) {
    boolean deleted = cell.kind() == Kind.DELETED;
    var steps =
        stepsOf(
            facts,
            deleted ? table.index().earlier() : table.index().later(),
            deleted ? row.index().earlier() : row.index().later(),
            deleted ? cell.index().earlier() : cell.index().later(),
            deleted,
            new CellInAStep(
                facts.from(),
                facts.to(),
                cell.kind(),
                table,
                row,
                cell,
                occurrenceTables(facts.difference())));
    return cellAttribution(
        facts,
        table.rowId(row),
        table.cellId(row, cell),
        cell.column(),
        cell.change(),
        cell.kind(),
        steps);
  }

  /**
   * Who made a row that the later text inserted or deleted whole. If the cells of the row name
   * different acts, each cell with tags of its own gets a line of its own.
   */
  private static void resolveWholeRow(
      CellFacts facts, Table table, TableRow row, List<CellAttribution> resolved) {
    boolean deleted = row.kind() == Kind.DELETED;
    int tableIdx = deleted ? table.index().earlier() : table.index().later();
    int rowIdx = deleted ? row.index().earlier() : row.index().later();
    var occurrence = occurrenceTables(facts.difference());
    var cellTags = deleted ? List.<List<Difference.Tag>>of() : WhoMadeAChange.cellTagsOf(row);
    var rowSteps =
        stepsOf(
            facts,
            tableIdx,
            rowIdx,
            -1,
            deleted,
            new CellInAStep(facts.from(), facts.to(), row.kind(), table, row, null, occurrence));
    var rowId = table.rowId(row);
    var whole =
        cellAttribution(facts, rowId, rowId, null, CellChange.WHOLE_ROW, row.kind(), rowSteps);
    resolved.add(whole);
    // A cell with tags of its own has a line where they are not those of its row. In the two
    // texts only, cells with the same tags are the row. With steps between the texts, an earlier
    // step can name different acts for cells that have the same tags now.
    boolean inSteps = !facts.tableSteps().isEmpty();
    if (cellTags.isEmpty() || (!inSteps && row.tags().isEmpty() && cellTags.size() < 2)) {
      return;
    }
    for (var cell : row.cells()) {
      if (cell.tags().isEmpty()) {
        continue;
      }
      var steps =
          stepsOf(
              facts,
              tableIdx,
              rowIdx,
              deleted ? cell.index().earlier() : cell.index().later(),
              deleted,
              new CellInAStep(facts.from(), facts.to(), row.kind(), table, row, cell, occurrence));
      var each =
          cellAttribution(
              facts,
              rowId,
              table.cellId(row, cell),
              cell.column(),
              CellChange.CELL,
              row.kind(),
              steps);
      if (!each.made().attribution().equals(whole.made().attribution())) {
        resolved.add(each);
      }
    }
  }

  /** Returns the occurrence of {@code difference} with its tables, in the later text. */
  private static Difference.OccurrenceTables occurrenceTables(Difference difference) {
    return new Difference.OccurrenceTables(
        difference.eId(), difference.kind(), difference.tags().later(), difference.tables());
  }

  /**
   * One step from a text to the next text where a cell or a row changed, with the tags of the cell
   * or the row in the later text of the step.
   */
  private record CellStep(Version from, Version to, Kind kind, List<Difference.Tag> tags) {
    CellStep {
      tags = List.copyOf(tags);
    }
  }

  /**
   * Returns the steps of a cell or a row ({@link WhoMadeAChange#tableCellSteps}), each with the
   * tags of the cell or the row in that step.
   */
  private static List<CellStep> stepsOf(
      CellFacts facts,
      int tableIndex,
      int rowIndex,
      int cellIndex,
      boolean deleted,
      CellInAStep inTheComparison) {
    return WhoMadeAChange.tableCellSteps(
            facts.difference().eId(),
            tableIndex,
            rowIndex,
            cellIndex,
            deleted,
            facts.tableSteps(),
            inTheComparison)
        .stream()
        .map(step -> new CellStep(step.from(), step.to(), step.kind(), tagsIn(step)))
        .toList();
  }

  /**
   * Returns the tags of a cell or a row in one step: of a deleted one, the tags that tell which act
   * deleted it ({@link WhoMadeAChange#whoDeletedAnOccurrence}), else its own tags or the tags
   * around it ({@link WhoMadeAChange#tagsOfACellAndARow}).
   */
  private static List<Difference.Tag> tagsIn(CellInAStep step) {
    var table = step.table().index().later() < 0 ? List.<Difference.Tag>of() : step.table().tags();
    if (step.kind() == Kind.DELETED) {
      return WhoMadeAChange.whoDeletedAnOccurrence(
          null, List.of(), table, step.occurrence().tags());
    }
    var cell = step.cell();
    var row = step.row();
    return WhoMadeAChange.tagsOfACellAndARow(
        cell == null ? List.of() : cell.tags(),
        row == null ? List.of() : row.tags(),
        row == null || cell != null
            ? List.of()
            : row.cells().stream().map(TableCell::tags).toList(),
        table,
        step.occurrence().tags());
  }

  /**
   * Who made a cell or a row in its steps ({@link WhoMadeAChange#tagsNameTheActsOfACell}). What the
   * tags of the cell name in each step comes from those tags alone ({@link Attribution#of}, with no
   * amendment of Cellar). Cellar's amendments of the occurrence count only for the acts between the
   * two texts ({@link WhoMadeAChange#onlyActsBetweenTheTexts}).
   */
  private static CellAttribution cellAttribution(
      CellFacts facts,
      String rowId,
      String cellId,
      @Nullable String column,
      CellChange change,
      Kind kind,
      List<CellStep> steps) {
    var ofEachStep = new ArrayList<Map.Entry<Version, Attribution>>();
    for (var step : steps) {
      ofEachStep.add(
          Map.entry(
              step.to(),
              Attribution.of(
                  facts.act(),
                  facts.included(),
                  step.from(),
                  step.to(),
                  step.kind(),
                  step.tags(),
                  List.of(),
                  List.of(),
                  facts.versions())));
    }
    var between = facts.versions().between(facts.included(), facts.from(), facts.to());
    var byCellar =
        facts.amendments().stream()
            .map(Amendment::act)
            .filter(each -> WhoMadeAChange.onlyActsBetweenTheTexts(between.contains(each), false))
            .distinct()
            .toList();
    var result = WhoMadeAChange.tagsNameTheActsOfACell(ofEachStep, byCellar);
    var attribution = result.attribution();
    var applies =
        appliesFor(facts.act(), facts.included(), facts.from(), facts.to(), attribution, List.of());
    Appeared appeared =
        result.appeared() == null
            ? null
            : new Appeared(result.appeared(), facts.included().of(result.appeared()));
    return new CellAttribution(
        rowId,
        cellId,
        column,
        change,
        kind,
        new Attributed.Made(attribution, applies, appeared, null));
  }

  /**
   * Returns who made a difference that changed only in its tables: the steps of its cells and rows,
   * one step for each version. The acts of a step are in the order that the version lists them. A
   * step says what it did to the occurrence (modification-of-each-step): a row that a step inserted
   * in an occurrence that is still there amended the occurrence.
   */
  private static Attribution aggregateCellAttribution(
      List<CellAttribution> cells, Inclusions included, Kind kind) {
    var byVersion = new LinkedHashMap<Version, Set<ActIdentifier>>();
    var partsByVersion = new LinkedHashMap<Version, Set<ActIdentifier>>();
    var modsByVersion = new LinkedHashMap<Version, Map<ActIdentifier, Modification>>();
    var firstModByVersion = new LinkedHashMap<Version, Modification>();
    var candidates = new LinkedHashSet<ActIdentifier>();
    for (var cell : cells) {
      var a = cell.made().attribution();
      for (var step : a.steps()) {
        byVersion.computeIfAbsent(step.version(), _ -> new LinkedHashSet<>()).addAll(step.acts());
        partsByVersion
            .computeIfAbsent(step.version(), _ -> new LinkedHashSet<>())
            .addAll(step.forPart());
        var modification = ofTheOccurrence(kind, step.modification());
        firstModByVersion.putIfAbsent(step.version(), modification);
        var ofEachAct = modsByVersion.computeIfAbsent(step.version(), _ -> new LinkedHashMap<>());
        // The modification of a step is that of its first act.
        step.acts().stream().findFirst().ifPresent(act -> ofEachAct.putIfAbsent(act, modification));
      }
      candidates.addAll(a.candidates());
    }
    if (!byVersion.isEmpty()) {
      var merged = new ArrayList<Attribution.Step>();
      byVersion.entrySet().stream()
          .sorted(Map.Entry.comparingByKey(Comparator.comparing(Version::date)))
          .forEach(entry -> {
            var version = entry.getKey();
            var acts = inTheOrderOf(included.of(version), entry.getValue());
            // The step says what its first act did, as the step of an occurrence does.
            var first = firstModByVersion.get(version);
            var modification =
                acts.isEmpty()
                    ? first
                    : modsByVersion
                        .getOrDefault(version, Map.of())
                        .getOrDefault(acts.getFirst(), first);
            merged.add(
                new Attribution.Step(
                    version,
                    acts,
                    Objects.requireNonNull(modification),
                    Set.copyOf(partsByVersion.getOrDefault(version, Set.of()))));
          });
      return Attribution.inSteps(merged);
    }
    if (!candidates.isEmpty()) {
      return Attribution.oneOf(List.copyOf(candidates));
    }
    return Attribution.NONE;
  }

  /**
   * Returns this difference, which no act is named for, as first appearing in the text of {@code
   * version}. It names no act as the one that made the change.
   */
  public Attributed appearedIn(Version version, Inclusions included) {
    return new Attributed(
        difference,
        new Attributed.Made(
            Attribution.NONE,
            List.of(),
            new Appeared(version, included.of(version)),
            made.notApplying()),
        cells);
  }

  /**
   * Returns this difference with the change at its occurrence that does not apply on the day of
   * {@code prospective} yet, if there is one ({@link Prospective#at}): a change that the later text
   * includes before its act applies. It names the act and the day. Returns this difference if each
   * change there applies.
   */
  public Attributed notApplying(Prospective prospective) {
    return prospective
        .at(difference.eId())
        .map(act -> notApplyingYet(act, prospective.day()))
        .orElse(this);
  }

  /**
   * Returns this difference with the change of {@code act} that does not apply on {@code day} yet.
   */
  public Attributed notApplyingYet(ActIdentifier act, LocalDate day) {
    var updatedCells =
        cells.stream()
            .map(cell ->
                cell.made().attribution().acts().contains(act)
                    ? cell.notApplyingYet(act, day)
                    : cell)
            .toList();
    return new Attributed(difference, made.notApplyingYet(act, day), updatedCells);
  }
}
