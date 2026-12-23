// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Publication;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Applicability;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attributed;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attribution;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.LastChange;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.WhoMadeAChange;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Alternatives;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Link;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import java.net.URI;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * The sidenote of a difference. It shows beside the difference and says who made the difference.
 *
 * <p>The rules are the domain's: {@link
 * dev.groknull.kludgeworks.eu.legislation.viewer.comparison.WhoMadeIt#attributed} finds the acts
 * that made the difference, in their steps, and from when each act's change applies ({@link
 * Applicability}). This class puts them into words. Where no act is named, the sidenote does not
 * guess: if the acts between the two versions are all of one version, it says that one of them made
 * the difference, but not which. If not, it says that no act is named.
 *
 * @param made who made the difference. For example, "Inserted by 2019/103, then replaced by
 *     2021/255", or "The data does not say which act amended this. It was 2019/103 or 2019/1583."
 * @param attribution who made the difference: the acts that made it, or the acts of which one made
 *     it
 * @param dates when each of these acts applies, with what sets the date, one line for each act. For
 *     example, "applies from 31 December 2021 · Article 2 of 2019/103, as amended by 2020/910". The
 *     clause that sets the date links to EUR-Lex. The later acts that amended the clause, or that
 *     set the day that the clause left to them, link to EUR-Lex too.
 * @param published how the acts that made the difference, or may have made it, were published, one
 *     line for each act. Null where no act is named.
 * @param prospective what the sidenote says where a change of the difference does not apply on the
 *     later day of the comparison yet, a prospective amendment. The difference then has an amber
 *     bar. Null where each change applies.
 */
public record SidenoteView(
    @Nullable Message made,
    Attribution attribution,
    List<Message> dates,
    @Nullable String published,
    @Nullable Message prospective,
    List<CellNote> cells) {

  /** Up to this many cells, a line of a table names their columns. */
  private static final int NAMED = 3;

  private static final String ACT = "act";
  private static final String ACTS = "acts";
  private static final String DAY = "day";
  private static final String DID = "did";
  private static final String FORM = "form";
  private static final String COLUMN = "column";
  private static final String MADE = "made";
  private static final String LINE = "line";
  private static final String CLAUSE = "clause";

  /** Grammatical form for step messages in {@code words.properties}. */
  enum Form {
    VERBOSE,
    PLAIN
  }

  /**
   * One per-cell or per-row table sidenote line.
   *
   * @param cellIds the shared-text cell or row ids of the line, each matching a {@code data-cell}.
   *     Cells and rows whose lines say the same thing share one line.
   * @param made the column-prefixed or act-only message (with EUR-Lex act links)
   * @param dates applicability date lines for this cell or row
   * @param published hover tooltip showing Official Journal references of its acts
   * @param prospective prospective-change note if the cell does not apply yet
   */
  public record CellNote(
      List<String> cellIds,
      Message made,
      List<Message> dates,
      @Nullable String published,
      @Nullable Message prospective) {
    public CellNote {
      cellIds = List.copyOf(cellIds);
      dates = List.copyOf(dates);
    }
  }

  /**
   * Returns whether a change of the difference does not apply on the later day of the comparison
   * yet: in the difference, or in one of its cells or rows. The sidenote then has the amber bar.
   */
  public boolean warns() {
    return prospective != null || cells.stream().anyMatch(cell -> cell.prospective() != null);
  }

  public SidenoteView {
    dates = List.copyOf(dates);
    cells = List.copyOf(cells);
  }

  /** Returns a sidenote with no per-cell table breakdown. */
  public SidenoteView(
      @Nullable Message made,
      Attribution attribution,
      List<Message> dates,
      @Nullable String published,
      @Nullable Message prospective) {
    this(made, attribution, dates, published, prospective, List.of());
  }

  /**
   * Returns the sidenote of {@code attributed}, a difference with who made it ({@link
   * dev.groknull.kludgeworks.eu.legislation.viewer.comparison.WhoMadeIt#attributed}).
   *
   * @param only the act whose changes the comparison is limited to, if any
   * @param today the day of the page. It gives the tense of a change that does not apply yet.
   * @param language the language of the links
   * @param cite how a page of {@code act} cites each act that it names
   */
  public static SidenoteView of(
      Act act,
      Attributed attributed,
      @Nullable ActIdentifier only,
      LocalDate today,
      Language language,
      Function<ActIdentifier, String> cite) {
    return of(new Naming(act, cite), attributed, only, today, language);
  }

  private static SidenoteView of(
      Naming act,
      Attributed attributed,
      @Nullable ActIdentifier only,
      LocalDate today,
      Language language) {
    var cells = cellNotes(act, attributed, only, today, language);
    if (!cells.isEmpty() && !attributed.difference().proseEdited()) {
      // The cell lines say which change does not apply yet. The top line says it only where no
      // cell line does.
      var notApplying = attributed.made().notApplying();
      var prospective =
          notApplying == null || cells.stream().anyMatch(cell -> cell.prospective() != null)
              ? null
              : prospectiveMessage(act, notApplying, today);
      return new SidenoteView(
          null, attributed.made().attribution(), List.of(), null, prospective, cells);
    }
    var entry =
        entry(
            act,
            attributed.made().attribution(),
            attributed.made().applies(),
            attributed.made().appeared(),
            attributed.difference().modificationWithoutAnAct(),
            only,
            language,
            Form.VERBOSE,
            true);
    var notApplying = attributed.made().notApplying();
    var prospective = notApplying == null ? null : prospectiveMessage(act, notApplying, today);
    return new SidenoteView(
        entry.made(),
        attributed.made().appeared() != null ? Attribution.NONE : entry.attribution(),
        entry.dates(),
        entry.published(),
        prospective,
        cells);
  }

  private static Message prospectiveMessage(
      Naming act, Attributed.NotApplying notApplying, LocalDate today) {
    var day = notApplying.day();
    return Message.of(day.isBefore(today) ? "sidenote.notApplying.past" : "sidenote.notApplying")
        .with(ACT, act.cited(notApplying.act()))
        .with(DAY, day);
  }

  private static List<CellNote> cellNotes(
      Naming act,
      Attributed attributed,
      @Nullable ActIdentifier only,
      LocalDate today,
      Language language) {
    if (attributed.cells().isEmpty()) {
      return List.of();
    }
    var actsByRow = new HashMap<String, Set<ActIdentifier>>();
    for (var cell : attributed.cells()) {
      actsByRow
          .computeIfAbsent(cell.rowId(), _ -> new LinkedHashSet<>())
          .addAll(cell.made().attribution().acts());
    }
    var lines = new LinkedHashMap<Line, Places>();
    for (var cell : attributed.cells()) {
      boolean withColumn =
          cell.column() != null
              && (cell.change() == Difference.CellChange.CELL
                  || (cell.change() == Difference.CellChange.VALUE
                      && actsByRow.getOrDefault(cell.rowId(), Set.of()).size() > 1));
      var entry = cellEntry(act, cell, only, language, true);
      var notApplying = cell.made().notApplying();
      var prospective = notApplying == null ? null : prospectiveMessage(act, notApplying, today);
      // A plain line names only the acts. So the same acts in the same steps say the same thing,
      // whatever each act did. A line with no act known says what happened: all of it must match.
      Object who =
          cell.made().attribution().steps().isEmpty() || cell.made().appeared() != null
              ? entry.made()
              : cell.made().attribution().steps().stream().map(Attribution.Step::acts).toList();
      lines
          .computeIfAbsent(
              new Line(who, entry.dates(), entry.published(), prospective),
              _ ->
                  new Places(
                      entry.made(),
                      cellEntry(act, cell, only, language, false).made(),
                      new ArrayList<>()))
          .places()
          .add(
              new Place(
                  cell.cellId(), cell.kind(), cell.change(), withColumn ? cell.column() : null));
    }
    var out = new ArrayList<CellNote>(lines.size());
    lines.forEach((line, places) ->
        out.add(
            new CellNote(
                places.places().stream().map(Place::cellId).toList(),
                places.said(),
                line.dates(),
                line.published(),
                line.prospective())));
    return List.copyOf(out);
  }

  private static Entry cellEntry(
      Naming act,
      Attributed.CellAttribution cell,
      @Nullable ActIdentifier only,
      Language language,
      boolean capitalized) {
    return entry(
        act,
        cell.made().attribution(),
        cell.made().applies(),
        cell.made().appeared(),
        WhoMadeAChange.modificationWithoutAnAct(cell.kind()),
        only,
        language,
        Form.PLAIN,
        capitalized);
  }

  /**
   * What a line of a table says: who made the change, from when it applies, and whether it does not
   * apply yet. The cells and rows of one difference whose lines say the same share one line.
   */
  private record Line(
      Object who, List<Message> dates, @Nullable String published, @Nullable Message prospective) {}

  /**
   * The cells and rows of one line.
   *
   * @param made who made them, at the start of the line
   * @param madeAfter who made them, after the names of the columns
   */
  private record Places(Message made, Message madeAfter, List<Place> places) {

    /**
     * Returns the words of the line. One place says who made it, after the name of its column if it
     * has one. Up to {@value SidenoteView#NAMED} cells, each in a different column, say the names
     * of their columns. More places, or rows, say how many of each changed.
     */
    Message said() {
      var columns = places.stream().map(Place::column).filter(Objects::nonNull).distinct().toList();
      if (columns.size() == places.size() && columns.size() <= NAMED) {
        return Message.of("sidenote.cell")
            .with(COLUMN, String.join(", ", columns))
            .with(MADE, madeAfter);
      }
      if (places.size() == 1) {
        return made;
      }
      var counted =
          places.stream()
              .collect(
                  Collectors.groupingBy(
                      place ->
                          new Counted(
                              place.kind(), place.change() == Difference.CellChange.WHOLE_ROW),
                      LinkedHashMap::new,
                      Collectors.counting()))
              .entrySet()
              .stream()
              .map(count ->
                  Message.of(
                          count.getKey().row() ? "sidenote.places.rows" : "sidenote.places.cells")
                      .with("count", count.getValue())
                      .with("kind", count.getKey().kind()))
              .reduce((before, next) ->
                  Message.of("sidenote.places.and").with("before", before).with("next", next))
              .orElseThrow();
      return Message.of("sidenote.cells").with("places", counted).with(MADE, made);
    }
  }

  /** One cell or row of a line, and the name of its column if the line names it. */
  private record Place(
      String cellId, Difference.Kind kind, Difference.CellChange change, @Nullable String column) {}

  /** What a line counts: rows or cells, and what happened to them. */
  private record Counted(Difference.Kind kind, boolean row) {}

  private record Entry(
      Message made, Attribution attribution, List<Message> dates, @Nullable String published) {}

  private static Entry entry(
      Naming act,
      Attribution attribution,
      List<Applicability> appliesList,
      Attributed.@Nullable Appeared appeared,
      Modification modificationWithoutAct,
      @Nullable ActIdentifier only,
      Language language,
      Form form,
      boolean capitalized) {
    if (appeared != null) {
      return appearedEntry(act, appeared, modificationWithoutAct, language, form, capitalized);
    }
    var dates =
        appliesList.stream()
            .map(applicability -> applies(act, applicability, language, true))
            .toList();
    if (attribution.steps().isEmpty()) {
      return unknownEntry(act, attribution, dates, modificationWithoutAct, language, form);
    }
    Message chain = null;
    for (var step : attribution.steps()) {
      var did =
          Message.of(chain == null ? "modification.first" : "modification")
              .with("modification", step.modification());
      var made = step(act, did, step.acts(), only, language, form);
      chain =
          chain == null
              ? made
              : Message.of("sidenote.then").with("before", chain).with("next", made);
    }
    return new Entry(
        Objects.requireNonNull(chain),
        attribution,
        dates,
        act.citations(attribution.acts(), language));
  }

  /**
   * Returns one step in words: what {@code acts} did. For example, "Replaced by 2019/103 and
   * 2019/1583 together". Where the comparison is limited to the changes of {@code only}, and it is
   * one of two or more acts of the step, the step names it first.
   */
  private static Message step(
      Naming act,
      Message did,
      List<ActIdentifier> acts,
      @Nullable ActIdentifier only,
      Language language,
      Form form) {
    var cited = form == Form.PLAIN ? links(act, acts, language) : names(act, acts);
    if (acts.size() == 1) {
      return Message.of("sidenote.made").with(FORM, form).with(DID, did).with(ACTS, cited);
    }
    if (only != null && acts.contains(only)) {
      var others = acts.stream().filter(each -> !each.equals(only)).toList();
      return Message.of("sidenote.made.with")
          .with(FORM, form)
          .with(DID, did)
          .with(ACT, form == Form.PLAIN ? link(act, only, language) : act.cited(only))
          .with(ACTS, form == Form.PLAIN ? links(act, others, language) : names(act, others));
    }
    return Message.of("sidenote.made.together").with(FORM, form).with(DID, did).with(ACTS, cited);
  }

  private static Entry unknownEntry(
      Naming act,
      Attribution attribution,
      List<Message> dates,
      Modification modificationWithoutAct,
      Language language,
      Form form) {
    var did = Message.of("modification").with("modification", modificationWithoutAct);
    var candidates = attribution.candidates();
    if (candidates.isEmpty()) {
      return new Entry(
          Message.of("sidenote.unsaid").with(DID, did), Attribution.NONE, List.of(), null);
    }
    var alt =
        form == Form.PLAIN
            ? new Alternatives(links(act, candidates, language))
            : new Alternatives(names(act, candidates));
    return new Entry(
        Message.of("sidenote.unsaid.candidates").with(DID, did).with(ACTS, alt),
        attribution,
        dates,
        act.citations(candidates, language));
  }

  private static Entry appearedEntry(
      Naming act,
      Attributed.Appeared appeared,
      Modification modificationWithoutAct,
      Language language,
      Form form,
      boolean capitalized) {
    var did =
        Message.of(capitalized ? "modification.first" : "modification")
            .with("modification", modificationWithoutAct);
    var consolidates = appeared.consolidates();
    var day = appeared.version().date();
    var made =
        consolidates.isEmpty()
            ? Message.of("sidenote.appeared").with(DID, did).with(DAY, day)
            : Message.of("sidenote.appeared.consolidates")
                .with(DID, did)
                .with(DAY, day)
                .with(
                    ACTS,
                    form == Form.PLAIN
                        ? links(act, consolidates, language)
                        : names(act, consolidates));
    return new Entry(made, Attribution.NONE, List.of(), null);
  }

  /** Returns link arguments to EUR-Lex for each act, in order. */
  private static List<Link> links(Naming act, Collection<ActIdentifier> acts, Language language) {
    return acts.stream().map(each -> link(act, each, language)).toList();
  }

  /** Returns the numbers of the acts, as the pages name them. A message shows them as a list. */
  private static List<String> names(Naming act, Collection<ActIdentifier> acts) {
    return acts.stream().map(act::cited).toList();
  }

  /**
   * Returns {@code applicability} as the date line of the sidenote says it.
   *
   * @param named whether the line starts with the act. It does not where the line before names the
   *     act already.
   */
  private static Message applies(
      Naming act, Applicability applicability, Language language, boolean named) {
    return switch (applicability) {
      case Applicability.Corrects corrects -> corrects(act, corrects, named);
      case Applicability.Applies applies -> {
        var when = when(applies.applying());
        var line =
            named
                ? Message.of("sidenote.named")
                    .with("who", named(act, applies.act()))
                    .with("when", when)
                : when;
        yield clause(act, applies, language)
            .map(clause ->
                Message.of(
                        applies.applying() instanceof Applying.SetBy
                            ? "sidenote.clause.setIn"
                            : "sidenote.clause")
                    .with(LINE, line)
                    .with(CLAUSE, clause))
            .orElse(line);
      }
    };
  }

  /**
   * Returns the date line of a corrigendum. For example, "Corrigendum 4 to 2017/815 corrects
   * 2017/815 from 1 June 2017 · first in the text of 1 January 2026".
   */
  private static Message corrects(Naming act, Applicability.Corrects corrects, boolean named) {
    var from = corrects.from();
    var line =
        (from == null
                ? Message.of(named ? "sidenote.corrects" : "sidenote.corrects.unnamed")
                : Message.of(named ? "sidenote.corrects.from" : "sidenote.corrects.unnamed.from")
                    .with(DAY, from))
            .with(ACT, act.cited(corrects.act()))
            .with("corrected", act.cited(corrects.corrected()));
    var firstIn = corrects.firstIn();
    return firstIn == null
        ? line
        : Message.of("sidenote.corrects.firstIn").with(LINE, line).with(DAY, firstIn);
  }

  /** Returns when an act applies, without the act. For example, "applies from 1 June 2017". */
  private static Message when(Applying applying) {
    var dates = applying.dates();
    return switch (applying) {
      case Applying.SetBy _ -> Message.of("sidenote.when.setBy");
      case Applying.From from ->
          Message.of(from.entryIntoForce() ? "sidenote.when.from.entry" : "sidenote.when.from")
              .with(DAY, day(from.day(), dates));
      case Applying.InForce inForce ->
          Message.of("sidenote.when.inForce").with(DAY, day(inForce.day(), dates));
      case Applying.FromMoreThanOneDay parts ->
          Message.of("sidenote.when.parts")
              .with("parts", parts.starts().stream().map(start -> part(start, dates)).toList());
    };
  }

  /** Returns a part in words. For example, "a part from 1 October 2026". */
  private static Message part(Applying.Start part, List<ActDate> dates) {
    var key =
        part.entryIntoForce()
            ? "sidenote.part.entry"
            : part.forPart() ? "sidenote.part.part" : "sidenote.part";
    return Message.of(key).with(DAY, day(part.day(), dates));
  }

  /** Returns {@code day} with the note of its source: the least certain source of its dates. */
  private static Message day(LocalDate day, List<ActDate> dates) {
    return Message.of("date.sourced")
        .with(DAY, day)
        .with("source", ActDate.Source.on(dates, day).orElse(ActDate.Source.CELLAR));
  }

  /**
   * Returns the clause that sets the dates of an act, linked to EUR-Lex, with the later acts that
   * amended it and those that set the day that it left to them. Returns empty where the data names
   * no provision. For example, "Article 2 of 2019/103, as amended by 2020/910". The link opens the
   * act at its first provision.
   */
  private static Optional<Message> clause(
      Naming act, Applicability.Applies applies, Language language) {
    if (applies.clause().isEmpty()) {
      return Optional.empty();
    }
    var amending = applies.act();
    Message clause =
        Message.of("sidenote.clause.link")
            .with(
                CLAUSE,
                Link.saying(
                        act.eurLex(amending, language, applies.clause().getFirst()).toString(),
                        Message.of(CLAUSE)
                            .with(
                                "provisions",
                                applies.clause().stream()
                                    .map(ActDate.Provision::cited)
                                    .collect(Collectors.joining(", ")))
                            .with(ACT, act.cited(amending)))
                    .toEurLex());
    for (var each : applies.amendedBy()) {
      clause =
          Message.of("sidenote.clause.amendedBy")
              .with(CLAUSE, clause)
              .with(ACT, link(act, each, language));
    }
    for (var each : applies.setBy()) {
      clause =
          Message.of("sidenote.clause.setBy")
              .with(CLAUSE, clause)
              .with(ACT, link(act, each, language));
    }
    return Optional.of(
        applies.applying() instanceof Applying.FromMoreThanOneDay
            ? Message.of("sidenote.clause.parts").with(CLAUSE, clause)
            : clause);
  }

  /**
   * Returns {@code each} as a link to EUR-Lex, named as the pages name it, with its citation for
   * the hover. For example, "2023/201", and "2023/201: Commission Implementing Decision (EU)
   * 2023/201 of 30 January 2023 … · OJ L 27, 31.1.2023".
   */
  private static Link link(Naming act, ActIdentifier each, Language language) {
    return Link.naming(act.eurLex(each, language).toString(), act.cited(each))
        .toEurLex()
        .titled(act.citation(each, language));
  }

  /**
   * Returns how a date line names {@code amending}: its number, then its OJ reference where the
   * catalogue has it. For example, "2026/449 · OJ L, 2026/449, 2.3.2026 ·".
   */
  private static Message named(Naming act, ActIdentifier amending) {
    var cited = act.cited(amending);
    return act.publication(amending)
        .map(Publication::journal)
        .map(journal ->
            Message.of("sidenote.act.journal")
                .with(ACT, cited)
                .with("journal", journal.reference()))
        .orElseGet(() -> Message.of("sidenote.act").with(ACT, cited));
  }

  /**
   * Returns the history of a provision that is the same in both texts, as the Synopsis shows it
   * beside the provision: what last made it as it is, {@code last} ({@link
   * dev.groknull.kludgeworks.eu.legislation.viewer.comparison.WhenItApplies#lastChange}), in words.
   * The date line does not name the act, because the line before names it already. For example,
   * "Last changed by 2019/103 (replaced) · applies from 1 February 2019".
   *
   * @param cite how a page of {@code act} cites each act that it names
   */
  public static History history(
      Act act, LastChange last, Language language, Function<ActIdentifier, String> cite) {
    return history(new Naming(act, cite), last, language);
  }

  private static History history(Naming act, LastChange last, Language language) {
    return switch (last) {
      case LastChange.Original(var applicability) ->
          new History(
              Message.of("sidenote.history.original"),
              applicability == null ? null : applies(act, applicability, language, false));
      case LastChange.ByAct(var each, var modification, var applicability) ->
          new History(
              Message.of("sidenote.history.byAct")
                  .with(ACT, act.cited(each))
                  .with(DID, Message.of("modification").with("modification", modification)),
              applicability == null ? null : applies(act, applicability, language, false));
    };
  }

  /** The act of a comparison, and how its pages cite each act that it names. */
  private record Naming(Act act, Function<ActIdentifier, String> cite) {

    String cited(ActIdentifier each) {
      return cite.apply(each);
    }

    String citation(ActIdentifier each, Language language) {
      return act.citation(each, cite, language);
    }

    String citations(List<ActIdentifier> acts, Language language) {
      return act.citations(acts, cite, language);
    }

    URI eurLex(ActIdentifier each, Language language) {
      return act.eurLex(each, language);
    }

    URI eurLex(ActIdentifier each, Language language, ActDate.Provision provision) {
      return act.eurLex(each, language, provision);
    }

    Optional<Publication> publication(ActIdentifier each) {
      return act.publication(each);
    }
  }

  /**
   * The history of a provision, as the Synopsis shows it beside a provision that is the same in
   * both versions.
   *
   * @param said what last made the provision as it is. For example, "Last changed by 2019/103
   *     (replaced)" or "As in the original act".
   * @param applies when that change applies, with what sets the date. Null where nothing says.
   */
  public record History(Message said, @Nullable Message applies) {}
}
