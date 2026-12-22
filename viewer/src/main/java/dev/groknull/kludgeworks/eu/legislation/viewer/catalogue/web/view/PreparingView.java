// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jetbrains.annotations.PropertyKey;
import org.jspecify.annotations.Nullable;

/**
 * The page of an act while the act is being prepared in its language. The page shows:
 *
 * <ul>
 *   <li>what the reader asked for. It opens at this address when it is ready.
 *   <li>the progress panel
 *   <li>what the catalogue already tells about the act
 * </ul>
 *
 * <p>The event stream pushes the progress again when it changes. {@code PreparationController}
 * sends the stream. The rest of the page does not change.
 *
 * @param asked what the reader asked for, and the statement that it opens here
 * @param self the address of the page, which the page requests again when the act is prepared
 * @param events the address of the event stream of the preparation
 * @param progress the state of the preparation
 * @param known what the catalogue tells about the act
 * @param eurLex the address of the act on EUR-Lex, in the language of the page
 */
public record PreparingView(
    Message asked, String self, String events, Progress progress, List<Fact> known, String eurLex) {

  private static final String DAY = "day";
  private static final String COUNT = "count";

  public PreparingView {
    known = List.copyOf(known);
  }

  /**
   * Returns the page of {@code act} while {@code preparation} prepares it, for a reader who asked
   * for the law on {@code day}.
   *
   * @param self the address of the page
   * @param now the time now
   * @param plain how the page cites an act by its number alone
   */
  public static PreparingView reading(
      Act act,
      Preparation preparation,
      LocalDate day,
      String self,
      Instant now,
      Function<ActIdentifier, String> plain) {
    return of(
        act, preparation, Message.of("preparing.asked.read").with(DAY, day), self, now, plain);
  }

  /**
   * Returns the page of {@code act} while {@code preparation} prepares it, for a reader who asked
   * for a comparison of the law on {@code from} with the law on {@code to}.
   *
   * @param self the address of the page
   * @param now the time now
   * @param plain how the page cites an act by its number alone
   */
  public static PreparingView comparing(
      Act act,
      Preparation preparation,
      LocalDate from,
      LocalDate to,
      String self,
      Instant now,
      Function<ActIdentifier, String> plain) {
    return of(
        act,
        preparation,
        Message.of("preparing.asked.compare").with("from", from).with("to", to),
        self,
        now,
        plain);
  }

  /**
   * Returns the page of {@code act} while {@code preparation} prepares it.
   *
   * @param asked what the reader asked for
   * @param self the address of the page
   * @param now the time now
   * @param plain how the page cites an act by its number alone
   */
  private static PreparingView of(
      Act act,
      Preparation preparation,
      Message asked,
      String self,
      Instant now,
      Function<ActIdentifier, String> plain) {
    var eli = Objects.requireNonNull(act.eli(), () -> act.id() + " has no ELI to link by");
    return new PreparingView(
        asked,
        self,
        Links.prepare(eli, preparation.language()),
        Progress.of(act, preparation, now),
        known(act, plain),
        act.id().eurLex(preparation.language()).toString());
  }

  /**
   * Returns what is known about the act at once. This is when it was adopted, when it is in force,
   * applies and takes effect, and which acts amended it.
   */
  private static List<Fact> known(Act act, Function<ActIdentifier, String> plain) {
    var known = new ArrayList<Fact>();
    var adopted = act.dateOfDocument();
    if (adopted != null) {
      known.add(
          new Fact(
              Message.of("preparing.known.adopted"),
              List.of(Message.of("preparing.date.day").with(DAY, adopted))));
    }
    var own = act.dates().datesOf(act.id());
    for (var kind : ActDate.Kind.values()) {
      var dates =
          own.stream().filter(date -> date.kind() == kind).map(PreparingView::date).toList();
      if (!dates.isEmpty()) {
        known.add(new Fact(Message.of("preparing.known.kind").with("kind", kind), dates));
      }
    }
    var amending = new LinkedHashSet<ActIdentifier>();
    for (var version : act.timeline().versions()) {
      version.integrates().stream().filter(each -> !each.corrigendum()).forEach(amending::add);
    }
    if (!amending.isEmpty()) {
      known.add(
          new Fact(
              Message.of("preparing.known.amendedBy"),
              List.of(
                  Message.of("preparing.known.amending")
                      .with("count", amending.size())
                      .with("first", plain.apply(amending.getFirst()))
                      .with("last", plain.apply(amending.getLast())))));
    }
    return known;
  }

  /**
   * Returns one date of the act: from when, for which part or provisionally, and the provisions
   * that set it.
   */
  private static Message date(ActDate date) {
    var clause = date.clause();
    var day = date.date();
    var when =
        day != null
            ? Message.of("preparing.date.from").with(DAY, Dated.day(day, date.source()))
            : relative(clause);
    var provisional =
        date.provisional() ? Message.of("preparing.date.provisional").with("when", when) : when;
    var part =
        date.forPart() ? Message.of("preparing.date.part").with("when", provisional) : provisional;
    var where =
        clause.provisions().stream()
            .map(ActDate.Provision::cited)
            .collect(Collectors.joining(", "));
    return where.isEmpty()
        ? part
        : Message.of("preparing.date.where").with("when", part).with("provisions", where);
  }

  /** Returns the day that {@code clause} gives in relation to an event of the act. */
  private static Message relative(ActDate.Clause clause) {
    var anchor = clause.from();
    if (anchor == null) {
      return Message.of("preparing.date.unknown");
    }
    var days = clause.days();
    return days == null
        ? Message.of("preparing.date.on").with("anchor", anchor)
        : Message.of("preparing.date.after").with("anchor", anchor).with("days", days);
  }

  /**
   * The state of the preparation, as the event stream pushes it.
   *
   * @param waiting why nothing has started yet, with how many versions are ahead. Null when
   *     something has started. Beside it, the page shows one of {@link #ASIDES} at a time, for the
   *     eye only.
   * @param running the versions that are worked on now, each with what is done to it. A version is
   *     being converted, or waits to be tried again after an attempt that failed. For example,
   *     "Text 16 of 22 · from 1 April 2023 · converting".
   * @param settled how many versions are ready or failed
   * @param size how many versions there are
   * @param counts how many versions are ready, and how many could not be made. For example, "16 of
   *     22 texts ready".
   * @param seconds how long the preparation has taken so far, in seconds. The clock on the page
   *     starts from this value.
   * @param elapsed the same time, as the page shows it. For example, 4:12.
   * @param dates when the amended provisions apply, which Cellar gave with the act. For example,
   *     "386 dates, one for each amended provision". The third phase shows it, done.
   */
  public record Progress(
      @Nullable Message waiting,
      List<Message> running,
      int settled,
      int size,
      Message counts,
      long seconds,
      String elapsed,
      Message dates) {

    /** The asides that show in turn while the act waits its turn. */
    public static final List<Message> ASIDES =
        Stream.of(
                "progress.aside.1",
                "progress.aside.2",
                "progress.aside.3",
                "progress.aside.4",
                "progress.aside.5",
                "progress.aside.6")
            .map(Message::of)
            .toList();

    public Progress {
      running = List.copyOf(running);
    }

    /**
     * Returns the asides in {@code words}, one on each line, as {@code <rotating-aside>} reads
     * them.
     */
    public String asides(Words words) {
      return ASIDES.stream().map(words::text).collect(Collectors.joining("\n"));
    }

    /** Returns the progress of {@code preparation} of {@code act} at {@code now}. */
    public static Progress of(Act act, Preparation preparation, Instant now) {
      var versions = preparation.versions();
      var running = new ArrayList<Message>();
      for (var i = 0; i < versions.size(); i++) {
        var version = versions.get(i);
        switch (preparation.texts().get(version)) {
          case Text.Converting _ -> running.add(line("progress.converting", i, versions, version));
          case Text.Waiting waiting when waiting.attempt() > 0 ->
              running.add(
                  line("progress.retrying", i, versions, version)
                      .with("attempt", waiting.attempt()));
          case null, default -> {
            // not worked on: waiting its turn, or settled
          }
        }
      }
      var settled = preparation.ready() + preparation.failed();
      var waiting = settled == 0 && running.isEmpty() ? waiting(preparation.ahead()) : null;
      var size = preparation.size();
      var ready =
          Message.of("progress.counts").with(COUNT, size).with("ready", preparation.ready());
      var counts =
          preparation.failed() == 0
              ? ready
              : Message.of("progress.counts.failed")
                  .with("counts", ready)
                  .with("failed", preparation.failed());
      return new Progress(
          waiting,
          running,
          settled,
          size,
          counts,
          Math.max(Duration.between(preparation.started(), now).toSeconds(), 0),
          elapsed(Duration.between(preparation.started(), now)),
          dates(act.amendments().size()));
    }

    private static Message line(
        @PropertyKey(resourceBundle = Words.BUNDLE) String key,
        int index,
        List<Version> versions,
        Version version) {
      return Message.of(key)
          .with("index", index + 1)
          .with(COUNT, versions.size())
          .with(DAY, version.date());
    }

    static Message dates(int amended) {
      return Message.of("progress.dates").with(COUNT, amended);
    }

    static Message waiting(int ahead) {
      if (ahead == 0) {
        return Message.of("progress.waiting.none");
      }
      return ahead < 10
          ? Message.of("progress.waiting.ahead").with(COUNT, ahead)
          : Message.of("progress.waiting.about").with(COUNT, Math.round(ahead / 10.0) * 10);
    }

    /**
     * Returns the elapsed time as m:ss, for example 4:12. From one hour, it is h:mm:ss, for example
     * 1:04:12.
     */
    static String elapsed(Duration elapsed) {
      var seconds = Math.max(elapsed.toSeconds(), 0);
      return seconds >= 3600
          ? String.format(
              Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds % 3600 / 60, seconds % 60)
          : String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }
  }

  /**
   * A fact about the act. For example, the term "Applies" with the detail "from 1 February 2016,
   * Article 3".
   */
  /** One fact: its term, and one or more details. */
  public record Fact(Message term, List<Message> details) {
    public Fact {
      details = List.copyOf(details);
    }
  }
}
