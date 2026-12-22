// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheStateOnADay.LegalState;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.WhenAnActApplies.WholeAct;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * What the dates of one act tell: an act itself, or an act that amends it. {@link
 * DatesOfAnAct#of(ActDates, ActIdentifier)} asks the rules of the feature "When an act applies" in
 * order, one time. Each rule gives one of the facts here.
 *
 * @param id the act
 * @param dates the dates of the act, as Cellar has them
 * @param forTheWholeAct the dates that are for the whole act
 * @param appliesFrom from which day the whole act applies
 * @param canApplyFrom the days that a provision of the act can apply from
 */
public record DatedAct(
    ActIdentifier id,
    List<ActDate> dates,
    List<ActDate> forTheWholeAct,
    WholeAct appliesFrom,
    Set<LocalDate> canApplyFrom) {

  public DatedAct {
    dates = List.copyOf(dates);
    forTheWholeAct = List.copyOf(forTheWholeAct);
    canApplyFrom = Set.copyOf(canApplyFrom);
  }

  /** Returns what the dates of {@code id} tell ({@link DatesOfAnAct#of(Act, ActIdentifier)}). */
  public static DatedAct of(Act of, ActIdentifier id) {
    return CatalogueRuleBook.seam(DatesOfAnAct.class).of(of, id);
  }

  /**
   * Returns what the dates of {@code id} tell ({@link DatesOfAnAct#of(ActDates, ActIdentifier)}).
   */
  public static DatedAct of(ActDates all, ActIdentifier id) {
    return CatalogueRuleBook.seam(DatesOfAnAct.class).of(all, id);
  }

  /** Returns when the act applies at a place ({@link DatesOfAnAct#applying}). */
  public Optional<Applying> applying(Set<LocalDate> placeDays) {
    return CatalogueRuleBook.seam(DatesOfAnAct.class).applying(this, placeDays);
  }

  /**
   * Returns the states of the act as its dates tell them ({@link DatesOfAnAct#state(DatedAct,
   * Set)}).
   */
  public Periods<LegalState> state(Set<LocalDate> placeDays) {
    return CatalogueRuleBook.seam(DatesOfAnAct.class).state(this, placeDays);
  }

  /** Returns the states of the act itself ({@link DatesOfAnAct#state(DatedAct, Act)}). */
  public Periods<LegalState> state(Act itself) {
    return CatalogueRuleBook.seam(DatesOfAnAct.class).state(this, itself);
  }

  /**
   * Returns the provisional application of the act itself on {@code day} ({@link
   * DatesOfAnAct#provisionallyOn}).
   */
  public Optional<LegalState.AppliesProvisionally> provisionallyOn(Act itself, LocalDate day) {
    return CatalogueRuleBook.seam(DatesOfAnAct.class).provisionallyOn(this, itself, day);
  }
}
