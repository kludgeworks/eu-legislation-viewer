// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Inclusions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import java.util.List;
import org.jmolecules.ddd.annotation.ValueObject;

/**
 * Who made a difference, or the change of a cell or a row of a table, as the sidenote and the API
 * say it ({@code WhoMadeIt}). It is one of four answers: the acts in their steps, the acts of which
 * one made it, the text where it first appears, or nothing.
 */
public sealed interface MadeBy {

  /** Returns who made it. {@link Attribution#NONE} where no act is named. */
  Attribution attribution();

  /**
   * Returns from when the change of each act applies ({@link Applicability}), in the order of the
   * steps, or of the candidates. Empty where no act is named.
   */
  List<Applicability> applies();

  /**
   * The acts that made it, in their steps.
   *
   * @param attribution the acts and their steps
   * @param applies from when the change of each act applies
   */
  @ValueObject
  record BySteps(Attribution attribution, List<Applicability> applies) implements MadeBy {
    public BySteps {
      applies = List.copyOf(applies);
    }

    /** Returns this with {@code applies}. */
    public BySteps withApplies(List<Applicability> applies) {
      return new BySteps(attribution, applies);
    }
  }

  /**
   * One of the acts made it, but the data does not say which.
   *
   * @param candidates the acts of which one made it
   * @param applies from when the change of each act applies
   * @param modification what happened to the occurrence, the cell or the row
   */
  @ValueObject
  record ByCandidates(
      List<ActIdentifier> candidates, List<Applicability> applies, Modification modification)
      implements MadeBy {
    public ByCandidates {
      candidates = List.copyOf(candidates);
      applies = List.copyOf(applies);
    }

    /** Returns this with {@code applies}. */
    public ByCandidates withApplies(List<Applicability> applies) {
      return new ByCandidates(candidates, applies, modification);
    }

    @Override
    public Attribution attribution() {
      return Attribution.oneOf(candidates);
    }
  }

  /**
   * No act is named, and the change first appears in the text of {@code version}.
   *
   * @param version the version of the text
   * @param consolidates the acts that the version includes ({@link Inclusions#of})
   * @param modification what happened to the occurrence, the cell or the row
   */
  @ValueObject
  record Appeared(Version version, List<ActIdentifier> consolidates, Modification modification)
      implements MadeBy {
    public Appeared {
      consolidates = List.copyOf(consolidates);
    }

    @Override
    public Attribution attribution() {
      return Attribution.NONE;
    }

    @Override
    public List<Applicability> applies() {
      return List.of();
    }
  }

  /**
   * No act is named, and nothing shows where the change first appears.
   *
   * @param modification what happened to the occurrence, the cell or the row
   */
  @ValueObject
  record NotSaid(Modification modification) implements MadeBy {
    @Override
    public Attribution attribution() {
      return Attribution.NONE;
    }

    @Override
    public List<Applicability> applies() {
      return List.of();
    }
  }
}
