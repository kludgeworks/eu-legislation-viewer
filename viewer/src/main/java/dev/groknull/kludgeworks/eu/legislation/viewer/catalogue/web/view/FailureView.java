// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Eli;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheStateOnADay.LegalState;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.Failure;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import org.jetbrains.annotations.PropertyKey;
import org.jspecify.annotations.Nullable;

/**
 * A panel that says why a text could not be made. The panel shows in place of the text, at the
 * address that the reader asked for. It has words for each kind of failure, and only the actions
 * that can help. "Try again" posts to the page itself. It shows only where trying again may help,
 * as {@link Failure#retryable()} tells.
 *
 * @param fault whether the failure is a fault of the source or of the viewer, rather than how
 *     things are
 * @param heading what happened. For example, "The Publications Office did not answer".
 * @param words what the failure means for the reader
 * @param facts which version failed, and other facts that may help. For example, the languages that
 *     the version is in.
 * @param retry the address that "Try again" posts to, which is the page. Null where trying again
 *     cannot help.
 * @param actions the links that can help, the most likely first
 * @param reference the reference to quote in a report. Null where a report cannot help.
 */
public record FailureView(
    boolean fault,
    Message heading,
    Message words,
    List<Fact> facts,
    @Nullable String retry,
    List<Action> actions,
    @Nullable String reference) {

  private static final String DAY = "day";
  private static final String TENSE = "tense";
  private static final String LANGUAGE = "language";

  public FailureView {
    facts = List.copyOf(facts);
    actions = List.copyOf(actions);
  }

  /**
   * Returns the panel for the page of {@code version}, at {@code self}. The text of the version in
   * {@code language} could not be made, as {@code failed} tells. {@code versions} are the versions
   * of the act in the language. {@code plain} gives how the page cites an act by its number alone.
   */
  public static FailureView reading(
      Act act,
      Version version,
      Text.Failed failed,
      Language language,
      String self,
      InTheLanguage versions,
      Function<ActIdentifier, String> plain) {
    return of(
        act,
        version,
        failed.failure(),
        trace(version, failed, language),
        language,
        self,
        List.of(),
        versions,
        plain);
  }

  /**
   * Returns the panel for the page of {@code version}, at {@code self}, when the Publications
   * Office lists no text of it in {@code language}. The panel is the same as for a text that has no
   * Formex. For example, it says "Not available in Irish" and gives the languages that the version
   * is in. {@code plain} gives how the page cites an act by its number alone.
   */
  public static FailureView missing(
      Act act,
      Version version,
      Language language,
      String self,
      InTheLanguage versions,
      Function<ActIdentifier, String> plain) {
    return of(act, version, Failure.NO_FORMEX, null, language, self, List.of(), versions, plain);
  }

  /**
   * Returns the panel for the comparison of {@code from} with {@code to}, at {@code self}, when the
   * text of {@code failed} could not be made. {@code failed} is one of the two ends. The panel is
   * the same as for the page of {@code failed}. Its first action is the comparison of the versions
   * on each side of {@code failed}, if both exist. {@code plain} gives how the page cites an act by
   * its number alone.
   */
  public static FailureView comparing(
      Act act,
      Version from,
      Version to,
      Version failed,
      Text.Failed text,
      Language language,
      String self,
      InTheLanguage versions,
      Function<ActIdentifier, String> plain) {
    var eli = eli(act);
    var timeline = versions.versions();
    var earlier =
        failed.equals(from) ? timeline.flatMap(t -> t.predecessor(from)) : Optional.of(from);
    var later = failed.equals(to) ? timeline.flatMap(t -> t.successor(to)) : Optional.of(to);
    var instead = new ArrayList<Action>();
    if (earlier.isPresent() && later.isPresent()) {
      instead.add(
          Action.button(
              Message.of("failure.action.compareEitherSide"),
              Links.compare(eli, earlier.orElseThrow(), later.orElseThrow(), language)));
    }
    return of(
        act,
        failed,
        text.failure(),
        trace(failed, text, language),
        language,
        self,
        instead,
        versions,
        plain);
  }

  /**
   * Returns the panel for the law on {@code asked}, a day before the first version of {@code act},
   * in {@code language}. Nothing moves the day: the panel says that the act didn't exist yet, or
   * wasn't in force yet if it was adopted by then, and when it was adopted and came into force. Its
   * actions are the act as it first came into force, and the act in the Official Journal. The tense
   * of each day obeys {@code today}. {@code dates} tell whether the act was adopted by then, and
   * whether it applies provisionally from its first version. {@code cited} is how the page cites
   * the act.
   */
  public static FailureView before(
      Act act,
      LocalDate asked,
      LocalDate today,
      Language language,
      WhatTheDatesTell dates,
      String cited) {
    var first = act.timeline().versions().getFirst().date();
    return before(
        act,
        asked,
        today,
        language,
        dates,
        cited,
        Action.button(
            dates.provisional() != null
                ? Message.of("failure.action.readFrom").with(DAY, first)
                : Message.of("failure.action.readFirst"),
            Links.read(eli(act), first, language)));
  }

  private static FailureView before(
      Act act,
      LocalDate asked,
      LocalDate today,
      Language language,
      WhatTheDatesTell dates,
      String cited,
      Action instead) {
    var first = act.timeline().versions().getFirst().date();
    var adopted = act.dateOfDocument();
    return new FailureView(
        false,
        Message.of(dates.adopted() ? "failure.before.notInForce" : "failure.before.notExisting")
            .with("cited", cited)
            .with(DAY, asked),
        Optional.ofNullable(dates.provisional())
            .map(each -> provisionally(each, adopted, first, today))
            .orElseGet(() ->
                adopted == null
                    ? Message.of("failure.before.cameIntoForce").with("first", first)
                    : Message.of("failure.before.adopted")
                        .with("adopted", adopted)
                        .with("first", first)),
        List.of(),
        null,
        List.of(
            instead,
            Action.link(
                Message.of("failure.action.journal"), act.id().eurLex(language).toString())),
        null);
  }

  /**
   * Returns the panel in place of the changes, when From, {@code asked}, is a day before the first
   * version of {@code act}. It says what {@link #before(Act, LocalDate, LocalDate, Language,
   * WhatTheDatesTell, String)} says. Its first button compares from the day the act came into force
   * with the law on {@code to}.
   */
  public static FailureView comparingBefore(
      Act act,
      LocalDate asked,
      LocalDate to,
      LocalDate today,
      Language language,
      WhatTheDatesTell dates,
      String cited) {
    var first = act.timeline().versions().getFirst().date();
    return before(
        act,
        asked,
        today,
        language,
        dates,
        cited,
        Action.button(
            Message.of("failure.action.compareFrom").with(DAY, first),
            Links.compare(eli(act), first, to, language)));
  }

  /**
   * Returns what the panel says of an act whose first version starts on {@code first}, the day from
   * which it applies provisionally: when it was adopted, if the data gives it, and when it enters
   * into force, or that the data does not give it. It applied provisionally if it entered into
   * force on or before {@code today}.
   */
  private static Message provisionally(
      LegalState.AppliesProvisionally provisional,
      @Nullable LocalDate adopted,
      LocalDate first,
      LocalDate today) {
    var entry = provisional.entryIntoForce();
    var tense = entry != null && !entry.isAfter(today) ? Tense.PAST : Tense.PRESENT;
    if (adopted == null) {
      return entry == null
          ? Message.of("failure.before.provisional").with(TENSE, tense).with("first", first)
          : Message.of("failure.before.provisional.entersIntoForce")
              .with(TENSE, tense)
              .with("first", first)
              .with("entryTense", Tense.of(entry, today))
              .with("entry", entry);
    }
    return entry == null
        ? Message.of("failure.before.provisional.adopted")
            .with("adopted", adopted)
            .with(TENSE, tense)
            .with("first", first)
        : Message.of("failure.before.provisional.adopted.entersIntoForce")
            .with("adopted", adopted)
            .with(TENSE, tense)
            .with("first", first)
            .with("entryTense", Tense.of(entry, today))
            .with("entry", entry);
  }

  /**
   * Returns the panel for the act, at {@code self}, when none of its texts in the language could be
   * made, as {@code preparation} tells. The panel says "This act couldn't be prepared" and gives
   * the first failure. If the reader made a search, {@code results} gives it, and the panel links
   * back to its results.
   */
  public static FailureView act(
      Act act, Preparation preparation, String self, Frame.@Nullable Results results) {
    var failures =
        preparation.texts().values().stream().map(Text::failure).filter(Objects::nonNull).toList();
    var size = preparation.size();
    var eurLex =
        Action.link(
            Message.of("failure.action.eurLex"),
            act.id().eurLex(preparation.language()).toString());
    return new FailureView(
        true,
        Message.of("failure.act.heading"),
        Message.of("failure.act.words")
            .with("count", size)
            .with(
                "reason",
                failures.isEmpty()
                    ? Message.of("failure.reason.unknown")
                    : reason(failures.getFirst())),
        List.of(),
        failures.stream().anyMatch(Failure::retryable) ? self : null,
        results == null
            ? List.of(eurLex)
            : List.of(
                eurLex,
                Action.link(
                    Message.of("failure.action.results").with("words", results.words()),
                    results.href())),
        null);
  }

  private static FailureView of(
      Act act,
      Version version,
      Failure failure,
      @Nullable String trace,
      Language language,
      String self,
      List<Action> first,
      InTheLanguage versions,
      Function<ActIdentifier, String> plain) {
    var eli = eli(act);
    var celex = version.celex();
    var actions = new ArrayList<>(first);
    var facts = new ArrayList<Fact>();
    facts.add(
        new Fact(
            Message.of("failure.fact.text"),
            Message.of("failure.fact.text.detail")
                .with("celex", celex)
                .with(DAY, version.date())
                .with("made", VersionMessages.made(version, plain))));
    if (failure == Failure.NO_FORMEX) {
      var others = version.languages().stream().filter(each -> each != language).toList();
      if (!others.isEmpty()) {
        facts.add(
            new Fact(
                Message.of("failure.fact.existsIn"),
                Message.of("failure.fact.languages")
                    .with("languages", others.stream().map(FailureView::named).toList())));
        var other = others.contains(Language.ENG) ? Language.ENG : others.getFirst();
        actions.add(
            Action.button(
                Message.of("failure.action.readIn").with(LANGUAGE, named(other)),
                Links.read(eli, version, other)));
      }
    }
    var timeline = versions.versions();
    // Find the versions before and after by date. The version may not be in the timeline of the
    // language.
    timeline
        .flatMap(t -> t.lastBefore(version.date()))
        .ifPresent(before ->
            actions.add(
                Action.button(
                    Message.of("failure.action.readBefore").with(DAY, before.date()),
                    Links.read(eli, before, language))));
    timeline
        .flatMap(t -> t.firstAfter(version.date()))
        .ifPresent(after ->
            actions.add(
                Action.button(
                    Message.of("failure.action.readAfter").with(DAY, after.date()),
                    Links.read(eli, after, language))));
    actions.add(
        Action.link(
            Message.of("failure.action.thisOnEurLex"), version.eurLex(language).toString()));
    var reference = trace;
    var copy = copy(failure);
    var heading = Message.of(copy.heading()).with(LANGUAGE, named(language));
    var words = Message.of(copy.words()).with("celex", celex).with(LANGUAGE, named(language));
    return switch (failure) {
      case UNAVAILABLE -> new FailureView(true, heading, words, facts, self, actions, null);
      case NO_FORMEX, OUT_OF_SCOPE ->
          new FailureView(false, heading, words, facts, null, actions, null);
      case MISFILED -> new FailureView(true, heading, words, facts, null, actions, reference);
      case UNSUPPORTED -> new FailureView(false, heading, words, facts, null, actions, reference);
      case ERROR -> new FailureView(true, heading, words, facts, self, actions, reference);
    };
  }

  /** The heading and body keys for a conversion failure panel. */
  private record Copy(
      @PropertyKey(resourceBundle = Words.BUNDLE) String heading,
      @PropertyKey(resourceBundle = Words.BUNDLE) String words) {}

  /** Returns the heading and body keys for {@code failure}. */
  private static Copy copy(Failure failure) {
    return switch (failure) {
      case UNAVAILABLE -> new Copy("failure.unavailable.heading", "failure.unavailable.words");
      case NO_FORMEX -> new Copy("failure.noFormex.heading", "failure.noFormex.words");
      case MISFILED -> new Copy("failure.misfiled.heading", "failure.misfiled.words");
      case UNSUPPORTED -> new Copy("failure.unsupported.heading", "failure.unsupported.words");
      case OUT_OF_SCOPE -> new Copy("failure.outOfScope.heading", "failure.outOfScope.words");
      case ERROR -> new Copy("failure.error.heading", "failure.error.words");
    };
  }

  /** Returns the one-line summary reason message for {@code failure}. */
  private static Message reason(Failure failure) {
    return switch (failure) {
      case UNAVAILABLE -> Message.of("failure.reason.unavailable");
      case NO_FORMEX -> Message.of("failure.reason.noFormex");
      case MISFILED -> Message.of("failure.reason.misfiled");
      case UNSUPPORTED -> Message.of("failure.reason.unsupported");
      case OUT_OF_SCOPE -> Message.of("failure.reason.outOfScope");
      case ERROR -> Message.of("failure.reason.error");
    };
  }

  /** Returns {@code language} as a message shows it: by its name, in the language of the reader. */
  private static Locale named(Language language) {
    return Locale.forLanguageTag(language.iso());
  }

  private static String trace(Version version, Text.Failed failed, Language language) {
    var reference = version.celex() + " · " + language.code().toLowerCase(Locale.ROOT);
    return failed.trace() == null ? reference : reference + " · " + failed.trace();
  }

  private static Eli eli(Act act) {
    return Objects.requireNonNull(act.eli(), () -> act.id() + " has no ELI to link by");
  }

  /**
   * A fact about the version. For example, the term "Version" with the detail "02015R1998-20230401,
   * from 1 April 2023 · made by 2023/566".
   */
  public record Fact(Message term, Message detail) {}

  /**
   * A link that can help.
   *
   * @param button whether the link shows as a button. The ways to continue in the viewer are
   *     buttons. The links to EUR-Lex are plain links.
   */
  public record Action(Message label, String href, boolean button) {
    /**
     * Returns whether the link leaves the site. It then ends with ↗, and says to a screen reader
     * that it opens EUR-Lex.
     */
    public boolean external() {
      return href.startsWith("https://") || href.startsWith("http://");
    }

    static Action button(Message label, String href) {
      return new Action(label, href, true);
    }

    static Action link(Message label, String href) {
      return new Action(label, href, false);
    }
  }
}
