// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Inclusions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Prospective;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.CellChange;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Table;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.TableCell;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.TableRow;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.WhoMadeAChange.CellStep;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.WhoMadeAChange.StepTables;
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
 * @param attribution who made it ({@link Attribution#of}). {@link Attribution#NONE} where no act is
 *     named.
 * @param applies from when the change of each act of {@code attribution} applies ({@link
 *     Applicability}), in the order of its steps, or of its candidates. An act whose date is not
 *     known has no entry.
 * @param appeared the text where the change first appears, where no act is named ({@link
 *     WhoMadeAChange#firstTextWithTheChange}). Null where an act is named, or where nothing shows
 *     where it appears.
 * @param notApplying the act whose change at the occurrence does not apply on the later day of the
 *     comparison yet, a prospective amendment. Null where each change applies.
 * @param cells per-cell and per-row attributions for differing tables in this difference, in table,
 *     row and column order
 */
@ValueObject
public record Attributed(
    Difference difference,
    Attribution attribution,
    List<Applicability> applies,
    @Nullable Appeared appeared,
    @Nullable NotApplying notApplying,
    List<CellAttribution> cells) {

  public Attributed {
    applies = List.copyOf(applies);
    cells = List.copyOf(cells);
  }

  /** Returns an attributed difference with no per-cell table breakdown. */
  public Attributed(
      Difference difference,
      Attribution attribution,
      List<Applicability> applies,
      @Nullable Appeared appeared,
      @Nullable NotApplying notApplying) {
    this(difference, attribution, applies, appeared, notApplying, List.of());
  }

  /** Returns {@code difference} with who made it only. */
  public Attributed(Difference difference, Attribution attribution) {
    this(difference, attribution, List.of(), null, null, List.of());
  }

  /**
   * Attribution for one changed cell or whole row of a table in a difference.
   *
   * @param rowId shared-text row id ({@code t{t}-r{r}} or {@code del-t{t}-r{r}})
   * @param cellId shared-text cell or row id matching {@code data-cell} ({@code t{t}-r{r}-c{c}},
   *     {@code del-t{t}-r{r}-c{c}}, {@code t{t}-r{r}}, or {@code del-t{t}-r{r}})
   * @param column resolved column header wording, or null if none (for example, whole row)
   * @param change whether it is a cell change, blank-value change, or whole row
   * @param attribution who made the change(s) to this cell or row
   * @param applies applicability dates for each act of {@code attribution}
   * @param appeared version where an unmarked cell/row change first appears, if unattributed
   * @param notApplying prospective act not applying on the day, if any
   */
  @ValueObject
  public record CellAttribution(
      String rowId,
      String cellId,
      @Nullable String column,
      CellChange change,
      Attribution attribution,
      List<Applicability> applies,
      @Nullable Appeared appeared,
      @Nullable NotApplying notApplying) {
    public CellAttribution {
      applies = List.copyOf(applies);
    }

    CellAttribution notApplyingYet(ActIdentifier act, LocalDate day) {
      return new CellAttribution(
          rowId, cellId, column, change, attribution, applies, appeared, new NotApplying(act, day));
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
   *     ({@link WhoMadeAChange#amendmentsAroundAndInside})
   * @param removals Cellar's amendments that take the occurrence out of the text ({@link
   *     Attribution#removalsOf})
   */
  public static Attributed of(
      Act act,
      Inclusions included,
      Version from,
      Version to,
      Difference difference,
      List<Amendment> amendments,
      List<Amendment> removals) {
    return of(act, included, from, to, difference, amendments, removals, List.of());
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
      List<StepTables> tableSteps) {
    var cells =
        difference.tables().isEmpty()
            ? List.<CellAttribution>of()
            : resolveCells(act, included, from, to, difference, tableSteps);

    if (difference.tables().isEmpty() || difference.proseEdited()) {
      var attribution = Attribution.of(act, included, from, to, difference, amendments, removals);
      var applies = appliesFor(act, included, from, to, attribution, amendments);
      return new Attributed(difference, attribution, applies, null, null, cells);
    }

    var aggregated = aggregateCellAttribution(cells);
    if (!aggregated.steps().isEmpty() || !aggregated.candidates().isEmpty()) {
      var applies = appliesFor(act, included, from, to, aggregated, List.of());
      return new Attributed(difference, aggregated, applies, null, null, cells);
    }
    var earliestAppeared =
        cells.stream()
            .map(CellAttribution::appeared)
            .filter(Objects::nonNull)
            .min(Comparator.comparing(a -> a.version().date()))
            .orElse(null);
    return new Attributed(difference, Attribution.NONE, List.of(), earliestAppeared, null, cells);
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

  private static List<CellAttribution> resolveCells(
      Act act,
      Inclusions included,
      Version from,
      Version to,
      Difference difference,
      List<StepTables> tableSteps) {
    var resolved = new ArrayList<CellAttribution>();
    String eId = difference.eId();
    for (var table : difference.tables()) {
      int tableIdx = table.index() >= 0 ? table.index() : table.earlierIndex();
      for (var row : table.rows()) {
        String rowId = table.rowId(row);
        if (row.kind() == Kind.INSERTED || row.kind() == Kind.DELETED) {
          resolveWholeRow(
              act, included, from, to, eId, table, tableIdx, row, rowId, tableSteps, resolved);
        } else {
          for (var cell : row.cells()) {
            boolean deleted = cell.kind() == Kind.DELETED;
            int rowIdx = deleted ? row.earlierRow() : row.row();
            int cellIdx = deleted ? cell.earlierCell() : cell.cell();
            var fallbackTags =
                !cell.tags().isEmpty()
                    ? cell.tags()
                    : (!row.tags().isEmpty() ? row.tags() : table.tags());
            var fallbackEarlier =
                !cell.earlierTags().isEmpty() ? cell.earlierTags() : row.earlierTags();
            var steps =
                WhoMadeAChange.tableCellSteps(
                    eId,
                    tableIdx,
                    rowIdx,
                    cellIdx,
                    deleted,
                    cell.kind(),
                    fallbackTags,
                    fallbackEarlier,
                    tableSteps,
                    from,
                    to);
            var cellId = table.cellId(row, cell);
            resolved.add(
                buildCellAttribution(
                    act,
                    included,
                    from,
                    to,
                    eId,
                    rowId,
                    cellId,
                    cell.column(),
                    cell.change(),
                    steps));
          }
        }
      }
    }
    return List.copyOf(resolved);
  }

  private static void resolveWholeRow(
      Act act,
      Inclusions included,
      Version from,
      Version to,
      String eId,
      Table table,
      int tableIdx,
      TableRow row,
      String rowId,
      List<StepTables> tableSteps,
      List<CellAttribution> resolved) {
    boolean deleted = row.kind() == Kind.DELETED;
    int rowIdx = deleted ? row.earlierRow() : row.row();
    var firstCellTags =
        row.cells().stream()
            .filter(c -> !c.tags().isEmpty())
            .findFirst()
            .map(TableCell::tags)
            .orElseGet(List::of);
    var rowFallbackTags =
        !row.tags().isEmpty()
            ? row.tags()
            : (!firstCellTags.isEmpty() ? firstCellTags : table.tags());
    var rowSteps =
        WhoMadeAChange.tableCellSteps(
            eId,
            tableIdx,
            rowIdx,
            -1,
            deleted,
            row.kind(),
            rowFallbackTags,
            row.earlierTags(),
            tableSteps,
            from,
            to);
    var base =
        buildCellAttribution(
            act, included, from, to, eId, rowId, rowId, null, CellChange.WHOLE_ROW, rowSteps);

    if (row.cells().isEmpty() || tableSteps.size() <= 1) {
      resolved.add(base);
      return;
    }
    // Check if individual cells in this inserted/deleted row changed separately across steps.
    var perCell = new ArrayList<CellAttribution>();
    boolean anyDiverged = false;
    CellAttribution preferredWhole = base;
    for (var cell : row.cells()) {
      int cellIdx = deleted ? cell.earlierCell() : cell.cell();
      var fallbackTags = !cell.tags().isEmpty() ? cell.tags() : rowFallbackTags;
      var steps =
          WhoMadeAChange.tableCellSteps(
              eId,
              tableIdx,
              rowIdx,
              cellIdx,
              deleted,
              row.kind(),
              fallbackTags,
              cell.earlierTags(),
              tableSteps,
              from,
              to);
      var cellAttr =
          buildCellAttribution(
              act,
              included,
              from,
              to,
              eId,
              rowId,
              table.cellId(row, cell),
              cell.column(),
              CellChange.CELL,
              steps);
      perCell.add(cellAttr);
      if (preferredWhole.attribution().unattributed() && !cellAttr.attribution().unattributed()) {
        preferredWhole =
            new CellAttribution(
                rowId,
                rowId,
                null,
                CellChange.WHOLE_ROW,
                cellAttr.attribution(),
                cellAttr.applies(),
                cellAttr.appeared(),
                null);
      } else if (!cellAttr.attribution().equals(preferredWhole.attribution())
          && !cellAttr.attribution().unattributed()) {
        anyDiverged = true;
      }
    }
    resolved.add(preferredWhole);
    if (anyDiverged) {
      for (var c : perCell) {
        if (!c.attribution().equals(preferredWhole.attribution())
            && !c.attribution().unattributed()) {
          resolved.add(c);
        }
      }
    }
  }

  private static CellAttribution buildCellAttribution(
      Act act,
      Inclusions included,
      Version from,
      Version to,
      String eId,
      String rowId,
      String cellId,
      @Nullable String column,
      CellChange change,
      List<CellStep> steps) {
    var result = WhoMadeAChange.actsOfATableCell(act, included, eId, steps);
    var attribution = result.attribution();
    var applies = appliesFor(act, included, from, to, attribution, List.of());
    Appeared appeared =
        result.appeared() == null
            ? null
            : new Appeared(result.appeared(), included.of(result.appeared()));
    return new CellAttribution(rowId, cellId, column, change, attribution, applies, appeared, null);
  }

  private static Attribution aggregateCellAttribution(List<CellAttribution> cells) {
    var byVersion = new LinkedHashMap<Version, Set<ActIdentifier>>();
    var modsByVersion = new LinkedHashMap<Version, Modification>();
    var candidates = new LinkedHashSet<ActIdentifier>();
    for (var cell : cells) {
      var a = cell.attribution();
      for (var step : a.steps()) {
        byVersion.computeIfAbsent(step.version(), _ -> new LinkedHashSet<>()).addAll(step.acts());
        modsByVersion.putIfAbsent(step.version(), step.modification());
      }
      candidates.addAll(a.candidates());
    }
    if (!byVersion.isEmpty()) {
      var merged = new ArrayList<Attribution.Step>();
      byVersion.entrySet().stream()
          .sorted(Map.Entry.comparingByKey(Comparator.comparing(Version::date)))
          .forEach(entry ->
              merged.add(
                  new Attribution.Step(
                      entry.getKey(),
                      List.copyOf(entry.getValue()),
                      Objects.requireNonNull(modsByVersion.get(entry.getKey())),
                      Set.of())));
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
        Attribution.NONE,
        List.of(),
        new Appeared(version, included.of(version)),
        notApplying,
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
                cell.attribution().acts().contains(act) ? cell.notApplyingYet(act, day) : cell)
            .toList();
    return new Attributed(
        difference, attribution, applies, appeared, new NotApplying(act, day), updatedCells);
  }
}
