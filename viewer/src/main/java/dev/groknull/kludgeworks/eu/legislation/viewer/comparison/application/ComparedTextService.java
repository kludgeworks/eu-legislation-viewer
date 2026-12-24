// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.application;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActOverTime.AmendmentStart;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Acts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amended;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ChangeOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Eli;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Histories;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Laws;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Texts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheLawOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Timeline.TwoVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.AmendmentTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attribution;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attributions;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ComparedTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparisons;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Ends;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Versions;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.TheChangesOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.WhenItApplies;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.NeighboursOfAText;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Content;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Tagging;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * Gives what the fragments of a comparison and the API show. It gets what the rules need and that a
 * request does not have: the act, the preparation of its texts, the comparison and the texts. The
 * rules are the domain's: {@link TheChangesOfAnAct}, {@link Attribution} and {@link WhenItApplies}.
 */
@Service
public class ComparedTextService implements ComparedTexts {
  private final Acts acts;
  private final Texts texts;
  private final Comparisons comparisons;
  private final Attributions attributions;
  private final Content content;
  private final Laws laws;
  private final Histories histories;
  private final TheHistory history;
  private final TheLawOfAnAct law;
  private final WhenItApplies whenItApplies;
  private final TheChangesOfAnAct changes;
  private final NeighboursOfAText neighbours;

  public ComparedTextService(
      Acts acts,
      Texts texts,
      Comparisons comparisons,
      Attributions attributions,
      Content content,
      Laws laws,
      Histories histories,
      TheHistory history,
      TheLawOfAnAct law,
      WhenItApplies whenItApplies,
      TheChangesOfAnAct changes,
      NeighboursOfAText neighbours) {
    this.acts = acts;
    this.texts = texts;
    this.comparisons = comparisons;
    this.attributions = attributions;
    this.content = content;
    this.laws = laws;
    this.histories = histories;
    this.history = history;
    this.law = law;
    this.whenItApplies = whenItApplies;
    this.changes = changes;
    this.neighbours = neighbours;
  }

  @Override
  public Optional<Ends> ends(
      Eli eli, Language language, LocalDate from, LocalDate to, @Nullable String only) {
    return acts.find(eli)
        .flatMap(act -> {
          var preparation = texts.preparation(act, language);
          return ends(
              act, language, from, to, only, preparation, only == null ? null : resolver(act));
        });
  }

  @Override
  public Optional<Ends> ends(
      ActIdentifier celex, Language language, LocalDate from, LocalDate to, @Nullable String only) {
    return acts.find(celex).flatMap(act -> ends(act, language, from, to, only));
  }

  private Optional<Ends> ends(
      Act act, Language language, LocalDate from, LocalDate to, @Nullable String only) {
    var preparation = texts.preparation(act, language);
    return ends(act, language, from, to, only, preparation, null);
  }

  private Optional<Ends> ends(
      Act act,
      Language language,
      LocalDate from,
      LocalDate to,
      @Nullable String only,
      Preparation preparation,
      Ends.@Nullable ResolveAmendmentTexts resolve) {
    return changes.ends(
        act, language, from, to, only, preparation, texts.tags(preparation), resolve);
  }

  private Ends.ResolveAmendmentTexts resolver(Act act) {
    return (versions, selected, start, through) ->
        amendmentTexts(act, versions, selected, start, through);
  }

  @Override
  public Optional<TwoVersions> shownOn(
      ActIdentifier celex, Language language, LocalDate from, LocalDate to) {
    return acts.find(celex)
        .flatMap(act -> {
          var overTime = laws.of(act, language, texts.tags(texts.preparation(act, language)));
          var earlier = law.on(overTime, from).shown();
          var later = law.on(overTime, to).shown();
          return earlier == null || later == null
              ? Optional.empty()
              : Optional.of(new TwoVersions(earlier, later));
        });
  }

  @Override
  public List<ActIdentifier> amendingActs(Ends ends, LocalDate day) {
    return histories
        .compared(
            histories.overTime(ends.act(), ends.language()),
            ends.earlier(),
            ends.later(),
            null,
            day,
            texts.tags(ends.preparation()))
        .acts();
  }

  @Override
  public Ends prepared(Ends ends) {
    var act = ends.act();
    var language = ends.language();
    var preparation = texts.prepare(act, language);
    return ends(
            act,
            language,
            ends.from().date(),
            ends.to().date(),
            ends.only() == null ? null : ends.only().celex(),
            preparation,
            resolver(act))
        .orElse(ends);
  }

  /** Returns the two texts of the selected act through the last possible text. */
  private AmendmentTexts amendmentTexts(
      Act act, Versions versions, ActIdentifier selected, AmendmentStart start, Version through) {
    return changes.texts(
        start,
        AmendmentTexts.builtFrom(versions, start.first(), through),
        (from, to) ->
            attributions.of(act, versions, from, to, null).stream()
                .flatMap(comparison -> comparison.each().stream())
                .anyMatch(each -> each.made().attribution().acts().contains(selected)));
  }

  @Override
  public Optional<Attributions.Compared> attributed(Ends ends, @Nullable LocalDate day) {
    return attributions.of(
        ends.act(),
        ends.versions(),
        ends.earlier(),
        ends.later(),
        changes.dayOfTheLaw(ends.only(), day));
  }

  @Override
  public Optional<AtAPlace> at(Ends ends, List<String> eIds) {
    if (!(ends.texts() instanceof Ends.Built built)) {
      return Optional.empty();
    }
    var comparison = comparisons.between(built.before(), built.after());
    if (comparison.isEmpty()) {
      return Optional.empty();
    }
    return changes.at(
        comparison.orElseThrow().differences(),
        eIds,
        ends.only(),
        () -> attributed(ends, null).map(Attributions.Compared::each));
  }

  @Override
  public Optional<Amended> amended(Ends ends) {
    if (!(ends.texts() instanceof Ends.Built built)) {
      return Optional.empty();
    }
    return Optional.of(
        history.amended(
            ends.act(),
            built.earlier(),
            built.later(),
            tags(built.before()),
            tags(built.after()),
            ends.language()));
  }

  @Override
  public Optional<List<Unchanged>> unchanged(Ends ends, Collection<String> eIds) {
    return later(ends).map(later -> unchanged(ends, later, List.copyOf(eIds)));
  }

  @Override
  public Optional<Fold> unchanged(Ends ends, String first, String last) {
    return later(ends)
        .map(later -> {
          var eIds = new ArrayList<String>();
          for (var occurrence : later.text().occurrences(first, last)) {
            eIds.add(Objects.requireNonNull(occurrence.attribute("eId")));
          }
          return new Fold(unchanged(ends, later, eIds), eIds.size());
        });
  }

  private List<Unchanged> unchanged(Ends ends, Later later, List<String> eIds) {
    var found = neighbours.of(later.text(), later.tags(), Set.copyOf(eIds));
    var asks = new HashSet<ChangeOfAnAct>();
    found
        .values()
        .forEach(each -> asks.addAll(whenItApplies.asksOfTheLastChange(ends.act(), each.tags())));
    var applying = laws.applying(ends.act(), asks);
    var unchanged = new ArrayList<Unchanged>();
    for (var eId : eIds) {
      var neighbour = found.get(eId);
      if (neighbour != null) {
        unchanged.add(
            new Unchanged(
                eId,
                neighbour.occurrence(),
                whenItApplies.lastChange(
                    ends.act(), ends.included(), ends.to(), neighbour.tags(), applying)));
      }
    }
    return unchanged;
  }

  /** The later text of a comparison and its tags, from the store. */
  private record Later(Element text, Tagging tags) {}

  /** Returns the later text of the comparison and its tags, if it is built and stored. */
  private Optional<Later> later(Ends ends) {
    if (!(ends.preparation().texts().get(ends.to()) instanceof Text.Ready ready)) {
      return Optional.empty();
    }
    var id = ready.text();
    return content.read(id).flatMap(text -> content.tags(id).map(tags -> new Later(text, tags)));
  }

  /** Returns the tags of the stored text {@code text}, from its outline and its tags. */
  private TextTags tags(TextId text) {
    return content.outlined(text).map(TextTags::of).orElseGet(TextTags::empty);
  }
}
