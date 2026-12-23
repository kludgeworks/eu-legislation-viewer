// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.CellChange;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import java.time.LocalDate;
import java.util.List;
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
 * @param byCells whether the lines of its cells and rows say who made it, with no line of its own
 */
@ValueObject
public record Attributed(
    Difference difference, Made made, List<CellAttribution> cells, boolean byCells) {

  public Attributed {
    cells = List.copyOf(cells);
  }

  /** Returns a difference with a line of its own, which says who made it. */
  public Attributed(Difference difference, Made made, List<CellAttribution> cells) {
    this(difference, made, cells, false);
  }

  /**
   * Who made a difference, or the change of a cell or a row of a table, and from when the change of
   * each act applies.
   *
   * @param by who made it ({@link WhoMadeIt#attributed})
   * @param notApplying the act whose change does not apply on the later day of the comparison yet,
   *     a prospective amendment. Null where each change applies.
   */
  @ValueObject
  public record Made(MadeBy by, @Nullable NotApplying notApplying) {

    /** Returns who made it only, by {@code by}. */
    public static Made by(MadeBy by) {
      return new Made(by, null);
    }

    /** Returns who made it. {@link Attribution#NONE} where no act is named. */
    public Attribution attribution() {
      return by.attribution();
    }

    /** Returns from when the change of each act applies, in the order of the acts. */
    public List<Applicability> applies() {
      return by.applies();
    }

    /** Returns the text where the change first appears, or null if {@link #by} does not name it. */
    public MadeBy.@Nullable Appeared appeared() {
      return by instanceof MadeBy.Appeared appeared ? appeared : null;
    }

    /** Returns this with the change of {@code act}, which does not apply on {@code day} yet. */
    Made notApplyingYet(ActIdentifier act, LocalDate day) {
      return new Made(by, new NotApplying(act, day));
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
   * A change that does not apply on the later day of the comparison yet.
   *
   * @param act the act of the change
   * @param day the later day of the comparison
   */
  @ValueObject
  public record NotApplying(ActIdentifier act, LocalDate day) {}

  /**
   * Returns the column that the line of {@code cell} names, or null. The line of a cell whose words
   * changed names its column. The line of a cell that got or lost its value names its column only
   * if the cells and the row of its row have more than one act.
   */
  public @Nullable String columnNamed(CellAttribution cell) {
    var named =
        switch (cell.change()) {
          case CELL -> true;
          case VALUE ->
              cells.stream()
                      .filter(each -> each.rowId().equals(cell.rowId()))
                      .flatMap(each -> each.made().attribution().acts().stream())
                      .distinct()
                      .count()
                  > 1;
          case WHOLE_ROW -> false;
        };
    return named ? cell.column() : null;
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
    return new Attributed(difference, made.notApplyingYet(act, day), updatedCells, byCells);
  }
}
