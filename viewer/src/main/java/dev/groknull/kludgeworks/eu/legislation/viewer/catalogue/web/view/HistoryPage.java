// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Eli;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.History;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Publication;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ShortDay;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

/**
 * The History page of an act: the history on a day, or the history of two days. It has the facts of
 * {@link History}, the addresses of the links, and the messages that say the facts. It has no
 * words: the view says each message in the language of the reader.
 *
 * <p>With one day, the rows are all the amending acts. With two days, the rows are the amending
 * acts between the days, and the state of each is its state on the second day.
 */
public sealed interface HistoryPage {

  /** Returns the title of the page. */
  Message title();

  /** Returns the day. With two days, it is the second day. */
  LocalDate day();

  /** Returns the day control. With two days, it goes to this page. */
  DayView picker();

  /** Returns the address of the history for today, or null if the page is for today only. */
  @Nullable String today();

  /** Returns one row for each amending act that is shown, oldest first. */
  List<Row> rows();

  /** Returns how many amending acts the act has. */
  int all();

  /** Returns the corrigenda of the act that correct the text in the language. */
  List<Corrigendum> corrigenda();

  /**
   * The history of an act on one day.
   *
   * @param state the state of the act itself on the day, one message for each sentence
   * @param read the address of the law on the day
   */
  record OnADay(
      Message title,
      LocalDate day,
      DayView picker,
      @Nullable String today,
      List<Message> state,
      String read,
      List<Row> rows,
      int all,
      List<Corrigendum> corrigenda)
      implements HistoryPage {
    public OnADay {
      state = List.copyOf(state);
      rows = List.copyOf(rows);
      corrigenda = List.copyOf(corrigenda);
    }
  }

  /**
   * The history of an act of two days.
   *
   * @param first the first day
   * @param said how many amending acts changed the act between the days, or that the act has no
   *     text on the first day
   * @param compare the address of the comparison of the law on the two days. Null where the act has
   *     no text on the first day.
   * @param showAll the address of the history with all the amending acts, on the second day
   */
  record BetweenTwoDays(
      Message title,
      LocalDate day,
      LocalDate first,
      DayView picker,
      String today,
      Message said,
      @Nullable String compare,
      String showAll,
      List<Row> rows,
      int all,
      List<Corrigendum> corrigenda)
      implements HistoryPage {
    public BetweenTwoDays {
      rows = List.copyOf(rows);
      corrigenda = List.copyOf(corrigenda);
    }
  }

  /**
   * A row of the history: one amending act.
   *
   * @param act how the act is cited and where it was published
   * @param subject the title of the act after its date, or null if the data has no title
   * @param subjectLanguage the ISO code of the language of the title
   * @param state how it stands on the day, for example "In force, did not apply yet"
   * @param tone {@code warn} where a change does not apply on the day, {@code unknown} where the
   *     data does not tell, {@code not-in-force} where the act is not in force. Null where the act
   *     applies.
   * @param dates its dates, with the clause that sets them
   * @param counts how many of its changes are in each state, where they differ. If not, empty.
   * @param changes how many changes it makes to the text in the language
   * @param href the address of the page of this act
   */
  record Row(
      History.Reference act,
      @Nullable String subject,
      @Nullable String subjectLanguage,
      Message state,
      @Nullable String tone,
      Message dates,
      List<Message> counts,
      int changes,
      String href) {
    public Row {
      counts = List.copyOf(counts);
    }
  }

  /**
   * A corrigendum in the list of corrigenda.
   *
   * @param cited how it is cited, for example "Corrigendum 1 to 2018/1862"
   * @param journal its place in the Official Journal, or null if the data does not give it
   * @param eurLex its address on EUR-Lex
   * @param places the provisions that it corrects
   */
  record Corrigendum(
      String cited, Publication.@Nullable Journal journal, String eurLex, List<String> places) {
    public Corrigendum {
      places = List.copyOf(places);
    }

    /** Returns {@code corrigendum} as the list shows it. */
    public static Corrigendum of(History.Corrigendum corrigendum) {
      var reference = corrigendum.reference();
      return new Corrigendum(
          reference.cited(),
          reference.journal(),
          reference.eurLex().toString(),
          corrigendum.places());
    }
  }

  /**
   * Returns {@code history} as the page shows it. {@code cite} gives how the page cites an act that
   * the act names, and {@code plain} how it cites an act by its number alone.
   */
  static HistoryPage of(
      History history,
      Function<ActIdentifier, String> cite,
      Function<ActIdentifier, String> plain) {
    var act = history.act();
    var eli = Objects.requireNonNull(act.eli(), () -> act.id() + " has no ELI to link by");
    var day = history.day();
    var first = history.first();
    var language = history.language();
    var tense = Tense.of(day, history.today());
    var kept = day.equals(history.today()) ? null : day;
    var cited = history.reference().cited();
    var here = Links.history(eli, null, language);
    var picker = DayView.of(history.overTime(), day, first, here, here, null, cite);
    var rows =
        history.shown().stream()
            .map(each -> row(eli, each, kept, tense, language, plain.apply(each.act())))
            .toList();
    var corrigenda = history.corrigenda().stream().map(Corrigendum::of).toList();
    var between = history.between();
    if (first == null || between == null) {
      var state = Objects.requireNonNull(history.state(), "a history on a day has a state");
      return new OnADay(
          Message.of("history.title.day").with("cited", cited).with("day", new ShortDay(day)),
          day,
          picker,
          kept == null ? null : here,
          HistoryMessages.own(history, state, tense, plain.apply(act.id())),
          Links.read(eli, day, language),
          rows,
          history.amendingActs().size(),
          corrigenda);
    }
    return new BetweenTwoDays(
        Message.of("history.title.days")
            .with("cited", cited)
            .with("first", new ShortDay(first))
            .with("day", new ShortDay(day)),
        day,
        first,
        picker,
        here,
        between.textOnTheFirstDay()
            ? Message.of("history.between.acts")
                .with("count", between.acts().size())
                .with("cited", cited)
            : Message.of("history.between.noText").with("cited", cited).with("first", first),
        between.textOnTheFirstDay() ? Links.compare(eli, first, day, language) : null,
        Links.history(eli, kept, language),
        rows,
        history.amendingActs().size(),
        corrigenda);
  }

  private static Row row(
      Eli eli,
      History.AmendingAct amending,
      @Nullable LocalDate kept,
      Tense tense,
      Language language,
      String plain) {
    var stands = amending.stands();
    var subject = Subject.of(amending.reference().title());
    return new Row(
        amending.reference(),
        subject.text(),
        subject.language(),
        HistoryMessages.label(stands.state(), amending.applying() != null, tense),
        Tone.of(stands.state()),
        HistoryMessages.dates(plain, amending.applying()),
        HistoryMessages.counts(stands, tense),
        amending.changes().size(),
        Links.amending(eli, amending.act(), kept, language));
  }
}
