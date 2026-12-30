// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application;

import static java.util.Objects.requireNonNullElse;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActOverTime;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActsBetween;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amended;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.AmendingHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CataloguedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CitedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ComparedDays;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Eli;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Histories;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.History;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.HistoryLink;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Inclusions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Laws;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Lookups;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionId;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionOnADay;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Texts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Timeline;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Today;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.VersionsCompared;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.Citations;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * Gives the history of an act. It gets what the rules need and that a request does not have: the
 * act, today, and the texts that are built. It decides nothing about the law: {@link TheHistory}
 * applies the rules.
 */
@Service
public class HistoryService implements Histories {
  private final Lookups lookups;
  private final Texts texts;
  private final Laws laws;
  private final Today today;
  private final TheHistory theHistory;
  private final TheVersions versions;
  private final Citations citations;

  public HistoryService(
      Lookups lookups,
      Texts texts,
      Laws laws,
      Today today,
      TheHistory theHistory,
      TheVersions versions,
      Citations citations) {
    this.lookups = lookups;
    this.texts = texts;
    this.laws = laws;
    this.today = today;
    this.theHistory = theHistory;
    this.versions = versions;
    this.citations = citations;
  }

  @Override
  public History of(
      Eli eli,
      Language language,
      @Nullable LocalDate on,
      @Nullable LocalDate from,
      @Nullable LocalDate to) {
    return history(CataloguedActs.act(lookups, eli), language, on, from, to);
  }

  @Override
  public History of(ActIdentifier id, Language language, LocalDate day) {
    return overTime(id, language).on(day, today());
  }

  @Override
  public History between(ActIdentifier id, Language language, LocalDate from, LocalDate to) {
    return history(CataloguedActs.act(lookups, id), language, to, from, to);
  }

  private History history(
      Act act,
      Language language,
      @Nullable LocalDate on,
      @Nullable LocalDate from,
      @Nullable LocalDate to) {
    var today = today();
    var days = Days.asked(on, from, to, today);
    var history = theHistory.of(act, language).on(days.day(), today);
    return Optional.ofNullable(days.first())
        .map(first ->
            theHistory.between(history, first, laws.of(act, language, built(act, language))))
        .orElse(history);
  }

  @Override
  public ActOverTime overTime(ActIdentifier id, Language language) {
    return overTime(CataloguedActs.act(lookups, id), language);
  }

  @Override
  public ActOverTime overTime(Act act, Language language) {
    return theHistory.of(act, language);
  }

  @Override
  public Optional<ProvisionOnADay> provision(
      Act act, Language language, LocalDate day, ProvisionId provision) {
    var texts = built(act, language);
    return laws.versionOn(act, day, language)
        .flatMap(reading ->
            Optional.ofNullable(texts.get(reading))
                .filter(text -> text.has(provision))
                .map(text ->
                    theHistory.provisionOn(
                        overTime(act, language), reading, provision, texts, day)));
  }

  @Override
  public Optional<ProvisionOnADay> provision(
      ActIdentifier id, Language language, LocalDate day, ProvisionId provision) {
    return provision(CataloguedActs.act(lookups, id), language, day, provision);
  }

  @Override
  public List<ProvisionId> provisionsWithALink(
      ActOverTime overTime, Version reading, Map<Version, TextTags> texts) {
    return theHistory.withALink(overTime.act(), overTime.language(), reading, texts);
  }

  @Override
  public ComparedDays compared(
      ActOverTime overTime,
      Version from,
      Version to,
      @Nullable String occurrence,
      LocalDate laterDay,
      Map<Version, TextTags> texts) {
    return theHistory.comparedDays(overTime, from, to, occurrence, laterDay, texts);
  }

  @Override
  public Optional<AmendingHistory> amending(
      Eli eli, ActIdentifier amending, Language language, @Nullable LocalDate on) {
    return amending(CataloguedActs.act(lookups, eli), amending, language, on);
  }

  @Override
  public Optional<AmendingHistory> amending(
      ActIdentifier id, ActIdentifier amending, Language language, LocalDate day) {
    return amending(CataloguedActs.act(lookups, id), amending, language, day);
  }

  private Optional<AmendingHistory> amending(
      Act act, ActIdentifier amending, Language language, @Nullable LocalDate on) {
    var today = today();
    return Optional.of(amending)
        .filter(theHistory.amendingActsOf(act, language)::contains)
        .map(each ->
            theHistory.amendingHistory(
                act, each, language, requireNonNullElse(on, today), today, built(act, language)));
  }

  @Override
  public Amended amended(
      Act act, Version from, Version to, TextTags earlier, TextTags later, Language language) {
    return theHistory.amended(act, from, to, earlier, later, language);
  }

  @Override
  public CitedActs cited(Act act, Language language, Collection<ActIdentifier> more) {
    return citations.of(act, language, more);
  }

  @Override
  public Optional<VersionsCompared> versions(
      Act act,
      Language language,
      LocalDate from,
      LocalDate to,
      @Nullable String only,
      Map<Version, TextTags> texts) {
    return theHistory.versionsCompared(act, language, from, to, only, texts);
  }

  @Override
  public ActsBetween actsBetween(Inclusions included, Collection<Timeline.TwoVersions> pairs) {
    return versions.between(included, pairs);
  }

  @Override
  public List<ActIdentifier> amendingActs(Act act, Language language) {
    return theHistory.amendingActsOf(act, language);
  }

  @Override
  public List<ActIdentifier> corrigenda(Act act, ActIdentifier corrected, Language language) {
    return theHistory.corrigendaOf(act, corrected, language);
  }

  @Override
  public Optional<ActOverTime.AmendmentStart> firstText(
      ActIdentifier amending, Inclusions included, List<Version> versions) {
    return theHistory.firstTextOf(amending, included, versions);
  }

  @Override
  public ActIdentifier lastAmendingAct(Act act, Language language, Map<Version, TextTags> texts) {
    return theHistory.lastAmendingAct(act, language, texts);
  }

  @Override
  public Optional<ActOverTime.AmendmentStart> textAfter(
      Act act, ActIdentifier selected, Inclusions included) {
    return theHistory.textAfter(act, selected, included);
  }

  @Override
  public ProvisionHistory provisionHistory(
      Act act,
      Language language,
      Version reading,
      ProvisionId provision,
      Map<Version, TextTags> texts) {
    return theHistory.history(act, language, reading, provision, texts);
  }

  @Override
  public HistoryLink historyLink(
      Act act,
      Language language,
      Version reading,
      ProvisionId provision,
      Map<Version, TextTags> texts) {
    return theHistory.link(act, language, reading, provision, texts);
  }

  @Override
  public Inclusions inclusions(Act act, Language language, Map<Version, TextTags> texts) {
    return versions.inclusions(act, language, texts);
  }

  @Override
  public Optional<Applying> applying(Act act, ActIdentifier each, Set<LocalDate> placeDays) {
    return theHistory.applying(act, each, placeDays);
  }

  @Override
  public Optional<Applying> applying(Act act, ActIdentifier each, ProvisionHistory history) {
    return theHistory.applying(act, each, history);
  }

  @Override
  public WholeActDates wholeActDates(Act act, ActIdentifier each) {
    return theHistory.wholeActDates(act, each);
  }

  private LocalDate today() {
    return today.today();
  }

  /** Returns the tags of the texts of {@code act} in {@code language} that are built. */
  private Map<Version, TextTags> built(Act act, Language language) {
    return texts.tags(texts.preparation(act, language));
  }

  /**
   * The days that a reader asks the history for.
   *
   * @param first the first of two days. Null for one day.
   * @param day the day. With two days, it is the second day.
   */
  private record Days(@Nullable LocalDate first, LocalDate day) {

    /**
     * Returns the days that the reader asks for: the two days {@code from} and {@code to}, in their
     * order, if the reader gives the two and they are not the same. Else the day {@code on}, or
     * {@code today} if the reader gives no day.
     */
    static Days asked(
        @Nullable LocalDate on, @Nullable LocalDate from, @Nullable LocalDate to, LocalDate today) {
      if (from == null || to == null || from.equals(to)) {
        return new Days(null, requireNonNullElse(on, today));
      }
      return from.isBefore(to) ? new Days(from, to) : new Days(to, from);
    }
  }
}
