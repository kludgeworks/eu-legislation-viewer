// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import java.util.List;
import java.util.Map;
import org.jmolecules.ddd.annotation.ValueObject;

/**
 * The history of one provision of an act: the acts that changed it. The rules of {@code
 * TheHistoryOfAProvision} make it, each for one type of provision.
 *
 * @param provision the provision: a provision of the text, a deleted provision that the text keeps,
 *     or the title of the act
 * @param acts the acts that changed the provision, each one time. The newest act is first.
 * @param changes the changes that Cellar annotates at the provision, in a part of it that the text
 *     does not number, or at an occurrence that holds it. The newest act is first.
 * @param tagging the acts that the text tags the provision with, and that have no change in {@code
 *     changes}. The data does not say what each of them did. The newest act is first.
 * @param deletions the acts that deleted a deleted provision that the text keeps, and that have no
 *     change in {@code changes}. The newest act is first. Empty for any other provision.
 * @param holders the eId of the occurrence that holds the provision, for each act whose changes in
 *     {@code changes} are all at occurrences that hold it. The act made its change there, not at
 *     the provision. If there are several, it is the nearest.
 */
@ValueObject
public record ProvisionHistory(
    ProvisionId provision,
    List<ActIdentifier> acts,
    List<Amendment> changes,
    List<ActIdentifier> tagging,
    List<Deletion> deletions,
    Map<ActIdentifier, String> holders) {

  public ProvisionHistory {
    acts = List.copyOf(acts);
    changes = List.copyOf(changes);
    tagging = List.copyOf(tagging);
    deletions = List.copyOf(deletions);
    holders = Map.copyOf(holders);
  }

  /**
   * An act that deleted a deleted provision that the text keeps, where Cellar has no change of the
   * act at the provision. The tag of the kept deletion says that the act deleted it.
   *
   * @param act the act
   * @param around the changes of the act that Cellar annotates at the provisions that hold the
   *     deleted provision. They give the day of the deletion. Empty if Cellar has none.
   */
  @ValueObject
  public record Deletion(ActIdentifier act, List<Amendment> around) {
    public Deletion {
      around = List.copyOf(around);
    }
  }
}
