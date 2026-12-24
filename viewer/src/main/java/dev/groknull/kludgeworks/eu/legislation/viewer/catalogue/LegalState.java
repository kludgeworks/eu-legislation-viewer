// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/** The state of an act, or of one change, on a day, with the facts that give it. */
public sealed interface LegalState {

  /** Returns the state. */
  State state();

  /** The day is after the end of validity of the act. */
  @ValueObject
  record NoLongerInForce(LocalDate endOfValidity, List<ActIdentifier> repealedBy)
      implements LegalState {
    public NoLongerInForce {
      repealedBy = List.copyOf(repealedBy);
    }

    @Override
    public State state() {
      return State.NO_LONGER_IN_FORCE;
    }
  }

  /**
   * The day is before the entry into force of the act, and before the day from which it applies
   * provisionally, if it has one.
   *
   * @param entryIntoForce its entry into force, or null if Cellar does not give it
   * @param provisionallyFrom the day from which it applies provisionally, or null if it does not
   */
  @ValueObject
  record NotInForce(@Nullable LocalDate entryIntoForce, @Nullable LocalDate provisionallyFrom)
      implements LegalState {
    @Override
    public State state() {
      return State.NOT_IN_FORCE;
    }
  }

  /** The act is in force, and does not apply yet. */
  @ValueObject
  record NotApplying(Applying applying) implements LegalState {
    @Override
    public State state() {
      return State.NOT_APPLYING;
    }
  }

  /**
   * The act applies in part: a part of it applies, and the whole act does not apply yet. Only an
   * act on its own has this state.
   *
   * @param applying when the act applies
   * @param inFull the date from which the whole act applies, with the clause that sets it. It has a
   *     day.
   */
  @ValueObject
  record InPart(Applying applying, ActDate inFull) implements LegalState {
    public InPart {
      Objects.requireNonNull(inFull.date(), "an act that applies in part has the day it ends");
    }

    @Override
    public State state() {
      return State.IN_PART;
    }

    /** Returns the day from which the whole act applies. */
    public LocalDate inFullFrom() {
      return Objects.requireNonNull(inFull.date());
    }
  }

  /** The act, or the change, applies. */
  @ValueObject
  record Applies(Applying applying) implements LegalState {
    @Override
    public State state() {
      return State.APPLIES;
    }
  }

  /**
   * The act applies provisionally, before it enters into force. It is not in force.
   *
   * @param from the date from which it applies provisionally, with the clause that sets it. It has
   *     a day.
   * @param entryIntoForce its entry into force, or null if Cellar does not give it
   */
  @ValueObject
  record AppliesProvisionally(ActDate from, @Nullable LocalDate entryIntoForce)
      implements LegalState {
    public AppliesProvisionally {
      Objects.requireNonNull(from.date(), "a provisional application has its day");
    }

    @Override
    public State state() {
      return State.APPLIES_PROVISIONALLY;
    }

    /** Returns the day from which the act applies provisionally. */
    public LocalDate day() {
      return Objects.requireNonNull(from.date());
    }
  }

  /**
   * The data does not tell the state.
   *
   * @param why the reason
   * @param applying when the act applies, as far as the data tells, or null if Cellar has no dates
   *     of the act
   */
  @ValueObject
  record NotKnown(Why why, @Nullable Applying applying) implements LegalState {
    @Override
    public State state() {
      return State.NOT_KNOWN;
    }
  }

  /** Why the data does not tell a state. */
  enum Why {
    /** Cellar has no dates of the act. */
    NO_DATES,
    /** A clause sets the day, for example by an event, and Cellar does not give it. */
    A_CLAUSE_SETS_THE_DAY,
    /** The act is in force, and the data does not say from when it applies. */
    IN_FORCE_ONLY,
    /** The act applies from more than one day, and Cellar does not tell the part. */
    BETWEEN_THE_PARTS,
    /** A clause sets one more day that Cellar does not give. */
    ONE_MORE_DAY,
    /**
     * The act applies provisionally in part, and the data does not tell if the change is in that
     * part.
     */
    PROVISIONAL_IN_PART
  }
}
