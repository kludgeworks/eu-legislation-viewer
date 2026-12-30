// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.application;

import static java.util.Objects.requireNonNullElseGet;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActOverTime;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Acts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CataloguedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CitedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Histories;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.HistoryLink;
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
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.TheChangesOfAnAct;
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
import java.util.HashMap;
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
  private final ReplacedOccurrences replaced;
  private final TheChangesOfAnAct theChanges;

  // One parameter for each injected service.
  @SuppressWarnings("PMD.ExcessiveParameterList")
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
      InPosition inPosition,
      TheChangesOfAnAct theChanges,
      ReplacedOccurrences replaced) {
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
    this.theChanges = theChanges;
    this.replaced = replaced;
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
          case Selection.Last ignored -> histories.lastAmendingAct(act, language, tags);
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
            reading.withALink(),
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
    var start = histories.textAfter(act, selected, versions.included());
    var otherStart =
        Optional.ofNullable(comparedWith)
            .flatMap(each -> histories.textAfter(act, each, versions.included()));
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
    // A failed text can be the later text of an amending act, so its texts are not known.
    var failedText =
        (selected.equals(act.id())
                ? Optional.<Version>empty()
                : firstFailed(versions, start.orElseThrow().first(), through))
            .or(() ->
                act.id().equals(comparedWith)
                    ? Optional.empty()
                    : otherStart.flatMap(each -> firstFailed(versions, each.first(), through)));
    if (failedText.isPresent()) {
      return Reading.state(failed(act, versions, failedText.orElseThrow(), lines));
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
    if (after == null || after instanceof Text.Failed) {
      return Reading.state(failed(act, versions, to, lines));
    }
    if (from != null && (before == null || before instanceof Text.Failed)) {
      return Reading.state(failed(act, versions, from, lines));
    }
    var earlier = before instanceof Text.Ready built ? built : null;
    if (!(after instanceof Text.Ready later) || (before != null && earlier == null)) {
      return Reading.state(new ActPage.Preparing(preparation));
    }
    var ready =
        new ActPage.Ready(
            from != null && earlier != null ? new ActPage.StoredText(from, earlier.text()) : null,
            new ActPage.StoredText(to, later.text()));
    if (from == null || from.equals(to)) {
      return content
          .outline(later.text())
          .map(outline ->
              new Reading(
                  ready,
                  List.of(),
                  mark(outline, List.of()),
                  histories.provisionsWithALink(histories.overTime(act, language), to, tags)))
          .orElseGet(() -> Reading.state(failed(act, versions, to, lines)));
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
                          comparedWith,
                          each.difference(),
                          each.made(),
                          lines))
                  .toList();
          return new Reading(
              ready,
              changes,
              mark(comparison.outline(), changes),
              histories.provisionsWithALink(histories.overTime(act, language), to, tags));
        })
        .orElseGet(() -> Reading.state(failed(act, versions, to, lines)));
  }

  /** Returns the first version from {@code first} through {@code through} whose text failed. */
  private static Optional<Version> firstFailed(Versions versions, Version first, Version through) {
    var all = versions.timeline().versions();
    return all.subList(all.indexOf(first), all.indexOf(through) + 1).stream()
        .filter(version -> versions.preparation().texts().get(version) instanceof Text.Failed)
        .findFirst();
  }

  /**
   * Returns the state of a page whose text of {@code version} failed, with the acts of the list
   * whose first texts come just before and just after that version. An act counts only if its page
   * can show a text. The page of an amending act fails if a text from its first text to the last
   * version failed. The page of the act as adopted fails if its own text failed.
   */
  private ActPage.Failed failed(
      Act act, Versions versions, Version version, Map<ActIdentifier, ActPage.ActLine> lines) {
    ActPage.ActLine before = null;
    ActPage.ActLine after = null;
    Version beforeText = null;
    Version afterText = null;
    for (var each : lines.entrySet()) {
      var first =
          histories
              .textAfter(act, each.getKey(), versions.included())
              .map(ActOverTime.AmendmentStart::first);
      if (first.isEmpty()) {
        continue;
      }
      var text = first.orElseThrow();
      var through =
          each.getKey().equals(act.id()) ? text : versions.timeline().versions().getLast();
      if (firstFailed(versions, text, through).isPresent()) {
        continue;
      }
      if (text.date().isBefore(version.date())
          && (beforeText == null || !text.date().isBefore(beforeText.date()))) {
        before = each.getValue();
        beforeText = text;
      } else if (text.date().isAfter(version.date())
          && (afterText == null || text.date().isBefore(afterText.date()))) {
        after = each.getValue();
        afterText = text;
      }
    }
    return new ActPage.Failed(versions.preparation(), version, before, after);
  }

  private record Reading(
      ActPage.Texts texts,
      List<ActPage.Change> changes,
      List<ActPage.Section> outline,
      List<ProvisionId> withALink) {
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
      @Nullable ActIdentifier comparedWith,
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
        theChanges.changeOf(selected, comparedWith, attribution.acts()));
  }

  private ActPage.ByAct byAct(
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
            ? when.apart(applied.applying(), general).orElse(null)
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
        var section = where.section();
        if (section != null && (change.id().deleted() || !section.equals(change.id().eId()))) {
          holding.add(section);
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
    if (!(page.texts()
        instanceof ActPage.Ready(ActPage.@Nullable StoredText earlier, ActPage.StoredText later))) {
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
        text.stream().mapToInt(each -> each.signs().size()).sum(),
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
  public boolean hasAHistory(ActPage page, ProvisionId provision) {
    if (page.withALink().contains(provision)) {
      return true;
    }
    if (!(page.texts() instanceof ActPage.Ready(_, var later))) {
      return false;
    }
    var act = acts.catalogued(page.act()).orElseGet(() -> CataloguedActs.act(lookups, page.act()));
    var tags = texts.tags(texts.preparation(act, page.language()));
    return tags.containsKey(later.version())
        && histories.historyLink(act, page.language(), later.version(), provision, tags)
            != HistoryLink.NONE;
  }

  @Override
  public boolean amends(ActPage page, ActIdentifier act) {
    return page.amendingActs().stream()
        .anyMatch(line -> !line.adopted() && line.reference().act().equals(act));
  }

  @Override
  public boolean lists(ActPage page, ActIdentifier act) {
    return page.amendingActs().stream().anyMatch(line -> line.reference().act().equals(act));
  }

  @Override
  public Optional<ActPage.OpenChange> change(ActPage page, DifferenceId difference) {
    if (!(page.texts()
            instanceof
            ActPage.Ready(ActPage.@Nullable StoredText earlier, ActPage.StoredText later))
        || earlier == null) {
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
                                      change.difference(),
                                      replaced.between(earlier.id(), later.id()));
                              var occurrence = change.difference().occurrence();
                              return new ActPage.OpenChange(
                                  change,
                                  differ.citation(occurrence.kind(), occurrence.num()),
                                  wording.before(),
                                  wording.after());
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
                    later,
                    citation(page, later, provision),
                    histories.provisionHistory(
                        act, page.language(), later.version(), provision, tags),
                    content
                        .outlined(later.id())
                        .map(outlined -> tagsOf(outlined.tags(), provision))
                        .orElseGet(List::of),
                    histories.inclusions(act, page.language(), tags)));
    LOG.info(
        "Read history of {} of {} in {}: {} acts, {} ms",
        provision,
        page.act(),
        page.language(),
        history.stream().mapToInt(each -> each.changes().size()).sum(),
        TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started));
    return history;
  }

  private ActPage.Citation citation(ActPage page, ActPage.StoredText later, ProvisionId provision) {
    if (provision instanceof ProvisionId.Title) {
      return new ActPage.Citation("title", "");
    }
    var difference = DifferenceId.ofPath(provision.path());
    for (var change : page.changes()) {
      if (change.id().equals(difference)) {
        var occurrence = change.difference().occurrence();
        return differ.citation(occurrence.kind(), occurrence.num());
      }
    }
    return content
        .read(later.id())
        .flatMap(element ->
            differ.citation(element, tags(later), difference.eId(), difference.deleted()))
        .orElseGet(() -> new ActPage.Citation("", ""));
  }

  @Override
  public Optional<ActPage.HistoricalChange> historicalChange(
      ActPage historical, ActPage.History history, ActPage.HistoryEntry entry) {
    if (!(historical.texts()
            instanceof
            ActPage.Ready(ActPage.@Nullable StoredText earlier, ActPage.StoredText later))
        || earlier == null) {
      return Optional.empty();
    }
    var amendment = entry.reference().act();
    var provision = history.provision();
    var eId = eIdIn(history, later, DifferenceId.ofPath(provision.path()));
    var deleted = entry.modifications().contains(Modification.DELETED);
    var exact =
        historical.changes().stream()
            .filter(each ->
                each.id().equals(new DifferenceId(false, eId))
                    || (deleted && each.id().equals(new DifferenceId(true, eId))))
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
                          : differ.paired(
                              before,
                              tags(earlier),
                              after,
                              tags(later),
                              eId,
                              replaced.between(earlier.id(), later.id()));
                  if (wording.before() == null && wording.after() == null) {
                    return Optional.empty();
                  }
                  var applicability = entry.applicability();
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

  /**
   * Returns the eId that the provision of {@code history} has in {@code later}. A live provision
   * can have a different eId there, because a consolidated text can nest it differently. A kept
   * deletion keeps its eId.
   */
  private String eIdIn(ActPage.History history, ActPage.StoredText later, DifferenceId id) {
    var text = history.text();
    if (id.deleted() || text.id().equals(later.id())) {
      return id.eId();
    }
    var inLater = text.version().date().isAfter(later.version().date());
    var earlier = inLater ? later : text;
    var after = inLater ? text : later;
    return content
        .read(earlier.id())
        .flatMap(before ->
            content
                .read(after.id())
                .flatMap(element ->
                    differ.eIdInTheOther(
                        before,
                        tags(earlier),
                        element,
                        tags(after),
                        id.eId(),
                        inLater,
                        replaced.between(earlier.id(), after.id()))))
        .orElseGet(id::eId);
  }

  private Tagging tags(ActPage.StoredText text) {
    return content.tags(text.id()).orElseGet(Tagging::none);
  }

  private ActPage.History historyOf(
      Act act,
      Language language,
      ProvisionId provision,
      ActPage.StoredText text,
      ActPage.Citation citation,
      ProvisionHistory facts,
      List<Tag> tags,
      Inclusions included) {
    var cited = histories.cited(act, language, facts.acts());
    var holders = holders(text, facts);
    return new ActPage.History(
        provision,
        text,
        citation,
        facts.acts().stream()
            .map(each ->
                historyEntry(
                    act,
                    cited,
                    language,
                    each,
                    facts,
                    tags,
                    included,
                    text.version(),
                    holders.get(each)))
            .toList());
  }

  /** Returns how {@code text} cites each occurrence where an act changed what it holds. */
  private Map<ActIdentifier, ActPage.Citation> holders(
      ActPage.StoredText text, ProvisionHistory facts) {
    if (facts.holders().isEmpty()) {
      return Map.of();
    }
    var tagging = tags(text);
    return content
        .read(text.id())
        .map(element -> {
          var cited = new HashMap<ActIdentifier, ActPage.Citation>();
          facts
              .holders()
              .forEach((each, eId) ->
                  differ
                      .citation(element, tagging, eId, false)
                      .ifPresent(citation -> cited.put(each, citation)));
          return Map.copyOf(cited);
        })
        .orElseGet(Map::of);
  }

  private static List<Tag> tagsOf(Tagging tags, ProvisionId provision) {
    return switch (provision) {
      case ProvisionId.Title ignored -> tags.title();
      case ProvisionId.Occurrence(var eId) -> tags.tagsOf(eId).tags();
      case ProvisionId.Deleted(var eId) -> tags.deletedOccurrences().getOrDefault(eId, List.of());
    };
  }

  private ActPage.HistoryEntry historyEntry(
      Act act,
      CitedActs cited,
      Language language,
      ActIdentifier each,
      ProvisionHistory facts,
      List<Tag> tags,
      Inclusions included,
      Version reading,
      ActPage.@Nullable Citation holder) {
    var modifications =
        who.modificationsInAHistory(
            each,
            tags.stream()
                .filter(tag -> tag.act().equals(each.celex()))
                .map(Tag::modification)
                .toList(),
            facts.changes().stream()
                .filter(change -> change.act().equals(each))
                .map(Amendment::role)
                .toList(),
            facts.deletions().stream().anyMatch(deletion -> deletion.act().equals(each)));
    return new ActPage.HistoryEntry(
        reference(act, cited, language, each),
        modifications,
        when.inAHistory(
                act, included, reading, each, histories.applying(act, each, facts).orElse(null))
            .orElse(null),
        holder);
  }
}
