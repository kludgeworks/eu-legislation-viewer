// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Publication;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Timeline;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The messages that the pages of the catalogue use for a version: what made it, which version gives
 * the law on a day, and its period. It builds no sentence: the words are in the bundle. A line of
 * the page is a list of parts, and the view puts " · " between them.
 */
final class VersionMessages {
  private static final String DAY = "day";
  private static final String FROM = "from";
  private static final String TO = "to";
  private static final String TENSE = "tense";

  private VersionMessages() {}

  /**
   * Returns what made a version, as its card says it.
   *
   * <ul>
   *   <li>For the original version, "the act as published", with its Official Journal reference.
   *   <li>If the Publications Office lists no act, it names the acts that the text of the version
   *       names, from {@code named}.
   *   <li>It names only the acts and corrigenda that change the text in {@code language}, {@code
   *       changing}. It counts the corrigenda without names, if acts are named too.
   *   <li>If the Publications Office lists acts, but none of them changes the text in {@code
   *       language}, it says that the wording is the same as the text before.
   * </ul>
   *
   * @param cite how the page cites an act that {@code act} names
   */
  static Message made(
      Act act,
      Version version,
      List<ActIdentifier> named,
      List<ActIdentifier> changing,
      Language language,
      InTheLanguage versions,
      Function<ActIdentifier, String> cite) {
    if (version.kind() == Version.Kind.ORIGINAL) {
      return act.publication(act.id())
          .map(Publication::journal)
          .map(journal ->
              Message.of("text.made.published.journal").with("journal", journal.reference()))
          .orElseGet(() -> Message.of("text.made.published"));
    }
    if (version.integrates().isEmpty() && !named.isEmpty()) {
      return Message.of("text.made.by").with("acts", names(named, cite));
    }
    if (changing.isEmpty() && !version.integrates().isEmpty()) {
      var before = having(versions, version).flatMap(timeline -> timeline.predecessor(version));
      if (before.isPresent()) {
        return Message.of("text.made.same")
            .with("language", Locale.forLanguageTag(language.iso()))
            .with(DAY, before.orElseThrow().date());
      }
    }
    var acts = changing.stream().filter(each -> !each.corrigendum()).toList();
    var corrigenda = changing.size() - acts.size();
    if (acts.isEmpty()) {
      return corrigenda == 0
          ? Message.of("text.made.none")
          : Message.of("text.made.by").with("acts", names(changing, cite));
    }
    return corrigenda == 0
        ? Message.of("text.made.by").with("acts", names(acts, cite))
        : Message.of("text.made.by.corrigenda")
            .with("acts", names(acts, cite))
            .with("count", corrigenda);
  }

  /**
   * Returns what made a version, where the page has no language to choose by: "the act as
   * published", or the acts that the version integrates, with the corrigenda counted. {@code plain}
   * gives how the page cites an act by its number alone.
   */
  static Message made(Version version, Function<ActIdentifier, String> plain) {
    if (version.kind() == Version.Kind.ORIGINAL) {
      return Message.of("text.made.published");
    }
    var integrates = version.integrates();
    var acts = integrates.stream().filter(each -> !each.corrigendum()).toList();
    var corrigenda = integrates.size() - acts.size();
    if (acts.isEmpty()) {
      return corrigenda == 0
          ? Message.of("text.made.none")
          : Message.of("text.made.by").with("acts", names(integrates, plain));
    }
    return corrigenda == 0
        ? Message.of("text.made.by").with("acts", names(acts, plain))
        : Message.of("text.made.by.corrigenda")
            .with("acts", names(acts, plain))
            .with("count", corrigenda);
  }

  /**
   * Returns the acts that the card of a version names. The hover of its made line lists the
   * publications of these acts.
   *
   * <ul>
   *   <li>For the act as published, returns the act.
   *   <li>Else returns the acts that the version integrates and that change the text in {@code
   *       language} ({@link LawOnADay#madeBy}).
   *   <li>If there are none, returns the acts that its text names.
   * </ul>
   */
  static List<ActIdentifier> makers(
      Act act, Version version, List<ActIdentifier> named, List<ActIdentifier> changing) {
    if (version.kind() == Version.Kind.ORIGINAL) {
      return List.of(act.id());
    }
    return version.integrates().isEmpty() ? named : changing;
  }

  /**
   * Returns the timeline of the act in the language, {@code versions}, if {@code version} is in it.
   * A version can have no text in the language: then the timeline of the language does not tell
   * what is before it or after it.
   */
  private static Optional<Timeline> having(InTheLanguage versions, Version version) {
    return versions.versions().filter(timeline -> timeline.versions().contains(version));
  }

  private static String names(List<ActIdentifier> acts, Function<ActIdentifier, String> cite) {
    return acts.stream().map(cite).collect(Collectors.joining(", "));
  }

  /**
   * Returns which version gives the law on {@code day}, and how long it applies, as the parts of
   * the line under the day on a card. For example, "From the text of 31 December 2021" and "applied
   * until 28 February 2022", or "A new text starts on this day" and "current text" on its first
   * day.
   */
  static List<Message> which(
      Version version,
      LocalDate day,
      LocalDate today,
      InTheLanguage versions,
      WhatTheDatesTell dates) {
    var parts = new ArrayList<Message>();
    parts.add(
        day.equals(version.date())
            ? Message.of("text.starts")
            : Message.of("text.from").with(DAY, version.date()));
    parts.addAll(until(version, today, versions, dates));
    return parts;
  }

  /**
   * Returns how long {@code version} applies, after its first day, as parts that come after another
   * part. For example, "applied until 28 February 2022" and "current text". For the act as
   * published, which was in force before it applied, the parts are those of {@link #period}. It is
   * empty if there is nothing to say.
   */
  static List<Message> until(
      Version version, LocalDate today, InTheLanguage versions, WhatTheDatesTell dates) {
    if (dates.appliesLater() != null) {
      return period(version, today, versions, dates, Position.LATER);
    }
    var parts = new ArrayList<Message>();
    having(versions, version)
        .flatMap(timeline -> timeline.successor(version))
        .ifPresent(after -> {
          var last = after.date().minusDays(1);
          parts.add(Message.of("text.until").with(TENSE, Tense.of(last, today)).with(DAY, last));
        });
    label(versions, version, today).ifPresent(parts::add);
    return parts;
  }

  /**
   * Returns the period of the version, with its label, as the parts of a line. The first part has
   * the form for {@code position}. For example:
   *
   * <ul>
   *   <li>"Applied 15 March 2021 to 30 December 2021"
   *   <li>"Applies from 22 March 2026" and "current text"
   *   <li>For the act as published, the period starts at its entry into force: "In force from 15
   *       November 2015" and "applied 1 February 2016 to 28 February 2016".
   *   <li>An act as published that applies in part says so, and from when it applies in full. An
   *       act with no date for the whole act names the provisions that set the other dates.
   * </ul>
   */
  static List<Message> period(
      Version version,
      LocalDate today,
      InTheLanguage versions,
      WhatTheDatesTell dates,
      Position position) {
    var parts = new ArrayList<Message>();
    var next = having(versions, version).flatMap(timeline -> timeline.successor(version));
    var applies = dates.appliesLater();
    if (applies != null) {
      // The act as published was in force before it applied.
      parts.add(
          Message.of("text.inForceFrom").with("position", position).with(DAY, version.date()));
      parts.add(
          next.map(after -> applied(applies, after.date().minusDays(1), today))
              .orElseGet(() -> applies(applies)));
    } else {
      parts.add(
          next.map(
                  after -> {
                    var last = after.date().minusDays(1);
                    return Message.of("text.period.span")
                        .with(TENSE, Tense.of(last, today))
                        .with(FROM, version.date())
                        .with(TO, last);
                  })
              .orElseGet(() -> Message.of("text.period.from").with(FROM, version.date())));
    }
    label(versions, version, today).ifPresent(parts::add);
    return parts;
  }

  /** Returns from when to when the act as published applied, in whole or in part. */
  private static Message applied(
      WhatTheDatesTell.AppliesLater applies, LocalDate last, LocalDate today) {
    var tense = Tense.of(last, today);
    var from = applies.from();
    if (!applies.inPart()) {
      return Message.of("text.applies.span").with(TENSE, tense).with(FROM, from).with(TO, last);
    }
    return Optional.ofNullable(applies.inFull())
        .filter(day -> !day.isAfter(last))
        .map(full ->
            Message.of("text.applies.inPart.thenFull")
                .with(TENSE, tense)
                .with(FROM, from)
                .with("full", full)
                .with(TO, last))
        .orElseGet(() ->
            Message.of("text.applies.inPart.span")
                .with(TENSE, tense)
                .with(FROM, from)
                .with(TO, last));
  }

  /** Returns from when the act as published applies, where no later version ends its period. */
  private static Message applies(WhatTheDatesTell.AppliesLater applies) {
    var from = applies.from();
    if (!applies.inPart()) {
      return Message.of("text.applies.from").with(FROM, from);
    }
    var full = applies.inFull();
    if (full != null) {
      return Message.of("text.applies.inPart.full").with(FROM, from).with("full", full);
    }
    var provisions = applies.unknownDays().stream().map(ActDate.Provision::cited).toList();
    return provisions.isEmpty()
        ? Message.of("text.applies.inPart").with(FROM, from)
        : Message.of("text.applies.inPart.others")
            .with(FROM, from)
            .with("provisions", String.join(", ", provisions));
  }

  /**
   * Returns the label of the version: "current text" for the version that applies today, "next
   * text" for the version after the current one, if its date is after today. Empty for any other.
   */
  private static Optional<Message> label(InTheLanguage versions, Version version, LocalDate today) {
    var timeline = versions.versions();
    var current = Optional.ofNullable(versions.today());
    if (current.equals(Optional.of(version))) {
      return Optional.of(Message.of("text.label.current"));
    }
    if (version.date().isAfter(today)
        && current
            .flatMap(c -> timeline.flatMap(t -> t.successor(c)))
            .equals(Optional.of(version))) {
      return Optional.of(Message.of("text.label.next"));
    }
    return Optional.empty();
  }
}
