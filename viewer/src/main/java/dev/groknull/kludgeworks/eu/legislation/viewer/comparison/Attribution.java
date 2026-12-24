// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import java.util.List;
import java.util.Set;
import org.jmolecules.ddd.annotation.ValueObject;

/**
 * Who made a difference: the acts that made it, in their steps, or the acts of which one made it
 * where it is not known which. The sidenote of the difference says it in words.
 *
 * <p>{@code WhoMadeIt.of} finds the acts and puts them in steps: it asks the rules of {@code
 * WhoMadeAChange}. The acts come from two sources: the tags on the occurrence in the later text,
 * and Cellar's amendments of the occurrence.
 *
 * @param acts the acts that made the difference, in the order that the texts include them. The
 *     difference counts in the changes of each of these acts. Empty where no act is known.
 * @param candidates the acts of which one made the difference, where it is not known which act.
 *     Empty where the act is known, or where nothing names an act.
 * @param steps the acts in their steps, oldest first. Empty where no act is known, or where the
 *     attribution names its acts without their steps.
 * @param corrected whether the difference is a correction ({@code
 *     WhoMadeAChange.CorrigendumCorrects})
 */
@ValueObject
public record Attribution(
    List<ActIdentifier> acts, List<ActIdentifier> candidates, List<Step> steps, boolean corrected) {

  /** No act is known to have made the difference, and no act is named as one that may have. */
  public static final Attribution NONE = new Attribution(List.of(), List.of(), List.of(), false);

  public Attribution {
    acts = List.copyOf(acts);
    candidates = List.copyOf(candidates);
    steps = List.copyOf(steps);
  }

  /**
   * One step of the changes of an occurrence: the acts that the first text to include them
   * includes, and what the first of them did.
   *
   * @param version the version whose text first includes the acts of the step
   * @param acts the acts, in the order that the version lists them. Where they tag the same
   *     occurrence or the same cell, they changed it together (acts-changed-together). In the line
   *     of an occurrence with tables, the acts of one step can each have changed a different cell.
   * @param modification what the acts of the step did to the occurrence
   * @param forPart the acts of the step that an earlier text included already. A part of each
   *     applies in the step.
   */
  @ValueObject
  public record Step(
      Version version,
      List<ActIdentifier> acts,
      Modification modification,
      Set<ActIdentifier> forPart) {
    public Step {
      acts = List.copyOf(acts);
      forPart = Set.copyOf(forPart);
    }
  }

  /**
   * Returns the attribution of a difference that {@code acts} made, without their steps, that is
   * not a correction.
   */
  public static Attribution madeBy(List<ActIdentifier> acts) {
    return new Attribution(acts, List.of(), List.of(), false);
  }

  /**
   * Returns the attribution of a difference that the acts of {@code steps} made, that is not a
   * correction.
   */
  public static Attribution inSteps(List<Step> steps) {
    return inSteps(steps, false);
  }

  /** Returns the attribution of a difference that the acts of {@code steps} made. */
  public static Attribution inSteps(List<Step> steps, boolean corrected) {
    return new Attribution(
        steps.stream().flatMap(step -> step.acts().stream()).toList(), List.of(), steps, corrected);
  }

  /** Returns this attribution, with {@code corrected} as whether the difference is a correction. */
  public Attribution corrected(boolean corrected) {
    return new Attribution(acts, candidates, steps, corrected);
  }

  /**
   * Returns the attribution of a difference that one of {@code candidates} made, not known which.
   */
  public static Attribution oneOf(List<ActIdentifier> candidates) {
    return new Attribution(List.of(), candidates, List.of(), false);
  }

  /** Returns whether no act is named: neither an act that made it, nor acts of which one did. */
  public boolean unattributed() {
    return acts.isEmpty() && candidates.isEmpty();
  }
}
