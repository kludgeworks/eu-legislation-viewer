// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActOverTime;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.DeferredApplication;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Divergence;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Eli;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.LawOnADay;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.State;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheStateOnADay.LegalState;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ShortDay;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import org.jetbrains.annotations.PropertyKey;
import org.jspecify.annotations.Nullable;

/**
 * The Reading card of the Read page: the law on the day that the reader asked for. It has the
 * facts, the addresses and the messages of the card. It has no words: the view says each message in
 * the language of the reader. The card shows:
 *
 * <ul>
 *   <li>the day, as its headline
 *   <li>which version that is and how long it applied, as the parts of one line
 *   <li>what made the version
 *   <li>the status lines, where the text is not the law on the day: one line for each act
 *   <li>the consolidated CELEX of the version, with a copy button
 *   <li>the day control, which asks for the law on another day
 * </ul>
 *
 * <p>Before the first version of the act, there is no version: the card shows the day and a dash,
 * and the panel in place of the text says why.
 *
 * @param title the title of the page. For example, "2015/1998 · the law on 14 Feb 2022".
 * @param day the day asked
 * @param version which version applies on the day, and how long it applies, as the parts of a line.
 *     Empty before the first version.
 * @param made what made the version. Null before the first version.
 * @param published how the acts that made the version were published, one line for each act, for
 *     the hover of {@code made}. Null if there are none.
 * @param status the status lines
 * @param celex the consolidated CELEX of the version. Null before the first version.
 * @param eurLex the address of the version on EUR-Lex, in the language of the page. Null before the
 *     first version.
 * @param picker the day control. With two days, it goes to the comparison of the act.
 */
public record ReadingCard(
    Message title,
    LocalDate day,
    List<Message> version,
    @Nullable Message made,
    @Nullable String published,
    Status status,
    @Nullable String celex,
    @Nullable String eurLex,
    DayView picker) {

  /** How many status lines show before the reader asks for all. */
  private static final int SHOWN = 3;

  private static final String TENSE = "tense";
  private static final String FROM = "from";
  private static final String COUNT = "count";

  public ReadingCard {
    version = List.copyOf(version);
  }

  /**
   * The status lines of the Read page: where the text that the reader gets is not the law on the
   * day. One line is for one act: the act, its state on the day, the date, and how many provisions.
   * The acts that get a line are the act itself while its application is deferred, first, and the
   * acts of {@link LawOnADay#divergences}. The tense obeys the day.
   *
   * @param lines the first lines, three at most
   * @param more the other lines, which show when the reader asks for all
   */
  public record Status(List<Line> lines, List<Line> more) {
    public Status {
      lines = List.copyOf(lines);
      more = List.copyOf(more);
    }

    /** Returns how many lines there are. */
    public int size() {
      return lines.size() + more.size();
    }
  }

  /**
   * One status line, about one act.
   *
   * @param act the act, as cited. For example, "2022/1190".
   * @param href the address of the page of the act, for an amending act. Null for the act itself.
   * @param words the rest of the line, one message for each sentence: the state, the date and the
   *     count
   */
  public record Line(String act, @Nullable String href, List<Message> words) {
    public Line {
      words = List.copyOf(words);
    }
  }

  /**
   * Returns the Reading card of the law on {@code asked}, which {@code version} of the act gives.
   *
   * @param today the date today
   * @param named the acts that the text of the version names and the text of the version before
   *     does not. They are used for a version for which the Publications Office lists no acts.
   * @param law the text and the law on {@code asked}. It tells where the text is not the law.
   * @param versions the versions of the act in the language
   * @param dates what the dates of the act tell the page
   * @param cite how the page cites an act that the act names
   * @param plain how the page cites an act by its number alone
   */
  public static ReadingCard of(
      ActOverTime overTime,
      Version version,
      LocalDate asked,
      LocalDate today,
      List<ActIdentifier> named,
      LawOnADay law,
      InTheLanguage versions,
      WhatTheDatesTell dates,
      Function<ActIdentifier, String> cite,
      Function<ActIdentifier, String> plain) {
    var act = overTime.act();
    var language = overTime.language();
    var eli = Objects.requireNonNull(act.eli(), () -> act.id() + " has no ELI to link by");
    var makers = VersionMessages.makers(act, version, named, law.madeBy());
    return new ReadingCard(
        title(plain.apply(act.id()), asked),
        asked,
        VersionMessages.which(version, asked, today, versions, dates),
        VersionMessages.made(act, version, named, law.madeBy(), language, versions, cite),
        makers.isEmpty() ? null : act.citations(makers, cite, language),
        status(overTime, law, today, cite, plain),
        version.celex(),
        version.eurLex(language).toString(),
        DayView.of(
            overTime,
            asked,
            null,
            Links.act(eli, language),
            Links.compare(eli, language),
            null,
            cite));
  }

  /**
   * Returns the Reading card of the law on {@code asked}, a day before the first version of the
   * act. There is no version: the card shows the day and a dash. {@code cite} gives how the page
   * cites an act that the act names, and {@code plain} how it cites an act by its number alone.
   */
  public static ReadingCard before(
      ActOverTime overTime,
      LocalDate asked,
      Function<ActIdentifier, String> cite,
      Function<ActIdentifier, String> plain) {
    var act = overTime.act();
    var language = overTime.language();
    var eli = Objects.requireNonNull(act.eli(), () -> act.id() + " has no ELI to link by");
    return new ReadingCard(
        title(plain.apply(act.id()), asked),
        asked,
        List.of(),
        null,
        null,
        new Status(List.of(), List.of()),
        null,
        null,
        DayView.of(
            overTime,
            asked,
            null,
            Links.act(eli, language),
            Links.compare(eli, language),
            null,
            cite));
  }

  /**
   * Returns the title of the page, with {@code cited}, how the page cites the act. For example,
   * "2015/1998 · the law on 14 Feb 2022".
   */
  public static Message title(String cited, LocalDate asked) {
    return Message.of("read.title").with("cited", cited).with("day", new ShortDay(asked));
  }

  private static Status status(
      ActOverTime overTime,
      LawOnADay law,
      LocalDate today,
      Function<ActIdentifier, String> cite,
      Function<ActIdentifier, String> plain) {
    var act = overTime.act();
    var eli = Objects.requireNonNull(act.eli(), () -> act.id() + " has no ELI to link by");
    var asked = law.day();
    var all = new ArrayList<Line>();
    Optional.ofNullable(law.provisional())
        .ifPresent(provisional -> all.add(provisional(act, provisional, asked, today, cite)));
    Optional.ofNullable(law.deferredApplication())
        .ifPresent(deferred -> all.add(deferred(act, deferred, asked, today, cite)));
    law.divergences().stream()
        .map(each -> line(overTime, each, eli, asked, today, cite, plain))
        .forEach(all::add);
    var shown = Math.min(all.size(), SHOWN);
    return new Status(all.subList(0, shown), all.subList(shown, all.size()));
  }

  /**
   * Returns the line of the act itself while its application is deferred. For example, "2018/1862
   * applied in part. It applies in full from 7 March 2023 · Article 79(5) of 2018/1862."
   */
  private static Line deferred(
      Act act,
      DeferredApplication deferred,
      LocalDate asked,
      LocalDate today,
      Function<ActIdentifier, String> cite) {
    var cited = cite.apply(act.id());
    var from = dated(deferred.day(), deferred.inFull(), cited);
    return new Line(
        cited,
        null,
        List.of(
            state(deferred.partial() ? State.IN_PART : State.NOT_APPLYING, asked, today),
            Message.of(deferred.partial() ? "status.applies.inFull" : "status.applies.from")
                .with(TENSE, applies(deferred.day(), today))
                .with(FROM, from)));
  }

  /**
   * Returns the line of the act itself while it applies provisionally. For example, "22026A00184
   * applies provisionally. It is not in force yet, and its entry into force is not known. It
   * applies provisionally from 1 May 2026 · Article 23.3.2 of 22026A00184. 22026X00868 set the
   * day."
   */
  private static Line provisional(
      Act act,
      LegalState.AppliesProvisionally provisional,
      LocalDate asked,
      LocalDate today,
      Function<ActIdentifier, String> cite) {
    var cited = cite.apply(act.id());
    var tense = Tense.of(asked, today);
    var sentences = new ArrayList<Message>();
    sentences.add(state(State.APPLIES_PROVISIONALLY, asked, today));
    sentences.add(
        provisional.entryIntoForce() == null
            ? Message.of("act.state.provisionalNotInForce").with(TENSE, tense)
            : Message.of("act.state.provisionalEntersIntoForce")
                .with(TENSE, tense)
                .with("day", provisional.entryIntoForce()));
    sentences.add(
        Message.of("status.provisional.from")
            .with(TENSE, tense)
            .with(FROM, dated(provisional.day(), provisional.from(), cited)));
    var setBy = provisional.from().clause().setBy();
    if (!setBy.isEmpty()) {
      sentences.add(
          Message.of("act.state.provisionalSetBy").with("acts", setBy.stream().map(cite).toList()));
    }
    return new Line(cited, null, sentences);
  }

  private static Line line(
      ActOverTime overTime,
      Divergence divergence,
      Eli eli,
      LocalDate asked,
      LocalDate today,
      Function<ActIdentifier, String> cite,
      Function<ActIdentifier, String> plain) {
    var cited = cite.apply(divergence.act());
    var from = divergence.appliesFrom();
    var count =
        (int) divergence.places().stream().map(place -> place.place().words()).distinct().count();
    var words =
        switch (divergence.kind()) {
          case PROSPECTIVE ->
              sentences(
                  state(State.NOT_APPLYING, asked, today),
                  Message.of("status.applies.from")
                      .with(TENSE, applies(from, today))
                      .with(FROM, dated(from, divergence.applies(), cited)),
                  "status.count.note",
                  count);
          case PENDING -> {
            var included = divergence.included();
            yield sentences(
                Message.of("status.pending.from")
                    .with(TENSE, applies(from, today))
                    .with(FROM, dated(from, divergence.applies(), cited)),
                included == null
                    ? Message.of("status.pending.notShown")
                    : Message.of("status.pending.shown").with("day", included.date()),
                "status.count.notInText",
                count);
          }
          case UNDATED -> {
            var clause =
                overTime
                    .applying(divergence.act())
                    .map(applying ->
                        HistoryMessages.clause(applying.dates(), plain.apply(divergence.act())))
                    .orElse(null);
            yield sentences(
                state(State.NOT_KNOWN, asked, today),
                clause == null
                    ? Message.of("act.dates.setBy.none")
                    : Message.of("act.dates.setBy").with("clause", clause),
                "status.count.notInText",
                count);
          }
        };
    return new Line(
        cited,
        Links.amending(
            eli, divergence.act(), asked.equals(today) ? null : asked, overTime.language()),
        words);
  }

  /**
   * Returns the two sentences of a line. If {@code count} is not zero, the message of {@code
   * counted} is after them, with the count.
   */
  private static List<Message> sentences(
      Message first,
      Message second,
      @PropertyKey(resourceBundle = Words.BUNDLE) String counted,
      int count) {
    var sentences = new ArrayList<>(List.of(first, second));
    if (count > 0) {
      sentences.add(Message.of(counted).with(COUNT, count));
    }
    return sentences;
  }

  /** Returns the state of an act on the day, as the start of a line after the act. */
  private static Message state(State state, LocalDate asked, LocalDate today) {
    var key =
        switch (state) {
          case IN_PART -> "status.state.inPart";
          case APPLIES_PROVISIONALLY -> "status.state.appliesProvisionally";
          case NOT_APPLYING -> "status.state.notApplying";
          case NOT_KNOWN -> "status.state.notKnown";
          case APPLIES, NOT_IN_FORCE, NO_LONGER_IN_FORCE ->
              throw new IllegalStateException("No status line says the state " + state);
        };
    return Message.of(key).with(TENSE, Tense.of(asked, today));
  }

  /** Returns the tense of "applies from a day": the present for a day after today. */
  private static Tense applies(LocalDate from, LocalDate today) {
    return from.isAfter(today) ? Tense.PRESENT : Tense.PAST;
  }

  /**
   * Returns {@code day} with the first provision that sets {@code date} of the act that {@code of}
   * cites, if the data names one. For example, "7 March 2023 · Article 79(5) of 2018/1862".
   */
  private static Message dated(LocalDate day, ActDate date, String of) {
    var clause =
        date.clause().provisions().stream()
            .findFirst()
            .map(provision ->
                Message.of("clause").with("provisions", provision.cited()).with("act", of))
            .orElse(null);
    return Dated.day(day, List.of(date), clause);
  }
}
