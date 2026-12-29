// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.application;

import static java.util.Objects.requireNonNullElseGet;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDates;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActOverTime;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Acts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CataloguedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CitedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Histories;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Inclusions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Lookups;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionId;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Texts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActPage;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActPages;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActText;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.AmendmentTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Applicability;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attributed;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ComparedTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.DifferenceId;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Ends;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Versions;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.WhenItApplies;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.WhoMadeIt;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Differ;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.InPosition;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Content;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outline;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Tag;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Tagging;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
class ActPageService implements ActPages {
  private static final Logger LOG = LoggerFactory.getLogger(ActPageService.class);

  private final Acts acts;
  private final Lookups lookups;
  private final Texts texts;
  private final ComparedTexts compared;
  private final Content content;
  private final Histories histories;
  private final WhoMadeIt who;
  private final WhenItApplies when;
  private final Differ differ;
  private final InPosition inPosition;

  ActPageService(
      Acts acts,
      Lookups lookups,
      Texts texts,
      ComparedTexts compared,
      Content content,
      Histories histories,
      WhoMadeIt who,
      WhenItApplies when,
      Differ differ,
      InPosition inPosition) {
    this.acts = acts;
    this.lookups = lookups;
    this.texts = texts;
    this.compared = compared;
    this.content = content;
    this.histories = histories;
    this.who = who;
    this.when = when;
    this.differ = differ;
    this.inPosition = inPosition;
  }

  @Override
  public ActPage open(
      ActIdentifier id,
      Language language,
      Selection selection,
      @Nullable ActIdentifier comparedWith) {
    var started = System.nanoTime();
    var act = acts.catalogued(id).orElseGet(() -> CataloguedActs.act(lookups, id));
    var preparation = texts.prepare(act, language);
    var tags = texts.tags(preparation);
    var included =
        inLanguage(act, language)
            ? Optional.of(histories.inclusions(act, language, tags))
            : Optional.<Inclusions>empty();
    var ordered = histories.amendingActs(act, language);
    var selected =
        switch (selection) {
          case Selection.Adopted ignored -> act.id();
          case Selection.After(var amendment) -> amendment;
          case Selection.Last ignored -> last(act, ordered, included.orElse(null));
        };
    var corrected =
        Stream.concat(Stream.of(act.id()), ordered.stream())
            .flatMap(each -> histories.corrigenda(act, each, language).stream())
            .toList();
    var named = new LinkedHashSet<>(corrected);
    named.addAll(ordered);
    named.add(selected);
    if (comparedWith != null) {
      named.add(comparedWith);
    }
    var cited = histories.cited(act, language, named);
    var lines = new LinkedHashMap<ActIdentifier, ActPage.ActLine>();
    lines.put(act.id(), line(act, cited, language, act.id(), selected));
    ordered.forEach(each -> lines.put(each, line(act, cited, language, each, selected)));
    var selectedLine =
        requireNonNullElseGet(
            lines.get(selected), () -> line(act, cited, language, selected, selected));
    var otherLine =
        comparedWith == null
            ? null
            : requireNonNullElseGet(
                lines.get(comparedWith), () -> line(act, cited, language, comparedWith, selected));
    var corrigenda = corrected.stream().map(each -> reference(act, cited, language, each)).toList();
    var languages =
        act.timeline().versions().stream()
            .flatMap(version -> version.languages().stream())
            .collect(Collectors.toUnmodifiableSet());
    var reading =
        included
            .map(each ->
                reading(
                    act,
                    cited,
                    new Versions(language, each.timeline(), preparation, each),
                    tags,
                    selected,
                    comparedWith,
                    lines))
            .orElseGet(() -> Reading.state(new ActPage.NoText()));
    var page =
        new ActPage(
            id,
            language,
            act.title(language).orElse(null),
            act.eurLex(id, language),
            selectedLine,
            otherLine,
            reading.texts(),
            reading.changes(),
            reading.outline(),
            reading.withAHistory(),
            ordered.isEmpty() ? List.of() : List.copyOf(lines.values()),
            corrigenda,
            languages);
    LOG.info(
        "Read {} in {} after {}: {} differences, {} counted, {} versions, {} ms",
        id,
        language,
        selected,
        page.changes().size(),
        page.count(),
        preparation.size(),
        TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started));
    return page;
  }

  private static boolean inLanguage(Act act, Language language) {
    return act.timeline().versions().stream()
        .anyMatch(version -> version.languages().contains(language));
  }

  /**
   * Returns the text after the selected act: the last amending act in the order of the list that a
   * text includes, or the act as adopted if a text includes none.
   *
   * @param included what the versions in the language include. Null if no version is in it.
   */
  private static ActIdentifier last(
      Act act, List<ActIdentifier> ordered, @Nullable Inclusions included) {
    if (included == null) {
      return act.id();
    }
    var versions = included.timeline().versions();
    return ordered.reversed().stream()
        .filter(each -> versions.stream().anyMatch(version -> included.includes(version, each)))
        .findFirst()
        .orElseGet(act::id);
  }

  private Reading reading(
      Act act,
      CitedActs cited,
      Versions versions,
      Map<Version, TextTags> tags,
      ActIdentifier selected,
      @Nullable ActIdentifier comparedWith,
      Map<ActIdentifier, ActPage.ActLine> lines) {
    var preparation = versions.preparation();
    if (preparation.preparing()) {
      return Reading.state(new ActPage.Preparing(preparation));
    }
    var language = versions.language();
    var all = versions.timeline().versions();
    var through = all.getLast();
    var start = firstText(act, selected, versions.included());
    var otherStart =
        Optional.ofNullable(comparedWith)
            .flatMap(each -> firstText(act, each, versions.included()));
    if (start.isEmpty() || (comparedWith != null && otherStart.isEmpty())) {
      return Reading.state(new ActPage.NoText());
    }
    if ((!selected.equals(act.id())
            && !AmendmentTexts.settledFrom(versions, start.orElseThrow().first(), through))
        || (comparedWith != null
            && !comparedWith.equals(act.id())
            && otherStart
                .filter(each -> !AmendmentTexts.settledFrom(versions, each.first(), through))
                .isPresent())) {
      return Reading.state(new ActPage.Preparing(preparation));
    }
    var pair = compared.amendmentTexts(act, versions, selected, start.orElseThrow(), through);
    var selectedText = pair.later();
    var otherText =
        otherStart.isEmpty()
            ? pair.earlier()
            : compared
                .amendmentTexts(
                    act,
                    versions,
                    Objects.requireNonNull(comparedWith),
                    otherStart.orElseThrow(),
                    through)
                .later();
    // The two texts of a comparison are in the order of the texts.
    var inOrder = otherText == null || !otherText.date().isAfter(selectedText.date());
    var to = inOrder ? selectedText : Objects.requireNonNull(otherText);
    var from = inOrder ? otherText : selectedText;
    var after = preparation.texts().get(to);
    var before = from == null ? null : preparation.texts().get(from);
    if (after == null
        || after instanceof Text.Failed
        || (from != null && (before == null || before instanceof Text.Failed))) {
      return Reading.state(new ActPage.Failed(preparation));
    }
    if (!(after instanceof Text.Ready later)
        || (before != null && !(before instanceof Text.Ready))) {
      return Reading.state(new ActPage.Preparing(preparation));
    }
    var ready =
        new ActPage.Ready(
            from != null && before instanceof Text.Ready earlier
                ? new ActPage.StoredText(from, earlier.text())
                : null,
            new ActPage.StoredText(to, later.text()));
    if (from == null || from.equals(to)) {
      return content
          .outline(later.text())
          .map(outline ->
              new Reading(
                  ready,
                  List.of(),
                  mark(outline, List.of()),
                  histories.provisionsWithAHistory(histories.overTime(act, language), to, tags)))
          .orElseGet(() -> Reading.state(new ActPage.Failed(preparation)));
    }
    var ends = new Ends(act, versions, from, to, null, null, false);
    return compared
        .attributed(ends, null)
        .map(comparison -> {
          var changes =
              comparison.each().stream()
                  .map(each ->
                      counted(
                          act,
                          cited,
                          language,
                          selected,
                          comparedWith != null,
                          each.difference(),
                          each.made(),
                          lines))
                  .toList();
          return new Reading(
              ready,
              changes,
              mark(comparison.outline(), changes),
              histories.provisionsWithAHistory(histories.overTime(act, language), to, tags));
        })
        .orElseGet(() -> Reading.state(new ActPage.Failed(preparation)));
  }

  /** Returns the first text that includes {@code selected}, or the original text for the act. */
  private Optional<ActOverTime.AmendmentStart> firstText(
      Act act, ActIdentifier selected, Inclusions included) {
    var all = included.timeline().versions();
    return selected.equals(act.id())
        ? all.stream()
            .filter(version -> version.kind() == Version.Kind.ORIGINAL)
            .findFirst()
            .map(original -> new ActOverTime.AmendmentStart(null, original))
        : histories.firstText(selected, included, all);
  }

  private record Reading(
      ActPage.Texts texts,
      List<ActPage.Change> changes,
      List<ActPage.Section> outline,
      List<ProvisionId> withAHistory) {
    static Reading state(ActPage.Texts texts) {
      return new Reading(texts, List.of(), List.of(), List.of());
    }
  }

  private ActPage.ActLine line(
      Act act, CitedActs cited, Language language, ActIdentifier each, ActIdentifier selected) {
    var adopted = act.id().equals(each);
    var title =
        adopted
            ? act.title(language)
            : act.publication(each).flatMap(publication -> publication.title(language));
    var dates = histories.wholeActDates(act, each);
    return new ActPage.ActLine(
        reference(act, cited, language, each),
        title.orElse(null),
        adopted,
        dates.from(),
        dates.clauses(),
        act.dates().entryIntoForce(each).orElse(null),
        selected.equals(each));
  }

  private static ActPage.Reference reference(
      Act act, CitedActs cited, Language language, ActIdentifier each) {
    return new ActPage.Reference(each, cited.cite(each), act.eurLex(each, language));
  }

  private ActPage.Change counted(
      Act act,
      CitedActs cited,
      Language language,
      ActIdentifier selected,
      boolean all,
      Difference difference,
      Attributed.Made made,
      Map<ActIdentifier, ActPage.ActLine> lines) {
    var attribution = made.attribution();
    var without = who.modificationWithoutAnAct(difference.kind());
    var named = new LinkedHashMap<ActIdentifier, ActPage.ByAct>();
    for (var step : attribution.steps()) {
      for (var each : step.acts()) {
        named.put(
            each, byAct(act, cited, language, each, step.modification(), made.applies(), lines));
      }
    }
    attribution
        .acts()
        .forEach(each ->
            named.computeIfAbsent(
                each, id -> byAct(act, cited, language, id, without, made.applies(), lines)));
    var possible =
        attribution.candidates().stream()
            .map(each -> byAct(act, cited, language, each, without, made.applies(), lines))
            .toList();
    return new ActPage.Change(
        difference,
        List.copyOf(named.values()),
        possible,
        made.appeared(),
        without,
        all || attribution.acts().contains(selected));
  }

  private static ActPage.ByAct byAct(
      Act act,
      CitedActs cited,
      Language language,
      ActIdentifier each,
      Modification modification,
      List<Applicability> applies,
      Map<ActIdentifier, ActPage.ActLine> lines) {
    var applicability =
        applies.stream()
            .filter(value -> value.act().equals(each))
            .reduce((first, last) -> last)
            .orElse(null);
    var general =
        Optional.ofNullable(lines.get(each)).map(ActPage.ActLine::appliesFrom).orElse(null);
    var different =
        applicability instanceof Applicability.Applies applied
            ? switch (applied.applying()) {
              case Applying.From from -> from.day().equals(general) ? null : from;
              case Applying.InForce inForce -> inForce.day().equals(general) ? null : inForce;
              case Applying.FromMoreThanOneDay choice -> choice;
              case Applying.SetBy event -> event;
            }
            : null;
    return new ActPage.ByAct(
        reference(act, cited, language, each), modification, applicability, different);
  }

  private static List<ActPage.Section> mark(Outline outline, List<ActPage.Change> changes) {
    var changed = new LinkedHashSet<String>();
    var holding = new LinkedHashSet<String>();
    for (var change : changes) {
      if (change.counts()) {
        if (!change.id().deleted()) {
          changed.add(change.id().eId());
        }
        var where = change.difference().where();
        if (where.section() != null
            && (change.id().deleted() || !where.section().equals(change.id().eId()))) {
          holding.add(where.section());
        }
      }
    }
    return outline.entries().stream().map(entry -> mark(entry, changed, holding)).toList();
  }

  private static ActPage.Section mark(
      Outline.Entry entry, Set<String> changed, Set<String> holding) {
    var children = entry.entries().stream().map(each -> mark(each, changed, holding)).toList();
    return new ActPage.Section(
        entry.eId(),
        entry.kind(),
        entry.num(),
        entry.heading(),
        changed.contains(entry.eId()),
        holding.contains(entry.eId())
            || children.stream().anyMatch(child -> child.changed() || child.holdsChanges()),
        children);
  }

  @Override
  public Optional<ActText<ActPage.Change>> text(ActPage page) {
    if (!(page.texts() instanceof ActPage.Ready(var earlier, var later))) {
      return Optional.empty();
    }
    var started = System.nanoTime();
    var before = earlier == null ? Optional.<Element>empty() : content.read(earlier.id());
    Optional<ActText<ActPage.Change>> text =
        earlier != null && before.isEmpty()
            ? Optional.empty()
            : content
                .read(later.id())
                .map(after ->
                    ActText.of(before.orElse(null), after, page.changes(), inPosition::of));
    LOG.info(
        "Read the text of {} in {} after {}: {} signs, {} ms",
        page.act(),
        page.language(),
        page.selected().reference().act(),
        text.map(each -> each.signs().size()).orElse(0),
        TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started));
    return text;
  }

  @Override
  public Optional<ActPage.PlainText> plainText(ActPage page) {
    var selected =
        page.comparedWith() == null
            ? page
            : open(
                page.act(),
                page.language(),
                page.selected().adopted()
                    ? new Selection.Adopted()
                    : new Selection.After(page.selected().reference().act()),
                null);
    if (!(selected.texts() instanceof ActPage.Ready(_, var later))) {
      return Optional.empty();
    }
    var started = System.nanoTime();
    var text = content.read(later.id()).map(element -> new ActPage.PlainText(later, element));
    LOG.info(
        "Read the plain text of {} in {} after {}: {} results, {} ms",
        page.act(),
        page.language(),
        page.selected().reference().act(),
        text.stream().count(),
        TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started));
    return text;
  }

  @Override
  public Optional<ActPage.OpenChange> change(ActPage page, DifferenceId difference) {
    if (!(page.texts() instanceof ActPage.Ready(var earlier, var later)) || earlier == null) {
      return Optional.empty();
    }
    var started = System.nanoTime();
    var result =
        page.changes().stream()
            .filter(each -> each.id().equals(difference))
            .findFirst()
            .flatMap(change ->
                content
                    .read(earlier.id())
                    .flatMap(before ->
                        content
                            .read(later.id())
                            .map(after -> {
                              var wording =
                                  differ.wording(
                                      before,
                                      tags(earlier),
                                      after,
                                      tags(later),
                                      change.difference());
                              return new ActPage.OpenChange(
                                  change, wording.before(), wording.after());
                            })));
    LOG.info(
        "Read change {} of {} in {}: {} results, {} ms",
        difference,
        page.act(),
        page.language(),
        result.stream().count(),
        TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started));
    return result;
  }

  @Override
  public Optional<ActPage.History> history(ActPage page, ProvisionId provision) {
    if (!(page.texts() instanceof ActPage.Ready(_, var later))) {
      return Optional.empty();
    }
    var started = System.nanoTime();
    var act = acts.catalogued(page.act()).orElseGet(() -> CataloguedActs.act(lookups, page.act()));
    var preparation = texts.preparation(act, page.language());
    var tags = texts.tags(preparation);
    var text = tags.get(later.version());
    Optional<ActPage.History> history =
        text == null || !text.has(provision)
            ? Optional.empty()
            : Optional.of(
                historyOf(
                    act,
                    page.language(),
                    provision,
                    citation(page, later, provision),
                    histories.provisionHistory(
                        act, page.language(), later.version(), provision, tags),
                    content
                        .outlined(later.id())
                        .map(outlined -> tagsOf(outlined.tags(), provision))
                        .orElseGet(List::of)));
    LOG.info(
        "Read history of {} of {} in {}: {} acts, {} ms",
        provision,
        page.act(),
        page.language(),
        history.map(each -> each.changes().size()).orElse(0),
        TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started));
    return history;
  }

  private ActPage.Citation citation(ActPage page, ActPage.StoredText later, ProvisionId provision) {
    if (provision instanceof ProvisionId.Title) {
      return ActPage.Citation.of("title", "");
    }
    var difference = DifferenceId.ofPath(provision.path());
    for (var change : page.changes()) {
      if (change.id().equals(difference)) {
        var occurrence = change.difference().occurrence();
        return ActPage.Citation.of(occurrence.kind(), occurrence.num());
      }
    }
    return content
        .read(later.id())
        .flatMap(element -> differ.citation(element, tags(later), difference.eId()))
        .orElseGet(() -> ActPage.Citation.of("", ""));
  }

  @Override
  public Optional<ActPage.HistoricalChange> historicalChange(
      ActPage historical, ActPage.History history, ActPage.HistoryEntry entry) {
    if (!(historical.texts() instanceof ActPage.Ready(var earlier, var later)) || earlier == null) {
      return Optional.empty();
    }
    var amendment = entry.reference().act();
    var provision = history.provision();
    var id = DifferenceId.ofPath(provision.path());
    var exact =
        historical.changes().stream()
            .filter(each ->
                each.id().equals(id)
                    || (entry.modifications().contains(Modification.DELETED)
                        && each.id().equals(new DifferenceId(true, id.eId()))))
            .filter(each ->
                each.madeBy().stream().anyMatch(by -> by.reference().act().equals(amendment)))
            .findFirst();
    if (exact.isPresent()) {
      return change(historical, exact.orElseThrow().id())
          .map(open ->
              new ActPage.HistoricalChange(
                  open.citation(),
                  open.before(),
                  open.after(),
                  open.madeBy().stream()
                      .filter(by -> by.reference().act().equals(amendment))
                      .toList()));
    }
    return content
        .read(earlier.id())
        .flatMap(before ->
            content
                .read(later.id())
                .flatMap(after -> {
                  var wording =
                      provision instanceof ProvisionId.Title
                          ? differ.titles(before, after)
                          : differ.paired(before, tags(earlier), after, tags(later), id.eId());
                  if (wording.before() == null && wording.after() == null) {
                    return Optional.empty();
                  }
                  var applicability =
                      Optional.ofNullable(entry.applying())
                          .flatMap(applying -> when.clause(amendment, applying))
                          .orElse(null);
                  var by =
                      entry.modifications().stream()
                          .map(modification ->
                              new ActPage.ByAct(
                                  entry.reference(), modification, applicability, null))
                          .toList();
                  return Optional.of(
                      new ActPage.HistoricalChange(
                          history.citation(), wording.before(), wording.after(), by));
                }));
  }

  private Tagging tags(ActPage.StoredText text) {
    return content.tags(text.id()).orElseGet(Tagging::none);
  }

  private ActPage.History historyOf(
      Act act,
      Language language,
      ProvisionId provision,
      ActPage.Citation citation,
      ProvisionHistory facts,
      List<Tag> tags) {
    var cited = histories.cited(act, language, facts.acts());
    return new ActPage.History(
        provision,
        citation,
        facts.acts().stream()
            .map(each -> historyEntry(act, cited, language, each, facts, tags))
            .toList());
  }

  private static List<Tag> tagsOf(Tagging tags, ProvisionId provision) {
    return switch (provision) {
      case ProvisionId.Title ignored -> tags.title();
      case ProvisionId.Occurrence(var eId) -> tags.tagsOf(eId).tags();
      case ProvisionId.Deleted(var eId) -> tags.deletedOccurrences().getOrDefault(eId, List.of());
    };
  }

  /**
   * Returns the entry of {@code each} in the history: what it did, by its tags at the provision,
   * else by its changes in Cellar ({@link WhoMadeIt#tagsElseCellar}), and from when.
   */
  private ActPage.HistoryEntry historyEntry(
      Act act,
      CitedActs cited,
      Language language,
      ActIdentifier each,
      ProvisionHistory facts,
      List<Tag> tags) {
    var changes = facts.changes().stream().filter(change -> change.act().equals(each)).toList();
    var days = new LinkedHashSet<LocalDate>();
    changes.forEach(change -> days.addAll(ActDates.days(change)));
    var byTags = new LinkedHashMap<ActIdentifier, Modification>();
    tags.stream()
        .filter(tag -> tag.act().equals(each.celex()))
        .forEach(tag -> byTags.putIfAbsent(each, tag.modification()));
    var byCellar = new LinkedHashMap<ActIdentifier, Modification>();
    changes.forEach(change -> byCellar.putIfAbsent(each, who.modificationOf(change.role())));
    var modifications = new LinkedHashSet<>(who.tagsElseCellar(byTags, byCellar).values());
    for (var deletion : facts.deletions()) {
      if (deletion.act().equals(each)) {
        modifications.add(Modification.DELETED);
        deletion.around().forEach(change -> days.addAll(ActDates.days(change)));
      }
    }
    return new ActPage.HistoryEntry(
        reference(act, cited, language, each),
        List.copyOf(modifications),
        histories.applying(act, each, days).orElse(null));
  }
}
