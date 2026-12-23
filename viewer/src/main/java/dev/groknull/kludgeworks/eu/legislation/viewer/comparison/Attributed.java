// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Inclusions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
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
   * @param attribution who made it ({@link WhoMadeIt#of}). {@link Attribution#NONE} where no act is
   *     named.
   * @param applies from when the change of each act of {@code attribution} applies ({@link
   *     Applicability}), in the order of its steps, or of its candidates. An act whose date is not
   *     known has no entry.
   * @param appeared the text where the change first appears, where no act is named ({@link
   *     WhoMadeAChange.FirstTextWithTheChange}). Null where an act is named, or where nothing shows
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
