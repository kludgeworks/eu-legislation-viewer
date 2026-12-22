// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.NamedAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Searches;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Link;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

/**
 * The home page. It has the "Find an act" box, with what the reader typed in it. After a search, it
 * has one more part: the results of the search, the reason why there are none, the lookup of the
 * act that the reader named, or what can help when the lookup got no answer. It has no words: the
 * view says each message in the language of the reader.
 */
public sealed interface HomePage {
  /** The searches that the box offers as examples: a CELEX number, an ELI and words of a title. */
  List<String> EXAMPLES = List.of("32015R1998", "eli/reg_impl/2015/1998/oj", "air cargo security");

  /** Returns the title of the page. */
  Message title();

  /** Returns what the reader typed, as they typed it. Empty before the reader types. */
  String typed();

  /** Returns the examples of the box, each a link that searches for it. */
  default Message examples() {
    return Message.of("home.find.examples")
        .with("celex", example(0))
        .with("eli", example(1))
        .with("words", example(2));
  }

  private static Link example(int index) {
    var example = EXAMPLES.get(index);
    return Link.naming(Links.home(example, Searches.Kind.ALL, 1), example);
  }

  /** The home page before a search. */
  record Empty(Message title, String typed) implements HomePage {}

  /**
   * The home page with no results.
   *
   * @param none why there are none. For example, no act has the CELEX number that the reader typed.
   */
  record None(Message title, String typed, Message none) implements HomePage {}

  /**
   * The home page while the viewer looks up the act that the reader named, because the catalogue
   * does not have it yet.
   *
   * @param line what the page says while it waits. For example, "The viewer gets 2015/1998 from the
   *     Publications Office…".
   * @param href the address that looks the act up and goes to it. The page asks it when the lookup
   *     found the act. A page without JavaScript goes to it at once, and it waits for the lookup.
   * @param events the stream that says when the lookup ends
   * @param unanswered what can help if the answer does not come
   */
  record LookingUp(
      Message title, String typed, Message line, String href, String events, Unanswered unanswered)
      implements HomePage {}

  /**
   * The home page after the Publications Office did not answer the lookup of an act.
   *
   * @param unanswered what can help
   */
  record NoAnswer(Message title, String typed, Unanswered unanswered) implements HomePage {}

  /**
   * The home page with the results of a search.
   *
   * @param heading the heading of the results, with what was searched for
   * @param filters the kinds of act that the search can be limited to. One of them is on.
   * @param rows the acts, the closest match first
   * @param range which acts the page shows, or that there are no more
   * @param previous the link to the page before. Null on the first page.
   * @param next the link to the page after. Null on the last page.
   */
  record Results(
      Message title,
      String typed,
      Message heading,
      List<Filter> filters,
      List<Row> rows,
      Message range,
      @Nullable Go previous,
      @Nullable Go next)
      implements HomePage {
    public Results {
      filters = List.copyOf(filters);
      rows = List.copyOf(rows);
    }
  }

  /**
   * The link of a filter.
   *
   * @param label the kind of act. For example, "Regulations".
   * @param href the address of the results of that kind
   * @param on whether the results are limited to that kind
   */
  record Filter(Message label, String href, boolean on) {}

  /**
   * An act among the results.
   *
   * @param celex the CELEX of the act
   * @param kind what kind of act it is. For example, "Implementing Regulation" or "Amending act".
   * @param head the title of the act up to its date. This text is the link.
   * @param rest the rest of the title. Null for a title without a date.
   * @param goes where the row links to. The first one is the link of the title. Empty for an act
   *     without an ELI.
   */
  record Row(String celex, Message kind, String head, @Nullable String rest, List<Go> goes) {
    public Row {
      goes = List.copyOf(goes);
    }

    /**
     * Returns the address of the title link, which is the first of {@code goes}. Null if there are
     * none.
     */
    public @Nullable String href() {
      return goes.isEmpty() ? null : goes.getFirst().href();
    }
  }

  /**
   * A place that a part of the results links to.
   *
   * @param label what is there. For example, "What it changed in 2015/1998".
   * @param href the address
   */
  record Go(Message label, String href) {}

  /** Returns the home page before a search. */
  static HomePage empty() {
    return new Empty(Message.of("site.name"), "");
  }

  /** Returns the home page for {@code typed}, which has no words to search by. */
  static HomePage noWords(String typed) {
    return new None(Message.of("site.name"), typed, Message.of("home.none.words"));
  }

  /** Returns the home page that says that no act has {@code typed}, a CELEX number or an ELI. */
  static HomePage noAct(String typed) {
    return new None(Message.of("site.name"), typed, noActLine(typed));
  }

  /** Returns the line that says that no act has {@code typed}, a CELEX number or an ELI. */
  static Message noActLine(String typed) {
    return Message.of("home.none.act").with("typed", typed);
  }

  /**
   * Returns the home page that looks up the act that {@code typed} names, {@code name}. {@code
   * events} says when the lookup ends. Then the page asks {@code href}, which goes to the act.
   */
  static HomePage lookingUp(String typed, NamedAct.Name name, String href, String events) {
    return new LookingUp(
        Message.of("lookup.title").with("number", name.number()),
        typed,
        ActLookupPage.looking(name.number()),
        href,
        events,
        unanswered(typed, name));
  }

  /**
   * Returns the home page that says that the Publications Office did not answer the lookup of the
   * act that {@code typed} names, {@code name}.
   */
  static HomePage noAnswer(String typed, NamedAct.Name name) {
    return new NoAnswer(Message.of("site.name"), typed, unanswered(typed, name));
  }

  /** Returns what can help when the lookup of the act that {@code typed} names got no answer. */
  static Unanswered unanswered(String typed, NamedAct.Name name) {
    return new Unanswered(Links.home(typed, Searches.Kind.ALL, 1), name.eurLex().toString());
  }

  /**
   * Returns the home page with the results of the search for {@code typed}, of {@code kind}. It
   * shows page {@code page} of the results, with {@code size} results on each page. Pages start at
   * 1. {@code found} is what the search found. {@code number} gives the number of an act to show,
   * without "No", or empty if the act has none.
   */
  static HomePage found(
      String typed,
      Searches.Kind kind,
      int page,
      int size,
      Searches.Found found,
      Function<ActIdentifier, Optional<String>> number) {
    var rows = found.acts().stream().map(match -> row(match, number)).toList();
    var first = (page - 1) * size + 1;
    return new Results(
        Message.of("home.title.results").with("typed", typed),
        typed,
        Message.of("search.heading").with("typed", typed),
        Arrays.stream(Searches.Kind.values())
            .map(each ->
                new Filter(
                    Message.of("search.filter").with("kind", each),
                    Links.home(typed, each, 1),
                    each == kind))
            .toList(),
        rows,
        rows.isEmpty()
            ? Message.of("search.range.none")
            : Message.of("search.range").with("first", first).with("last", first + rows.size() - 1),
        page > 1
            ? new Go(
                Message.of("search.previous").with("size", size), Links.home(typed, kind, page - 1))
            : null,
        found.more()
            ? new Go(
                Message.of("search.next").with("size", size), Links.home(typed, kind, page + 1))
            : null);
  }

  private static Row row(Searches.Match match, Function<ActIdentifier, Optional<String>> number) {
    var title = Subject.DATED.matcher(match.title());
    var head = title.matches() ? title.group(1) : match.title();
    var rest = title.matches() ? title.group(2) : null;
    var goes = new ArrayList<Go>();
    if (!match.amending() && match.eli() != null) {
      goes.add(new Go(Message.of("search.go.open"), Links.act(match.eli(), Language.ENG)));
    }
    for (var amended : match.amends()) {
      var eli = amended.eli();
      if (eli != null) {
        goes.add(
            new Go(
                Message.of("search.go.changed")
                    .with("act", number.apply(amended.id()).orElseGet(amended.id()::celex)),
                Links.amending(eli, match.id(), null, Language.ENG)));
      }
    }
    return new Row(match.id().celex(), kind(match), head, rest, goes);
  }

  /**
   * Returns the message that names the kind of act of {@code match}: "Amending act" for an act that
   * amends acts, else the name of its resource type, else the name of the type letter of its CELEX
   * number (R in 32015R1998), else the code of its resource type.
   */
  private static Message kind(Searches.Match match) {
    if (match.amending()) {
      return Message.of("search.kind.amending");
    }
    var type = match.type();
    var code = type == null ? "" : type.code();
    return Named.of(code)
        .or(() -> Named.of(match.id().celex().charAt(5)))
        .map(named -> Message.of("search.kind").with("kind", named))
        .orElseGet(() -> Message.of("search.kind.code").with("code", code));
  }

  /** The kinds of act that the words of the viewer have a name for, by their resource types. */
  enum Named {
    REG,
    REG_IMPL,
    REG_DEL,
    REG_FINANC,
    DIR,
    DIR_IMPL,
    DIR_DEL,
    DEC,
    DEC_IMPL,
    DEC_DEL;

    /** Returns the kind with the code {@code code} of a resource type, or empty. */
    static Optional<Named> of(String code) {
      return Arrays.stream(values()).filter(each -> each.name().equals(code)).findFirst();
    }

    /** Returns the kind of the type letter {@code letter} of a CELEX number, or empty. */
    static Optional<Named> of(char letter) {
      return switch (letter) {
        case 'R' -> Optional.of(REG);
        case 'L' -> Optional.of(DIR);
        case 'D' -> Optional.of(DEC);
        default -> Optional.empty();
      };
    }
  }
}
