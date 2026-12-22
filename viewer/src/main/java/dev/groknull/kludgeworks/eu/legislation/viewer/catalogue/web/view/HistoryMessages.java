// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.History;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.State;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheStateOnADay.LegalState;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheStateOnADay.Stands;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import org.jetbrains.annotations.PropertyKey;
import org.jspecify.annotations.Nullable;

/**
 * The messages of the history of an act: which message says each fact, and with which arguments. It
 * builds no sentence. The words are in the bundle, and the page says them in the language of the
 * reader. The rules are the act's ({@link History}).
 */
final class HistoryMessages {
  private static final String TENSE = "tense";
  private static final String CITED = "cited";
  private static final String COUNT = "count";
  private static final String CLAUSE = "clause";
  private static final String FROM = "from";
  private static final String DAY = "day";

  private HistoryMessages() {}

  /**
   * Returns the state of the act itself, as one message for each sentence. For example, "2018/1862
   * applied in part." and "It applies in full from 7 March 2023 · Article 79 of 2018/1862."
   *
   * @param cited how the page cites the act by its number alone, for the clauses of its dates
   */
  static List<Message> own(History history, LegalState state, Tense tense, String cited) {
    var sentences = new ArrayList<Message>();
    switch (state) {
      case LegalState.NoLongerInForce ended -> {
        sentences.add(stated("act.state.noLongerInForce", history, tense));
        sentences.add(Message.of("act.state.endOfValidity").with(DAY, ended.endOfValidity()));
        if (!history.repealedBy().isEmpty()) {
          sentences.add(
              Message.of("act.state.repealedBy")
                  .with(
                      "acts",
                      history.repealedBy().stream().map(History.Reference::cited).toList()));
        }
      }
      case LegalState.NotInForce before -> {
        sentences.add(stated("act.state.notInForce", history, tense));
        sentences.add(
            before.entryIntoForce() == null
                ? Message.of("act.state.entryIntoForceNotKnown")
                : Message.of("act.state.entryIntoForce").with(DAY, before.entryIntoForce()));
        if (before.provisionallyFrom() != null) {
          sentences.add(
              Message.of("act.state.provisionalFrom")
                  .with(FROM, dated(history, cited, before.provisionallyFrom())));
        }
      }
      case LegalState.Applies applies -> {
        sentences.add(stated("act.state.applies", history, tense));
        from(history, cited, applies.applying()).ifPresent(sentences::add);
      }
      case LegalState.AppliesProvisionally provisional -> {
        sentences.add(stated("act.state.appliesProvisionally", history, tense));
        sentences.add(
            Message.of("act.state.provisionalFrom")
                .with(FROM, dated(history, cited, provisional.day())));
        sentences.add(
            provisional.entryIntoForce() == null
                ? Message.of("act.state.provisionalNotInForce").with(TENSE, tense)
                : Message.of("act.state.provisionalEntersIntoForce")
                    .with(TENSE, tense)
                    .with(DAY, provisional.entryIntoForce()));
      }
      case LegalState.NotApplying not -> {
        sentences.add(stated("act.state.notApplying", history, tense));
        from(history, cited, not.applying()).ifPresent(sentences::add);
      }
      case LegalState.InPart part -> {
        sentences.add(stated("act.state.inPart", history, tense));
        sentences.add(
            Message.of("act.state.inFull").with(FROM, dated(history, cited, part.inFullFrom())));
      }
      case LegalState.NotKnown unknown -> {
        sentences.add(stated("act.state.notKnown", history, tense));
        sentences.add(Message.of("act.state.noDay"));
        if (unknown.applying() instanceof Applying.FromMoreThanOneDay parts) {
          from(history, cited, parts).ifPresent(sentences::add);
          if (!history.unknownDays().isEmpty()) {
            sentences.add(
                Message.of("act.state.otherParts")
                    .with(
                        "provisions",
                        history.unknownDays().stream()
                            .map(ActDate.Provision::cited)
                            .collect(Collectors.joining(", "))));
          }
        }
      }
    }
    return sentences;
  }

  private static Message stated(
      @PropertyKey(resourceBundle = Words.BUNDLE) String key, History history, Tense tense) {
    return Message.of(key).with(TENSE, tense).with(CITED, history.reference().cited());
  }

  /** Returns the sentence that says from when the act applies, or empty. */
  private static Optional<Message> from(History history, String cited, Applying applying) {
    return switch (applying) {
      case Applying.From one ->
          Optional.of(Message.of("act.state.from").with(FROM, dated(history, cited, one.day())));
      case Applying.FromMoreThanOneDay parts ->
          Optional.of(
              Message.of("act.state.firstPart").with(FROM, dated(history, cited, parts.first())));
      case Applying.SetBy _, Applying.InForce _ -> Optional.empty();
    };
  }

  /** Returns {@code day} with the clause of the act that sets its dates on that day, if any. */
  private static Message dated(History history, String cited, LocalDate day) {
    var on = history.dates().stream().filter(date -> day.equals(date.date())).toList();
    return Dated.day(day, on, clause(on, cited));
  }

  /**
   * Returns the provisions that set {@code dates}, cited with their act. {@code dates} are dates of
   * the act that {@code act} cites. For example, "Article 2 of 2023/566". Returns null if the data
   * names no provision.
   */
  static @Nullable Message clause(List<ActDate> dates, String act) {
    var provisions = new LinkedHashSet<ActDate.Provision>();
    dates.forEach(date -> provisions.addAll(date.clause().provisions()));
    return provisions.isEmpty()
        ? null
        : Message.of(CLAUSE)
            .with(
                "provisions",
                provisions.stream().map(ActDate.Provision::cited).collect(Collectors.joining(", ")))
            .with("act", act);
  }

  /**
   * Returns the dates of an amending act with the clause that sets them. {@code act} cites the act
   * by its number alone. {@code applying} is when it applies, or null if the data has no dates of
   * it. For example, "From 1 June 2017 · Article 2 of 2017/815".
   */
  static Message dates(String act, @Nullable Applying applying) {
    if (applying == null) {
      return Message.of("act.dates.none");
    }
    var clause = clause(applying.dates(), act);
    return switch (applying) {
      case Applying.From from ->
          Message.of("act.dates.from").with(FROM, Dated.day(from.day(), from.dates(), clause));
      case Applying.FromMoreThanOneDay parts -> {
        var days =
            parts.starts().stream().map(start -> Dated.day(start.day(), parts.dates())).toList();
        yield clause == null
            ? Message.of("act.dates.days").with("days", days)
            : Message.of("act.dates.days.clause").with("days", days).with(CLAUSE, clause);
      }
      case Applying.SetBy _ ->
          clause == null
              ? Message.of("act.dates.setBy.none")
              : Message.of("act.dates.setBy").with(CLAUSE, clause);
      case Applying.InForce inForce ->
          Message.of("act.dates.inForce")
              .with(FROM, Dated.day(inForce.day(), inForce.dates(), clause));
    };
  }

  /**
   * Returns the label of a state. {@code dated} is false for an amending act that the data has no
   * dates of. For example, "In force, did not apply yet".
   */
  static Message label(State state, boolean dated, Tense tense) {
    var key =
        switch (state) {
          case NOT_IN_FORCE -> "state.label.notInForce";
          case NO_LONGER_IN_FORCE -> "state.label.noLongerInForce";
          case APPLIES -> "state.label.applies";
          case APPLIES_PROVISIONALLY -> "state.label.appliesProvisionally";
          case IN_PART -> "state.label.inPart";
          case NOT_APPLYING -> "state.label.notApplying";
          case NOT_KNOWN -> dated ? "state.label.notKnown" : "state.label.noDates";
        };
    return Message.of(key).with(TENSE, tense);
  }

  /**
   * Returns how many changes are in each state, one message for each state that has changes. It is
   * empty where all the changes are in one state.
   */
  static List<Message> counts(Stands stands, Tense tense) {
    var counts = new ArrayList<Message>();
    if (stands.applies() > 0) {
      counts.add(counted("state.counts.applies", stands.applies(), tense));
    }
    if (stands.notApplying() > 0) {
      counts.add(counted("state.counts.notApplying", stands.notApplying(), tense));
    }
    if (stands.notKnown() > 0) {
      counts.add(counted("state.counts.notKnown", stands.notKnown(), tense));
    }
    return counts.size() < 2 ? List.of() : counts;
  }

  private static Message counted(
      @PropertyKey(resourceBundle = Words.BUNDLE) String key, int count, Tense tense) {
    return Message.of(key).with(TENSE, tense).with(COUNT, count);
  }
}
