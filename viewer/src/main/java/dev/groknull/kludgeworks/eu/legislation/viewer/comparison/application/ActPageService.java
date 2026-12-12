// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.application;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDates;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActOverTime;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Acts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CataloguedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.DatedAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Lookups;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionId;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionOnADay;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Texts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheHistoryOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.WhenAnActApplies;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActPage;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActPages;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Applicability;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attributed;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attributions;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ComparedTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.DifferenceId;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Ends;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.TheChangesOfOneAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Versions;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.WhoMadeAChange;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Differ;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Content;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outline;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Tag;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Tagging;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.LocalDate;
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

  ActPageService(Acts acts, Lookups lookups, Texts texts, ComparedTexts compared, Content content) {
    this.acts = acts;
    this.lookups = lookups;
    this.texts = texts;
    this.compared = compared;
    this.content = content;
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
    var timeline = act.timeline(language);
    var included = timeline.map(each -> act.inclusions(language, texts.tags(preparation)));
    var ordered =
        included
            .map(each -> ActOverTime.amendingActsOf(act, language, each))
            .orElseGet(() -> ActOverTime.amendingActsOf(act, language));
    var selected =
        switch (selection) {
          case Selection.Adopted ignored -> act.id();
          case Selection.After(var amendment) -> amendment;
          case Selection.Last ignored -> ordered.isEmpty() ? act.id() : ordered.getLast();
        };
    var lines = new LinkedHashMap<ActIdentifier, ActPage.ActLine>();
    lines.put(act.id(), line(act, language, act.id(), selected));
    ordered.forEach(each -> lines.put(each, line(act, language, each, selected)));
    var selectedLine =
        Optional.ofNullable(lines.get(selected))
            .orElseGet(() -> line(act, language, selected, selected));
    var otherLine =
        comparedWith == null
            ? null
            : Optional.ofNullable(lines.get(comparedWith))
                .orElseGet(() -> line(act, language, comparedWith, selected));
    var corrigenda =
        Stream.concat(Stream.of(act.id()), ordered.stream())
            .flatMap(each -> ActOverTime.corrigendaOf(act, each, language).stream())
            .map(each -> reference(act, language, each))
            .toList();
    var languages =
        act.timeline().versions().stream()
            .flatMap(version -> version.languages().stream())
            .collect(Collectors.toUnmodifiableSet());
    var reading =
        included
            .map(each ->
                reading(
                    act,
                    new Versions(language, each.timeline(), preparation, each),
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

  private Reading reading(
      Act act,
      Versions versions,
      ActIdentifier selected,
      @Nullable ActIdentifier comparedWith,
      Map<ActIdentifier, ActPage.ActLine> lines) {
    var preparation = versions.preparation();
    if (preparation.preparing()) {
      return Reading.state(new ActPage.Preparing(preparation));
    }
    var pair = ActOverTime.textsOf(act, selected, versions.included());
    var other =
        Optional.ofNullable(comparedWith)
            .flatMap(each -> ActOverTime.textsOf(act, each, versions.included()));
    if (pair.isEmpty() || (comparedWith != null && other.isEmpty())) {
      return Reading.state(new ActPage.NoText());
    }
    var to = pair.get().later();
    var from =
        other.map(TheHistoryOfAnAct.AmendmentTexts::later).orElseGet(() -> pair.get().earlier());
    if (from != null && from.date().isAfter(to.date())) {
      throw new IllegalArgumentException("The text compared with must precede the selected text");
    }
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
          .map(outline -> new Reading(ready, List.of(), mark(outline, List.of())))
          .orElseGet(() -> Reading.state(new ActPage.Failed(preparation)));
    }
    var ends = new Ends(act, versions, from, to, null, null);
    return compared
        .attributed(ends, null)
        .map(comparison -> {
          var steps = new HashMap<Version, Map<DifferenceId, Attributed.Made>>();
          var changes =
              comparison.each().stream()
                  .map(each ->
                      change(
                          act,
                          versions.language(),
                          selected,
                          comparedWith != null,
                          each.difference(),
                          made(ends, each, steps),
                          lines))
                  .toList();
          return new Reading(ready, changes, mark(comparison.outline(), changes));
        })
        .orElseGet(() -> Reading.state(new ActPage.Failed(preparation)));
  }

  /**
   * Across several texts the attribution can name only the first text with a difference. Ask for
   * that step's attribution to retain the possible acts that it names.
   */
  private Attributed.Made made(
      Ends ends, Attributed change, Map<Version, Map<DifferenceId, Attributed.Made>> steps) {
    var made = change.made();
    if (made.appeared() == null || !made.attribution().unattributed()) {
      return made;
    }
    var first = made.appeared().version();
    var earlier = ends.timeline().predecessor(first).orElseThrow();
    if (earlier.equals(ends.earlier()) && first.equals(ends.later())) {
      return made;
    }
    var possible =
        steps
            .computeIfAbsent(first, ignored -> possibleInStep(ends, earlier, first))
            .get(DifferenceId.of(change.difference()));
    return possible == null ? made : possible;
  }

  private Map<DifferenceId, Attributed.Made> possibleInStep(
      Ends ends, Version earlier, Version first) {
    var step = new Ends(ends.act(), ends.versions(), earlier, first, null, null);
    return compared.attributed(step, null).stream()
        .map(Attributions.Compared::each)
        .flatMap(List::stream)
        .filter(each -> !each.made().attribution().candidates().isEmpty())
        .collect(Collectors.toMap(each -> DifferenceId.of(each.difference()), Attributed::made));
  }

  private record Reading(
      ActPage.Texts texts, List<ActPage.Change> changes, List<ActPage.Section> outline) {
    static Reading state(ActPage.Texts texts) {
      return new Reading(texts, List.of(), List.of());
    }
  }

  private static ActPage.ActLine line(
      Act act, Language language, ActIdentifier each, ActIdentifier selected) {
    var adopted = act.id().equals(each);
    var title =
        adopted
            ? act.title(language)
            : act.publication(each).flatMap(publication -> publication.title(language));
    var application = DatedAct.of(act, each).appliesFrom();
    var dates =
        switch (application) {
          case WhenAnActApplies.WholeAct.From(var date) -> List.of(date);
          case WhenAnActApplies.WholeAct.NotKnown(_, var known) -> known;
        };
    return new ActPage.ActLine(
        reference(act, language, each),
        title.orElse(null),
        adopted,
        application.from().map(ActDate::date).orElse(null),
        dates,
        act.dates().entryIntoForce(each).orElse(null),
        selected.equals(each));
  }

  private static ActPage.Reference reference(Act act, Language language, ActIdentifier each) {
    return new ActPage.Reference(each, act.cited(each), act.eurLex(each, language));
  }

  private static ActPage.Change change(
      Act act,
      Language language,
      ActIdentifier selected,
      boolean all,
      Difference difference,
      Attributed.Made made,
      Map<ActIdentifier, ActPage.ActLine> lines) {
    var attribution = made.attribution();
    var named = new LinkedHashMap<ActIdentifier, ActPage.ByAct>();
    for (var step : attribution.steps()) {
      for (var each : step.acts()) {
        named.put(each, byAct(act, language, each, step.modification(), made.applies(), lines));
      }
    }
    attribution
        .acts()
        .forEach(each ->
            named.computeIfAbsent(
                each,
                id ->
                    byAct(
                        act,
                        language,
                        id,
                        difference.modificationWithoutAnAct(),
                        made.applies(),
                        lines)));
    var possible =
        attribution.candidates().stream()
            .map(each ->
                byAct(
                    act,
                    language,
                    each,
                    difference.modificationWithoutAnAct(),
                    made.applies(),
                    lines))
            .toList();
    return new ActPage.Change(
        difference,
        List.copyOf(named.values()),
        possible,
        made.appeared(),
        all || TheChangesOfOneAct.thisActOrADifferentAct(selected, attribution));
  }

  private static ActPage.ByAct byAct(
      Act act,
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
    var day =
        applicability instanceof Applicability.Applies(_, Applying.From from, _, _, _)
            ? from.day()
            : null;
    var general =
        Optional.ofNullable(lines.get(each)).map(ActPage.ActLine::appliesFrom).orElse(null);
    return new ActPage.ByAct(
        reference(act, language, each),
        modification,
        applicability,
        Objects.equals(day, general) ? null : day);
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
                              var wording = Differ.wording(before, after, change.difference());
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
                    ProvisionOnADay.history(act, page.language(), later.version(), provision, tags),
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

  private static ActPage.History historyOf(
      Act act, Language language, ProvisionId provision, ProvisionHistory facts, List<Tag> tags) {
    return new ActPage.History(
        provision,
        facts.acts().stream().map(each -> historyEntry(act, language, each, facts, tags)).toList());
  }

  private static List<Tag> tagsOf(Tagging tags, ProvisionId provision) {
    return switch (provision) {
      case ProvisionId.Title ignored -> tags.title();
      case ProvisionId.Occurrence(var eId) -> tags.tagsOf(eId).tags();
      case ProvisionId.Deleted(var eId) -> tags.deletedOccurrences().getOrDefault(eId, List.of());
    };
  }

  private static ActPage.HistoryEntry historyEntry(
      Act act, Language language, ActIdentifier each, ProvisionHistory facts, List<Tag> tags) {
    var changes = facts.changes().stream().filter(change -> change.act().equals(each)).toList();
    var days = new LinkedHashSet<LocalDate>();
    changes.forEach(change -> days.addAll(ActDates.days(change)));
    var modifications = new LinkedHashSet<Modification>();
    tags.stream()
        .filter(tag -> tag.act().equals(each.celex()))
        .map(Tag::modification)
        .forEach(modifications::add);
    if (modifications.isEmpty()) {
      changes.stream()
          .map(Amendment::role)
          .map(WhoMadeAChange::modificationFromCellar)
          .forEach(modifications::add);
    }
    for (var deletion : facts.deletions()) {
      if (deletion.act().equals(each)) {
        modifications.add(Modification.DELETED);
        deletion.around().forEach(change -> days.addAll(ActDates.days(change)));
      }
    }
    return new ActPage.HistoryEntry(
        reference(act, language, each),
        List.copyOf(modifications),
        DatedAct.of(act, each).applying(days).orElse(null));
  }
}
