// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.State;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Alternatives;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/**
 * The messages for one change that an amending act made to a provision: what the act did, and the
 * state of the change on a day. The history of a provision and the steps of a comparison show them.
 * The rules are of the domain: this class only chooses the message for a result.
 */
final class ChangeMessages {
  private static final String TENSE = "tense";
  private static final String FROM = "from";

  private ChangeMessages() {}

  /**
   * Returns what an act did at a place, as the end of a line that starts with the act. For example,
   * "replaced point 1.0.3." With no place, it says "it".
   *
   * @param place the place in words, as the data of the act has it, or null for the provision of
   *     the line
   */
  static Message did(Amendment.Role role, @Nullable String place) {
    return place == null
        ? Message.of("change.did.it").with("role", role)
        : Message.of("change.did").with("role", role).with("place", place);
  }

  /**
   * Returns the state of one change on a day, as one or two sentences. Returns null where the data
   * gives nothing to say: a change that applies with no day, or a day that another act sets.
   *
   * @param amending the act that made the change
   * @param appliesFrom the day from which the change applies, or null if the data gives none
   * @param whole when the act applies, or null if the data has no dates of it
   */
  static @Nullable Message statement(
      Act act,
      ActIdentifier amending,
      @Nullable LocalDate appliesFrom,
      State state,
      @Nullable Applying whole,
      Tense tense) {
    return switch (state) {
      case APPLIES ->
          appliesFrom == null
              ? null
              : Message.of("change.applies")
                  .with(TENSE, tense)
                  .with(FROM, dated(act, amending, appliesFrom));
      case APPLIES_PROVISIONALLY ->
          appliesFrom == null
              ? null
              : Message.of("change.appliesProvisionally")
                  .with(TENSE, tense)
                  .with(FROM, dated(act, amending, appliesFrom));
      case NOT_APPLYING ->
          appliesFrom == null
              ? Message.of("change.notApplying").with(TENSE, tense)
              : Message.of("change.notApplying.from")
                  .with(TENSE, tense)
                  .with(FROM, dated(act, amending, appliesFrom));
      case NOT_IN_FORCE -> Message.of("change.notInForce").with(TENSE, tense);
      case NOT_KNOWN -> unknown(amending, whole);
      case IN_PART, NO_LONGER_IN_FORCE ->
          throw new IllegalStateException(
              "The state of one change is never in part, nor no longer in force");
    };
  }

  /** Returns {@code day} with the clause of {@code amending} that sets its dates on that day. */
  private static Message dated(Act act, ActIdentifier amending, LocalDate day) {
    var on =
        act.dates().datesOf(amending).stream().filter(date -> day.equals(date.date())).toList();
    return Dated.day(day, on, HistoryMessages.clause(on, amending));
  }

  /**
   * Returns why the data does not tell whether the change applies, or null for a day set later. For
   * an act that applies from more than one day, it gives the days, each with the note of its
   * source: "1 August 2022 or 15 October 2026 (the sources do not agree)".
   */
  private static @Nullable Message unknown(ActIdentifier amending, @Nullable Applying applying) {
    if (applying == null) {
      return Message.of("act.dates.none");
    }
    return switch (applying) {
      case Applying.FromMoreThanOneDay parts -> {
        var days =
            new Alternatives(
                parts.starts().stream()
                    .map(start -> Dated.day(start.day(), parts.dates()))
                    .toList());
        var clause = HistoryMessages.clause(parts.dates(), amending);
        yield clause == null
            ? Message.of("change.unknown.days").with("days", days)
            : Message.of("change.unknown.days.clause").with("days", days).with("clause", clause);
      }
      case Applying.SetBy _ -> null;
      case Applying.From _, Applying.InForce _ -> Message.of("change.unknown.day");
    };
  }
}
