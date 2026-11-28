// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.AmendingHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Publication;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.State;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ShortDay;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * The page of one amending act: what it changed in an act, and the state of each change on a day.
 * It has the facts of {@link AmendingHistory}, the addresses of the links, and the messages that
 * say the facts. It has no words: the template says each message in the language of the reader. It
 * applies no rule.
 *
 * @param title the title of the page
 * @param heading the heading, for example "What 2022/1190 changed in 2018/1862"
 * @param subject the title of the amending act after its date, or null if the data has no title
 * @param subjectLanguage the ISO code of the language of the title
 * @param eurLex the address of the amending act on EUR-Lex
 * @param journal its place in the Official Journal, or null if the data does not give it
 * @param day the day
 * @param picker the day control. The page takes one day only.
 * @param history the address of the history of the act, on the day
 * @param crumb the words of the link to the history, for example "History of 2018/1862"
 * @param state how the amending act stands on the day, one message for each sentence: its state,
 *     how many provisions it changed, and its dates with the clause that sets them
 * @param clause a link to the article that sets the day from which the act applies, where the data
 *     does not give the day. Null in each other case.
 * @param groups its changes in groups, by the day from which they apply. Each is a link that limits
 *     the page. The first is all of its changes. Empty if the changes are in one group only: a
 *     limit would change nothing.
 * @param sequences its changes, in the order of the text, limited to the group that is on. Changes
 *     that follow each other and have the same state are one sequence, so the page says the state
 *     one time.
 * @param unordered that the changes are in the order of the data, because no text of the act is
 *     built. Null where they are in the order of the text.
 * @param open whether the wording of each change shows when the page opens. It does if the page has
 *     few changes. If not, the reader opens the wording of a change.
 * @param either the address of the changes that the amending act or another act of its version
 *     made, where the data does not say which. Null if the texts are not built, or if the act is
 *     the only act of its version.
 * @param corrigenda the corrigenda of the amending act that correct the text in the language
 */
public record AmendingPage(
    Message title,
    Message heading,
    @Nullable String subject,
    @Nullable String subjectLanguage,
    String eurLex,
    Publication.@Nullable Journal journal,
    LocalDate day,
    DayView picker,
    String history,
    Message crumb,
    List<Message> state,
    @Nullable Clause clause,
    List<Group> groups,
    List<Sequence> sequences,
    @Nullable Message unordered,
    boolean open,
    @Nullable String either,
    List<HistoryPage.Corrigendum> corrigenda) {

  /** The page shows the wording of each change when it opens, up to this many changes. */
  private static final int OPEN = 25;

  /** The value of the parameter for the changes whose day of application the data does not give. */
  public static final String NOT_KNOWN = "unknown";

  private static final String ACT = "act";
  private static final String FROM = "from";
  private static final String TENSE = "tense";

  public AmendingPage {
    state = List.copyOf(state);
    groups = List.copyOf(groups);
    sequences = List.copyOf(sequences);
    corrigenda = List.copyOf(corrigenda);
  }

  /**
   * Returns the page of the amending act of {@code history}. If {@code group} is given, the page
   * shows only the changes that apply from that day: a day, or {@link #NOT_KNOWN}.
   */
  public static AmendingPage of(AmendingHistory history, @Nullable String group) {
    var act = history.act();
    var amending = history.amending();
    var language = history.language();
    var day = history.day();
    var eli = Objects.requireNonNull(act.eli(), () -> act.id() + " has no ELI to link by");
    var tense = Tense.of(day, history.today());
    var kept = day.equals(history.today()) ? null : day;
    var page = Links.amending(eli, amending, kept, language);
    var subject = Subject.of(act, amending, language);
    var cited = act.cited(amending);
    var base = act.cited(act.id());
    var texts = history.texts();
    var compare =
        texts == null
            ? null
            : new CompareAddress(
                Links.compare(eli, language),
                texts.earlier().date(),
                texts.later().date(),
                amending.celex(),
                null);
    var all = history.changes();
    var shown = all.stream().filter(change -> group == null || group.equals(key(change))).toList();
    return new AmendingPage(
        Message.of("amending.title")
            .with("amending", cited)
            .with(ACT, base)
            .with("day", new ShortDay(day)),
        Message.of("amending.heading").with("amending", cited).with(ACT, base),
        subject.text(),
        subject.language(),
        act.eurLex(amending, language).toString(),
        act.publication(amending).map(Publication::journal).orElse(null),
        day,
        DayView.of(
            history.overTime(),
            day,
            null,
            Links.amending(eli, amending, null, language),
            null,
            null),
        Links.history(eli, kept, language),
        Message.of("amending.crumb").with(ACT, base),
        List.of(
            Message.of(stands(history.stands().state())).with(TENSE, tense).with("cited", cited),
            Message.of("amending.changed").with("count", all.size()),
            HistoryMessages.dates(amending, history.applying())),
        clause(history),
        groups(history, tense, page, group),
        sequences(shown.stream().map(change -> change(history, change, tense, compare)).toList()),
        history.latest() == null ? Message.of("amending.unordered").with(ACT, base) : null,
        shown.size() <= OPEN,
        compare == null || history.otherActs().isEmpty() ? null : compare.either(),
        history.corrigenda().stream().map(HistoryPage.Corrigendum::of).toList());
  }

  /** Returns the message that says that an act is in {@code state}, as one sentence. */
  private static String stands(State state) {
    return switch (state) {
      case NOT_IN_FORCE -> "act.state.notInForce";
      case NO_LONGER_IN_FORCE -> "act.state.noLongerInForce";
      case APPLIES -> "act.state.applies";
      case IN_PART -> "act.state.inPart";
      case NOT_APPLYING -> "act.state.notApplying";
      case NOT_KNOWN -> "act.state.notKnown";
    };
  }

  /**
   * Returns a link to the article of the amending act that sets the day from which it applies.
   * Returns null if the data gives the day, or if it names no article. The address is the text of
   * the act on EUR-Lex, at the anchor of the article: "art_" and its number.
   */
  private static @Nullable Clause clause(AmendingHistory history) {
    var act = history.act();
    var amending = history.amending();
    var language = history.language();
    return Optional.ofNullable(history.applying())
        .flatMap(applying ->
            switch (applying) {
              case Applying.SetBy set ->
                  set.dates().stream()
                      .flatMap(date -> date.clause().provisions().stream())
                      .filter(each -> each.type() == ActDate.Provision.Type.ARTICLE)
                      .filter(each -> !article(each).isEmpty())
                      .findFirst()
                      .map(each ->
                          new Clause(
                              Message.of("amending.clause").with("provision", each.cited()),
                              act.eurLex(amending, language) + "#art_" + article(each)));
              case Applying.From _, Applying.FromMoreThanOneDay _, Applying.InForce _ ->
                  Optional.<Clause>empty();
            })
        .orElse(null);
  }

  /** Returns the number of the article of {@code provision}: 2 for Article 2.2(f). */
  private static String article(ActDate.Provision provision) {
    var number = provision.number() == null ? "" : provision.number();
    var end = 0;
    while (end < number.length() && Character.isDigit(number.charAt(end))) {
      end++;
    }
    return number.substring(0, end);
  }

  /** Returns the label of the group of the changes that apply from {@code from}. */
  private static Message label(State state, LocalDate from, Tense tense) {
    return switch (state) {
      case APPLIES -> Message.of("amending.group.applies").with(TENSE, tense).with(FROM, from);
      case NOT_APPLYING ->
          Message.of("amending.group.notApplying").with(TENSE, tense).with(FROM, from);
      case NOT_IN_FORCE, NO_LONGER_IN_FORCE, IN_PART, NOT_KNOWN ->
          Message.of("amending.group.from").with(FROM, from);
    };
  }

  /**
   * Returns {@code changes} as sequences: changes that follow each other and have the same
   * statement are one sequence. The order of the changes stays.
   */
  private static List<Sequence> sequences(List<Stated> changes) {
    var sequences = new ArrayList<Sequence>();
    for (var stated : changes) {
      var last = sequences.isEmpty() ? null : sequences.getLast();
      if (last != null
          && Objects.equals(last.statement(), stated.statement())
          && Objects.equals(last.tone(), stated.tone())) {
        var joined = new ArrayList<>(last.changes());
        joined.add(stated.change());
        sequences.set(sequences.size() - 1, new Sequence(last.statement(), last.tone(), joined));
      } else {
        sequences.add(new Sequence(stated.statement(), stated.tone(), List.of(stated.change())));
      }
    }
    return sequences;
  }

  /** Returns the group of {@code change}: the day from which it applies, or {@link #NOT_KNOWN}. */
  private static String key(AmendingHistory.Change change) {
    return Optional.ofNullable(change.appliesFrom()).map(LocalDate::toString).orElse(NOT_KNOWN);
  }

  private static List<Group> groups(
      AmendingHistory history, Tense tense, String page, @Nullable String on) {
    if (history.parts().size() < 2) {
      return List.of();
    }
    var separator = page.contains("?") ? "&" : "?";
    var groups = new ArrayList<Group>();
    groups.add(
        new Group(
            Message.of("amending.group.all"), history.changes().size(), page, on == null, null));
    for (var part : history.parts()) {
      var from = part.from();
      var state = part.state();
      var key = from == null ? NOT_KNOWN : from.toString();
      groups.add(
          new Group(
              from == null || state == null
                  ? Message.of("amending.group.notKnown")
                  : label(state.state(), from, tense),
              part.changes(),
              page + separator + "applies=" + key,
              key.equals(on),
              state == null ? Tone.UNKNOWN : Tone.of(state.state())));
    }
    return groups;
  }

  private static Stated change(
      AmendingHistory history,
      AmendingHistory.Change of,
      Tense tense,
      @Nullable CompareAddress compare) {
    var change = of.change();
    var name = change.place().words();
    return new Stated(
        ChangeMessages.statement(
            history.act(),
            history.amending(),
            of.appliesFrom(),
            of.state().state(),
            history.applying(),
            tense),
        Tone.of(of.state().state()),
        new Change(
            name.isEmpty() ? change.location().code() : name,
            Message.of("amending.made").with("role", change.role()),
            anchor(change),
            compare == null || of.occurrences().isEmpty()
                ? null
                : compare.place(of.occurrences())));
  }

  /**
   * Returns the anchor of {@code change} on the page of its act. It is the place in Cellar's codes,
   * with a line for each space. For example, "at-AR_6_PA_2". The history of a provision links to
   * it.
   */
  static String anchor(Amendment change) {
    return "at-" + change.location().code().replace(' ', '_');
  }

  /** One change with its state on the day, before the changes go into sequences. */
  private record Stated(@Nullable Message statement, @Nullable String tone, Change change) {}

  /**
   * The changes that apply from the same day, as a link that limits the page.
   *
   * @param label what the group is, for example "Does not apply yet, from 15 October 2026"
   * @param count how many changes are in it
   * @param href the address of the page, limited to the group
   * @param on whether the page is limited to this group now
   * @param tone as {@link Sequence#tone}
   */
  public record Group(Message label, int count, String href, boolean on, @Nullable String tone) {}

  /**
   * A link to the article that sets a day.
   *
   * @param label the words of the link, for example "Read Article 3"
   * @param href the address of the article on EUR-Lex
   */
  public record Clause(Message label, String href) {}

  /**
   * One change of the amending act.
   *
   * @param place the provision, as the data of the act names it. For example, "Article 3, point 8".
   * @param made what the act did to it, for example "Replaced"
   * @param anchor the anchor of the change on the page, {@link #anchor}
   * @param wording the address of the wording of the change: the differences at its place between
   *     the text before the act and the first text with it. Null if the texts are not built, or if
   *     neither text has the place.
   */
  public record Change(String place, Message made, String anchor, @Nullable String wording) {}

  /**
   * Changes that follow each other in the text and have the same state.
   *
   * @param statement their state on the day, with the date and the clause, said one time for the
   *     sequence. Null where the data gives no day for changes that apply.
   * @param tone {@code warn} where the changes do not apply on the day, {@code unknown} where the
   *     data does not tell, {@code not-in-force} where the act is not in force yet. Null where the
   *     changes apply.
   * @param changes the changes, in the order of the text
   */
  public record Sequence(@Nullable Message statement, @Nullable String tone, List<Change> changes) {
    public Sequence {
      changes = List.copyOf(changes);
    }

    /** Returns whether a change of the sequence has its wording to show. */
    public boolean worded() {
      return changes.stream().anyMatch(change -> change.wording() != null);
    }
  }
}
