// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.catalogue.infra;

import dev.kludgeworks.eulaw.catalogue.ActDate;
import dev.kludgeworks.eulaw.catalogue.ActDate.Anchor;
import dev.kludgeworks.eulaw.catalogue.ActDate.Clause;
import dev.kludgeworks.eulaw.catalogue.ActDate.Kind;
import dev.kludgeworks.eulaw.catalogue.ActDate.Provision;
import dev.kludgeworks.eulaw.catalogue.ActIdentifier;
import dev.kludgeworks.eulaw.catalogue.Publication;
import dev.kludgeworks.eulaw.catalogue.model.ADateCheckedAgainstTheText;
import dev.kludgeworks.eulaw.catalogue.model.WhenAnActApplies.ACorrectedDateMovesItsAmendments;
import dev.kludgeworks.eulaw.catalogue.model.WhenAnActApplies.ALaterActAmendedOrSetTheDate;
import dev.kludgeworks.eulaw.cellar.SparqlResult;
import dev.kludgeworks.eulaw.rules.Rule;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.function.SingletonSupplier;

/**
 * Reads the dates of acts from the answer to {@code dates.rq}. These are Cellar's typed dates of
 * entry into force, and the dates of transposition of directives. Cellar describes a clause for
 * each date in the codes of its comment:
 *
 * <ul>
 *   <li>A code from the authority table {@code fd_335} gives the type.
 *   <li>{@code DATPUB}, {@code DATNOT} and {@code DATDOC} give the day that the date counts from.
 *   <li>{@code V ART 2} means "see Article 2".
 *   <li>{@code ET} and a CELEX number give a later act: one that amended the date, if it amends the
 *       act of the date, else one that set a day that the clause left to it. The answer gives the
 *       acts that amend the act of the date ({@code ?amending}).
 *   <li>For a date of transposition, a code from the authority table {@code fd_361} tells what the
 *       Member States do: {@code APPLICATION} or {@code ADOPTION}.
 * </ul>
 *
 * <p>It reads the codes that it knows. It keeps the comment as it is. It translates Cellar's codes
 * into the types of the domain, and the rules of how it reads them are marked here: the domain does
 * not know Cellar's codes.
 */
@Component
final class CellarDates {
  private static final Logger LOG = LoggerFactory.getLogger(CellarDates.class);

  /**
   * An authority code as Cellar writes it in an annotation. For example, {@code
   * {EV|http://…/fd_335/EV}}.
   */
  private static final Pattern CODE = Pattern.compile("\\{([^|}]*)\\|[^}]*}");

  /**
   * The first year of a real date. Cellar writes a date that it does not know as 1001-01-01 or
   * 1002-02-02.
   */
  private static final int FIRST_YEAR = 1900;

  /**
   * The two forms in which Cellar writes a day: {@code 2009-01-01} and {@code 2009/01/01}. Cellar
   * writes the second form only for the day of a change at its place, and not for each act: for
   * example, for the changes of 1335/2008 in 881/2004.
   */
  private static final DateTimeFormatter DAY =
      new DateTimeFormatterBuilder()
          .appendOptional(DateTimeFormatter.ISO_LOCAL_DATE)
          .appendOptional(DateTimeFormatter.ofPattern("uuuu/MM/dd", Locale.ROOT))
          .toFormatter(Locale.ROOT)
          .withResolverStyle(ResolverStyle.STRICT);

  /** The end of the name of Cellar's property for a date of transposition of a directive. */
  private static final String TRANSPOSITION = "directive_date_transposition";

  /**
   * Returns the dates of each act in the answer, by act, in date order.
   *
   * <ul>
   *   <li>It leaves out dates of entry into force of a type that it does not know, and logs a
   *       warning for them.
   *   <li>It logs a warning for the dates that have a day that it cannot read ({@link #isADay}).
   *   <li>Of the dates of transposition, it keeps the dates of the directive ({@link
   *       ADayTheMemberStatesApplyADirective}).
   * </ul>
   */
  Map<ActIdentifier, List<ActDate>> byAct(ActIdentifier base, SparqlResult answer) {
    var dates = new LinkedHashMap<ActIdentifier, List<ActDate>>();
    var unknown = new TreeSet<String>();
    var notDays = new TreeSet<String>();
    for (var row : answer.rows()) {
      var subject = row.get("subject");
      if (!isADay(row.get("date"))) {
        notDays.add(subject + " " + row.get("date"));
      }
      var comment = row.find("comment").orElse("");
      var amending = amending(row.find("amending").orElse(""));
      if (row.get("property").endsWith(TRANSPOSITION)) {
        transposition(row.get("date"), comment, amending)
            .ifPresent(d ->
                dates.computeIfAbsent(new ActIdentifier(subject), a -> new ArrayList<>()).add(d));
        continue;
      }
      var type = row.find("type").map(CellarDates::code).orElse("");
      var date = date(row.get("date"), type, comment, amending);
      date.ifPresentOrElse(
          d -> dates.computeIfAbsent(new ActIdentifier(subject), a -> new ArrayList<>()).add(d),
          () -> unknown.add(subject + " " + row.get("date") + " " + type));
    }
    if (!unknown.isEmpty()) {
      LOG.warn(
          "{}: {} date(s) of a type Cellar doesn't type as known, left out: {}",
          base,
          unknown.size(),
          unknown);
    }
    if (!notDays.isEmpty()) {
      LOG.warn(
          "{}: {} date(s) with a day Cellar writes in a form this can't read, read as no day: {}",
          base,
          notDays.size(),
          notDays);
    }
    return dates;
  }

  /**
   * Returns the acts that set a day that a clause of an act in the answer left to them ({@link
   * Clause#setBy}), by their CELEX numbers, in order. For example, Decision 2023/201 sets the day
   * from which 2018/1862 applies. Only the comment on the date names them, so {@code
   * publications.rq} does not find them, and {@code publications-of.rq} gets their publications.
   */
  Set<ActIdentifier> settingActs(SparqlResult answer) {
    var acts = new TreeSet<ActIdentifier>(Comparator.comparing(ActIdentifier::celex));
    for (var row : answer.rows()) {
      var text = CODE.matcher(row.find("comment").orElse("")).replaceAll("$1").strip();
      acts.addAll(clause(text, amending(row.find("amending").orElse(""))).setBy());
    }
    return acts;
  }

  /** Reads the enacted articles of an act when Cellar contradicts its publication date. */
  @FunctionalInterface
  interface EnactedDateLookup {
    List<EnactedDates.Article> read(ActIdentifier act);
  }

  /**
   * The checked dates, and for each act the days from which its amendments move: Cellar's day, and
   * the day of {@link ACorrectedDateMovesItsAmendments}, where the two differ.
   */
  record CheckedDates(
      Map<ActIdentifier, List<ActDate>> dates,
      Map<ActIdentifier, Map<LocalDate, LocalDate>> corrections) {}

  /**
   * Verifies each date whose clause is anchored on publication against the act's publication date
   * in the Official Journal, if known, consulting {@code enactedLookup} once per act only on a
   * mismatch and classifying each contradicted date from the act's parsed articles.
   */
  CheckedDates checkAgainstPublication(
      Map<ActIdentifier, List<ActDate>> dates,
      Map<ActIdentifier, Publication> publications,
      EnactedDateLookup enactedLookup) {
    var cache = new HashMap<ActIdentifier, List<EnactedDates.Article>>();
    EnactedDateLookup memoized = act -> cache.computeIfAbsent(act, enactedLookup::read);
    var checked = new LinkedHashMap<ActIdentifier, List<ActDate>>();
    var corrections = new LinkedHashMap<ActIdentifier, Map<LocalDate, LocalDate>>();
    dates.forEach(
        (act, actDates) -> checkAct(act, actDates, publications, memoized, checked, corrections));
    return new CheckedDates(checked, corrections);
  }

  private static void checkAct(
      ActIdentifier act,
      List<ActDate> actDates,
      Map<ActIdentifier, Publication> publications,
      EnactedDateLookup enactedLookup,
      Map<ActIdentifier, List<ActDate>> checked,
      Map<ActIdentifier, Map<LocalDate, LocalDate>> corrections) {
    var publication = publications.get(act);
    var journal = publication == null ? null : publication.journal();
    var published = journal == null ? null : journal.published();
    var list = new ArrayList<ActDate>(actDates.size());
    var targetsByRaw = new HashMap<LocalDate, Set<LocalDate>>();
    for (var actDate : actDates) {
      var resolved = resolveDate(act, actDate, published, enactedLookup);
      list.add(resolved);
      if (actDate.date() != null && resolved.date() != null) {
        targetsByRaw
            .computeIfAbsent(actDate.date(), _ -> new LinkedHashSet<>())
            .add(resolved.date());
      }
    }
    checked.put(act, list);
    var actCorrections = new LinkedHashMap<LocalDate, LocalDate>();
    targetsByRaw.forEach((rawDay, resolvedDays) -> {
      var target = new ACorrectedDateMovesItsAmendments(rawDay, resolvedDays).answer();
      if (!resolvedDays.equals(Set.of(rawDay))) {
        LOG.info(
            "{}: Cellar's day {} checked as {}; its amendments apply from {}",
            act,
            rawDay,
            resolvedDays,
            target);
      }
      if (!target.equals(rawDay)) {
        actCorrections.put(rawDay, target);
      }
    });
    if (!actCorrections.isEmpty()) {
      corrections.put(act, actCorrections);
    }
  }

  private static ActDate resolveDate(
      ActIdentifier act,
      ActDate actDate,
      @Nullable LocalDate published,
      EnactedDateLookup enactedLookup) {
    var answer =
        new ADateCheckedAgainstTheText(
                actDate,
                published,
                SingletonSupplier.of(() ->
                    EnactedDates.classifyArticles(
                        enactedLookup.read(act),
                        actDate.kind(),
                        actDate.clause().provisions(),
                        actDate.forPart())))
            .answer();
    if (answer.isEmpty()) {
      return actDate;
    }
    var resolved = answer.orElseThrow();
    int days = Objects.requireNonNullElse(actDate.clause().days(), 0);
    if (resolved.source() == ActDate.Source.NOT_CONFIRMED) {
      LOG.info(
          "{}: Cellar's date {} does not match publication date {} + {} day(s) ({}), and"
              + " enacted text did not settle it; marking NOT_CONFIRMED",
          act,
          actDate.date(),
          published,
          days,
          actDate.clause().text());
    } else if (resolved.source() == ActDate.Source.CELLAR) {
      LOG.info(
          "{}: Cellar's date {} confirmed by enacted text over publication comment ({} + {}"
              + " day(s): {})",
          act,
          actDate.date(),
          published,
          days,
          actDate.clause().text());
    } else {
      LOG.info(
          "{}: Cellar's date {} disagrees with publication date {} + {} day(s) ({}); using {}"
              + " ({})",
          act,
          actDate.date(),
          published,
          days,
          actDate.clause().text(),
          resolved.date(),
          resolved.source());
    }
    return resolved;
  }

  /** Returns the code of {@code codes} that Cellar writes as {@code token}, or null if none is. */
  private static <C extends Enum<C>> @Nullable C codeOf(Class<C> codes, String token) {
    for (var code : codes.getEnumConstants()) {
      if (code.name().equals(token)) {
        return code;
      }
    }
    return null;
  }

  /**
   * Reads one date. It applies the rules in order: the type of the date ({@link TheTypeOfADate}),
   * the day ({@link APlaceholderIsNoDay}) and the clause ({@link #clause}). For a type that it does
   * not know, it returns none. {@code amending} are the acts that amend the act of the date.
   */
  Optional<ActDate> date(String value, String type, String comment, Set<ActIdentifier> amending) {
    var text = CODE.matcher(comment).replaceAll("$1").strip();
    return new TheTypeOfADate(type, text)
        .answer()
        .map(read ->
            new ActDate(
                day(value),
                read.kind(),
                read.forPart(),
                read.provisional(),
                clause(text, amending),
                ActDate.Source.CELLAR));
  }

  /**
   * The type of a date, as Cellar's code tells it.
   *
   * @param forPart whether the date is for a part of the act only
   */
  record DateType(Kind kind, boolean forPart, boolean provisional) {}

  /**
   * The known types are {@code EV}, {@code MA}, {@code APPLICATION} (the same label as {@code MA}
   * in {@code fd_335}) and {@code PE}.
   *
   * {@snippet
   *  lang="properties" file="catalogue/when-an-act-applies.feature" region="the-type-of-a-date"}
   */
  record TheTypeOfADate(String type, String text) implements Rule<Optional<DateType>> {

    /** Cellar's codes for a type of date, by the names that Cellar writes. */
    private enum DateCode {
      EV,
      MA,
      APPLICATION,
      PE
    }

    /** The code after a type of date, for a date for a part of the act: {@code MA/PART}. */
    private static final String PART = "PART";

    /** The code after a type of date, for a date of provisional application: {@code MA/PROV}. */
    private static final String PROVISIONAL = "PROV";

    /** A type of date with a code after it: {@code MA/PART}. */
    private static final Pattern TYPE = Pattern.compile("([^/]*)/(.*)", Pattern.DOTALL);

    @Override
    public Optional<DateType> answer() {
      var parts = TYPE.matcher(type);
      var code = parts.matches() ? parts.group(1) : type;
      var suffix = parts.matches() ? parts.group(2) : "";
      var kind =
          switch (codeOf(DateCode.class, code)) {
            case EV -> Kind.ENTRY_INTO_FORCE;
            case MA, APPLICATION -> Kind.APPLICATION;
            case PE -> Kind.TAKING_EFFECT;
            case null -> null;
          };
      if (kind == null
          || !(suffix.isEmpty() || PART.equals(suffix) || PROVISIONAL.equals(suffix))) {
        return Optional.empty();
      }
      var forPart = PART.equals(suffix) || startsWithCode(text, code, PART);
      var provisional = PROVISIONAL.equals(suffix) || startsWithCode(text, code, PROVISIONAL);
      return Optional.of(new DateType(kind, forPart, provisional));
    }

    /**
     * Whether Cellar's comment {@code text} starts with {@code code} after the type {@code type}:
     * for example, {@code MA/PROV} or {@code /PROV}.
     */
    private static boolean startsWithCode(String text, String type, String code) {
      return text.startsWith(type + "/" + code) || text.startsWith("/" + code);
    }
  }

  /**
   * Reads one date of transposition. It returns the date if it is a date of the directive ({@link
   * ADayTheMemberStatesApplyADirective}), else none. The date is for the whole directive. {@code
   * amending} are the acts that amend the directive ({@link #clause}).
   */
  Optional<ActDate> transposition(String value, String comment, Set<ActIdentifier> amending) {
    var text = CODE.matcher(comment).replaceAll("$1").strip();
    if (!new ADayTheMemberStatesApplyADirective(text).answer()) {
      return Optional.empty();
    }
    return Optional.of(new ActDate(day(value), Kind.TRANSPOSITION, false, clause(text, amending)));
  }

  /**
   * The code is the first code of Cellar's comment, from the authority table {@code fd_361}.
   *
   * {@snippet
   *  lang="properties" file="catalogue/when-an-act-applies.feature" region="a-day-the-member-states-apply-a-directive"
   * }
   */
  record ADayTheMemberStatesApplyADirective(String text) implements Rule<Boolean> {

    /** The code from the authority table {@code fd_361} for a day of application. */
    private static final String APPLICATION = "APPLICATION";

    private static final Pattern FIRST_CODE = Pattern.compile(APPLICATION + "(?=\\s|$)");

    @Override
    public Boolean answer() {
      return FIRST_CODE.matcher(text).lookingAt();
    }
  }

  /** Reads the day, or no day ({@link APlaceholderIsNoDay}). */
  @Nullable LocalDate day(String value) {
    return new APlaceholderIsNoDay(value).answer().orElse(null);
  }

  /**
   * Cellar writes the day in one of two forms ({@link #DAY}).
   *
   * {@snippet
   *  lang="properties" file="catalogue/when-an-act-applies.feature" region="a-placeholder-is-no-day"
   * }
   *
   * @param value the day as Cellar writes it
   */
  record APlaceholderIsNoDay(String value) implements Rule<Optional<LocalDate>> {

    @Override
    public Optional<LocalDate> answer() {
      return read(value).filter(day -> day.getYear() >= FIRST_YEAR);
    }
  }

  /**
   * Whether Cellar's value is a day: a day that exists, in one of the two forms in which Cellar
   * writes it. A placeholder is a day. For example, 2015-02-29 and 01.01.2009 are not days. The
   * reader of an answer logs a warning for a value that is not a day.
   */
  static boolean isADay(String value) {
    return read(value).isPresent();
  }

  private static Optional<LocalDate> read(String value) {
    try {
      return Optional.of(
          LocalDate.parse(value.length() > 10 ? value.substring(0, 10) : value, DAY));
    } catch (DateTimeException e) {
      return Optional.empty();
    }
  }

  /**
   * Reads the clause in Cellar's comment ({@link WhatSetsADate}), and tells apart the later acts
   * that it names ({@link ALaterActAmendedOrSetTheDate}). {@code amending} are the acts that amend
   * the act of the date.
   */
  private static Clause clause(String text, Set<ActIdentifier> amending) {
    var read = new WhatSetsADate(text).answer();
    var later = new ALaterActAmendedOrSetTheDate(read.named(), amending).answer();
    return new Clause(
        read.from(), read.days(), read.provisions(), later.amendedBy(), later.setBy(), text);
  }

  /**
   * What sets a date, as Cellar's comment tells it.
   *
   * @param from the day that the date counts from, if the comment gives one
   * @param days the number of days after {@code from}, if the comment gives one
   * @param named the later acts that the comment names, in its order
   */
  record ReadClause(
      @Nullable Anchor from,
      @Nullable Integer days,
      List<Provision> provisions,
      List<ActIdentifier> named) {
    ReadClause {
      provisions = List.copyOf(provisions);
      named = List.copyOf(named);
    }
  }

  /**
   * Examples of the clause in Cellar's comment:
   *
   * <ul>
   *   <li>{@code DATPUB +20 V ART 2}
   *   <li>{@code MA/PART V ART 2 ET 32020R0910}
   *   <li>{@code DATNOT}
   *   <li>{@code V ART 2.2(f) ET 2.2(g)}
   *   <li>{@code V ANN III}
   * </ul>
   *
   * {@snippet
   *  lang="properties" file="catalogue/when-an-act-applies.feature" region="what-sets-a-date"}
   */
  record WhatSetsADate(String text) implements Rule<ReadClause> {

    /** Cellar's codes in the comment on a date, by the names that Cellar writes. */
    private enum ClauseCode {
      /** The date counts from the publication. */
      DATPUB,
      /** The date counts from the notification. */
      DATNOT,
      /** The date counts from the date of the document. */
      DATDOC,
      /** An article. */
      ART,
      /** An annex. */
      ANN,
      /** And: one more provision, or a later act. */
      ET,
      /** See. */
      V
    }

    /** Between the first and the last provision of a range. */
    private static final String DASH = "-";

    /** Before a number of days that is a token of its own. */
    private static final String PLUS = "+";

    private static final Pattern PLUS_DAYS = Pattern.compile("\\+(\\d+)");
    private static final Pattern PLAIN_DAYS = Pattern.compile("\\d{1,3}");
    private static final Pattern DIGITS = Pattern.compile("\\d+");
    private static final Pattern ROMAN = Pattern.compile("[IVXLC]+");
    private static final Pattern SPACES = Pattern.compile("\\s+");

    @Override
    public ReadClause answer() {
      Anchor from = null;
      Integer days = null;
      var provisions = new ArrayList<Provision>();
      var named = new ArrayList<ActIdentifier>();
      Provision.Type last = null;
      var tokens = text.isEmpty() ? new String[0] : SPACES.split(text);
      var i = 0;
      while (i < tokens.length) {
        var token = tokens[i];
        var next = i + 1 < tokens.length ? tokens[i + 1] : null;
        var code = codeOf(ClauseCode.class, token);
        switch (code) {
          case DATPUB, DATNOT, DATDOC -> {
            from =
                switch (code) {
                  case DATPUB -> Anchor.PUBLICATION;
                  case DATNOT -> Anchor.NOTIFICATION;
                  default -> Anchor.DOCUMENT;
                };
            // The days are one token "+20", two tokens "+" and "20", or digits only up to 3 digits.
            if (i + 2 < tokens.length
                && PLUS.equals(next)
                && DIGITS.matcher(tokens[i + 2]).matches()) {
              days = Integer.valueOf(tokens[i + 2]);
              i += 2;
            } else if (next != null) {
              var plus = PLUS_DAYS.matcher(next);
              if (plus.matches()) {
                days = Integer.valueOf(plus.group(1));
                i++;
              } else if (PLAIN_DAYS.matcher(next).matches()) {
                days = Integer.valueOf(next);
                i++;
              }
            }
          }
          case ART, ANN -> {
            last = code == ClauseCode.ART ? Provision.Type.ARTICLE : Provision.Type.ANNEX;
            if (next != null && isNumber(last, next)) {
              provisions.add(new Provision(last, next));
              i++;
            } else if (!isDashAndNumber(last, tokens, i + 1)) {
              provisions.add(new Provision(last, null));
            }
          }
          case ET -> {
            if (next != null && ActIdentifier.isCelex(next) && next.matches("\\d{5}[A-Z].*")) {
              named.add(new ActIdentifier(next));
              i++;
            } else if (next != null && last != null && isNumber(last, next)) {
              provisions.add(new Provision(last, next));
              i++;
            }
          }
          case null, default -> {
            if (next != null && last != null && DASH.equals(token) && isNumber(last, next)) {
              provisions.add(new Provision(last, next));
              i++;
            }
            // Skip V and VOIR ("see"), a repeat of the type such as MA/PART or PE, and unknown
            // codes.
            // The clause keeps them in its text.
          }
        }
        i++;
      }
      return new ReadClause(from, days, provisions, named);
    }

    private static boolean isDashAndNumber(Provision.Type type, String[] tokens, int at) {
      return at + 1 < tokens.length && DASH.equals(tokens[at]) && isNumber(type, tokens[at + 1]);
    }

    /**
     * Returns whether a token is the number of a provision of {@code type}, for example 2 or
     * 2.2(f). The number of an annex is also a Roman numeral, for example III. {@code V} alone is
     * not a number. It means "see".
     */
    private static boolean isNumber(Provision.Type type, String token) {
      return Character.isDigit(token.charAt(0))
          || (type == Provision.Type.ANNEX
              && codeOf(ClauseCode.class, token) != ClauseCode.V
              && ROMAN.matcher(token).matches());
    }
  }

  /**
   * Reads the acts that a date's comment names and that amend the act of the date: the answer's
   * {@code ?amending}, CELEX numbers with a space between them.
   */
  private static Set<ActIdentifier> amending(String value) {
    var acts = new LinkedHashSet<ActIdentifier>();
    for (var celex : value.strip().split("\\s+", -1)) {
      if (ActIdentifier.isCelex(celex)) {
        acts.add(new ActIdentifier(celex));
      }
    }
    return acts;
  }

  /**
   * Returns the code of an authority value, for example {@code EV} for {@code {EV|…}}. If the value
   * is not an authority value, it returns the value.
   */
  private static String code(String value) {
    var matcher = CODE.matcher(value);
    return matcher.find() ? matcher.group(1) : value;
  }
}
