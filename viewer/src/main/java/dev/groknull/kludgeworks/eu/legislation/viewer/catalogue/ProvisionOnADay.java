// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * The history of one provision of a text of an act, on a day, as the rules give it: the acts that
 * changed the provision, each with the state of its change on the day. {@code
 * TheHistory.provisionOn} gives it. A page only puts it into words.
 *
 * @param overTime what the rules tell of the act for each day
 * @param reading the version whose text has the provision
 * @param provision the provision in the text
 * @param day the day
 * @param history the acts that changed the provision
 * @param name the name of the provision, as a change of it names it. For example, "Article 6(2)".
 *     Null if no change names it.
 * @param changes each change that Cellar annotates at the provision, newest act first
 * @param tagging each act that the text tags the provision with and that has no change, newest
 *     first
 * @param deletions each act that deleted a deleted provision that the text keeps and that has no
 *     change at it, newest first
 * @param integrating the first version that integrates each amending act of the history, in date
 *     order
 */
@ValueObject
public record ProvisionOnADay(
    ActOverTime overTime,
    Version reading,
    ProvisionId provision,
    LocalDate day,
    ProvisionHistory history,
    @Nullable String name,
    List<Change> changes,
    List<Tagging> tagging,
    List<Deletion> deletions,
    List<Version> integrating) {

  public ProvisionOnADay {
    changes = List.copyOf(changes);
    tagging = List.copyOf(tagging);
    deletions = List.copyOf(deletions);
    integrating = List.copyOf(integrating);
  }

  /**
   * How a change of an act stands on the day.
   *
   * @param appliesFrom the day from which the change applies. Null if the data gives no one day.
   * @param state the state of the change on the day
   * @param whole when the act applies as a whole. Null if Cellar has no dates of the act.
   */
  @ValueObject
  public record OnTheDay(
      @Nullable LocalDate appliesFrom, LegalState state, @Nullable Applying whole) {}

  /**
   * A change of the provision, on the day.
   *
   * @param change the change
   * @param onTheDay how it stands on the day
   */
  @ValueObject
  public record Change(Amendment change, OnTheDay onTheDay) {}

  /**
   * An act that the text tags the provision with, on the day. The data does not say what it did.
   *
   * @param act the act
   * @param onTheDay how the act stands on the day
   */
  @ValueObject
  public record Tagging(ActIdentifier act, OnTheDay onTheDay) {}

  /**
   * An act that deleted a deleted provision that the text keeps, on the day, where Cellar has no
   * change of the act at the provision. Its day is the day of the changes of the act at the
   * provisions that hold the deleted provision.
   *
   * @param act the act
   * @param onTheDay how the deletion stands on the day
   */
  @ValueObject
  public record Deletion(ActIdentifier act, OnTheDay onTheDay) {}

  /** Returns the amending acts of the history, without its corrigenda. The newest is first. */
  public List<ActIdentifier> amendingActs() {
    return history.acts().stream().filter(each -> !each.corrigendum()).toList();
  }

  /**
   * Returns each act that the history names: the acts of its changes, its tags and its deletions.
   */
  public List<ActIdentifier> named() {
    var acts = new ArrayList<>(history.acts());
    changes.forEach(each -> acts.add(each.change().act()));
    tagging.forEach(each -> acts.add(each.act()));
    deletions.forEach(each -> acts.add(each.act()));
    return List.copyOf(acts);
  }
}
