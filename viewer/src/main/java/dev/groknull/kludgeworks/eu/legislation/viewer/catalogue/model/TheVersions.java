// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActsBetween;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Inclusions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Timeline;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Timeline.TwoVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheDaysOfAnAct.DayOfProvisionalApplication;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheDaysOfAnAct.EarliestEntryIntoForce;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheTextAndTheLawOnADay.TheTextOfADayIsAVersion;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheVersionsOfAnAct.NoOtherLanguageReplacesIt;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheVersionsOfAnAct.TodayIsTheDayInBrussels;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.WhatAComparisonCovers.AComparisonIsOfTwoVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.WhatAComparisonCovers.OneActBetweenTheVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.WhatAComparisonCovers.OneVersionADayInEachLanguage;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.WhatAComparisonCovers.TheActsAVersionIncludes;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.WhatAComparisonCovers.TheActsBetweenTwoVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SequencedSet;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.plugin.core.PluginRegistry;
import org.springframework.stereotype.Service;

/**
 * Asks the rules of the versions of an act: its original text, the version of a day, the versions
 * in a language, the two versions of a comparison, the acts that each version includes, the acts
 * between two versions and today. It finds the facts that the rules read and gives each answer to
 * the facts of the next rule. It decides nothing about the law.
 */
@Service
public class TheVersions {

  private final DateForAPart dateForAPart;
  private final EarliestEntryIntoForce entryIntoForce;
  private final DayOfProvisionalApplication provisional;
  private final PluginRegistry<TheOriginalTextOfAnAct, TheOriginalTextOfAnAct.Facts> original;
  private final TheTextOfADayIsAVersion ofADay;
  private final OneVersionADayInEachLanguage oneADay;
  private final NoOtherLanguageReplacesIt inALanguage;
  private final AComparisonIsOfTwoVersions twoVersions;
  private final TheActsAVersionIncludes includes;
  private final TheActsBetweenTwoVersions between;
  private final OneActBetweenTheVersions oneBetween;
  private final TodayIsTheDayInBrussels today;

  TheVersions(
      DateForAPart dateForAPart,
      EarliestEntryIntoForce entryIntoForce,
      DayOfProvisionalApplication provisional,
      List<TheOriginalTextOfAnAct> original,
      TheTextOfADayIsAVersion ofADay,
      OneVersionADayInEachLanguage oneADay,
      NoOtherLanguageReplacesIt inALanguage,
      AComparisonIsOfTwoVersions twoVersions,
      TheActsAVersionIncludes includes,
      TheActsBetweenTwoVersions between,
      OneActBetweenTheVersions oneBetween,
      TodayIsTheDayInBrussels today) {
    this.dateForAPart = dateForAPart;
    this.entryIntoForce = entryIntoForce;
    this.provisional = provisional;
    this.original = PluginRegistry.of(original);
    this.ofADay = ofADay;
    this.oneADay = oneADay;
    this.inALanguage = inALanguage;
    this.twoVersions = twoVersions;
    this.includes = includes;
    this.between = between;
    this.oneBetween = oneBetween;
    this.today = today;
  }

  /**
   * Returns the original text of an act as a version, or empty if the act has none. It asks the
   * entry into force and the day of provisional application of the act on its own.
   *
   * @param id the act
   * @param dates the dates of the act
   * @param listed the days that Cellar lists as the entry into force of the act, with no
   *     placeholder
   * @param dateOfDocument the date of the document. Null if Cellar does not give it.
   * @param consolidations the consolidated versions of the act, in the order of their dates
   * @param texts the Formex of the act as published, by language
   */
  public Optional<Version> originalText(
      ActIdentifier id,
      List<ActDate> dates,
      List<LocalDate> listed,
      @Nullable LocalDate dateOfDocument,
      List<Version> consolidations,
      Map<Language, Version.Formex> texts) {
    var provisionallyFrom =
        provisional
            .answer(
                new DayOfProvisionalApplication.Facts(
                    dates, dateForAPart.answer(dates), null, true))
            .map(ActDate::date)
            .orElse(null);
    var facts =
        new TheOriginalTextOfAnAct.Facts(
            id,
            entryIntoForce.answer(dates).orElse(null),
            listed,
            provisionallyFrom,
            dateOfDocument,
            consolidations,
            texts);
    return original.getRequiredPluginFor(facts).answer(facts);
  }

  /**
   * Returns the versions of {@code timeline} that apply on {@code day}, in any language. That is
   * one version, or the original text and a consolidation that share the day, in different
   * languages. Returns none before the first version applies.
   */
  public List<Version> allApplicableOn(Timeline timeline, LocalDate day) {
    return ofADay.answer(new TheTextOfADayIsAVersion.Facts(timeline.byDate(), day));
  }

  /**
   * Returns the version of {@code timeline} that applies on {@code day}, or empty before the first
   * applies.
   *
   * @throws IllegalStateException if the timeline mixes versions of different languages on a shared
   *     day; use {@link #applicableOn(Timeline, LocalDate, Language)} or {@link #in}
   */
  public Optional<Version> applicableOn(Timeline timeline, LocalDate day) {
    timeline.requireOneVersionADay();
    return allApplicableOn(timeline, day).stream().findFirst();
  }

  /**
   * Returns the version of {@code timeline} that applies on {@code day} for a reader in {@code
   * language}, or empty before the first version applies. The version applies on {@code day} across
   * the act, but may lack {@code language}.
   */
  public Optional<Version> applicableOn(Timeline timeline, LocalDate day, Language language) {
    return Optional.of(allApplicableOn(timeline, day))
        .filter(ofTheDay -> !ofTheDay.isEmpty())
        .map(
            ofTheDay -> oneADay.answer(new OneVersionADayInEachLanguage.Facts(ofTheDay, language)));
  }

  /**
   * Returns the version of {@code timeline} after the version that applies on {@code day}, if it
   * starts after {@code day}. Empty if no version applies on {@code day}, or if no version comes
   * after it.
   */
  public Optional<Version> nextAfter(Timeline timeline, LocalDate day) {
    return applicableOn(timeline, day)
        .flatMap(timeline::successor)
        .filter(next -> next.date().isAfter(day));
  }

  /**
   * Returns the languages that the versions of {@code timeline} that apply on {@code day} have.
   * Returns none before the first version applies.
   */
  public Set<Language> languagesOn(Timeline timeline, LocalDate day) {
    var languages = EnumSet.noneOf(Language.class);
    allApplicableOn(timeline, day).forEach(each -> languages.addAll(each.languages()));
    return languages;
  }

  /**
   * Returns the version of {@code timeline} that starts on {@code day} in {@code language}, or
   * empty if no version does. The version starts on {@code day} across the act, but may lack {@code
   * language}.
   */
  public Optional<Version> startingOn(Timeline timeline, LocalDate day, Language language) {
    return Optional.ofNullable(timeline.byDate().get(day))
        .filter(ofTheDay -> !ofTheDay.isEmpty())
        .map(
            ofTheDay -> oneADay.answer(new OneVersionADayInEachLanguage.Facts(ofTheDay, language)));
  }

  /**
   * Returns the versions of {@code timeline} in {@code language}, as a timeline of their own, or
   * empty if no version is in the language. A reader of that language moves through this timeline:
   * a version without the language is passed over.
   */
  public Optional<Timeline> in(Timeline timeline, Language language) {
    var inLanguage =
        inALanguage.answer(new NoOtherLanguageReplacesIt.Facts(timeline.versions(), language));
    return inLanguage.isEmpty() ? Optional.empty() : Optional.of(new Timeline(inLanguage));
  }

  /** Returns the timeline of {@code act} in {@code language} ({@link #in(Timeline, Language)}). */
  public Optional<Timeline> in(Act act, Language language) {
    return in(act.timeline(), language);
  }

  /** Returns the versions of {@code act} in {@code language}, the oldest first, or none. */
  public List<Version> versions(Act act, Language language) {
    return in(act, language).map(Timeline::versions).orElseGet(List::of);
  }

  /**
   * Returns the acts that {@code version} of {@code act} and the versions before it include ({@link
   * #inclusions}), in the order of the versions. The versions are those in {@code language} if
   * {@code version} is one of them, else all the versions of the act, by Cellar's lists only.
   *
   * @param texts the tags of the texts in {@code language} that are built, by version
   */
  public SequencedSet<ActIdentifier> includedUpTo(
      Act act, Language language, Version version, Map<Version, TextTags> texts) {
    var included =
        in(act, language)
            .filter(timeline -> timeline.versions().contains(version))
            .map(timeline -> inclusions(timeline, texts))
            .orElseGet(() -> Inclusions.listed(act.timeline()));
    var acts = new LinkedHashSet<ActIdentifier>();
    included.timeline().versions().stream()
        .filter(each -> !each.date().isAfter(version.date()))
        .forEach(each -> acts.addAll(included.of(each)));
    return acts;
  }

  /**
   * Returns the versions of {@code timeline} that start on {@code from} and on {@code to}: the two
   * versions of a comparison at its canonical address. Returns empty if a day is not the first day
   * of a version, or if {@code from} is after {@code to}.
   */
  public Optional<TwoVersions> versionsStartingOn(Timeline timeline, LocalDate from, LocalDate to) {
    return twoVersions.answer(
        new AComparisonIsOfTwoVersions.Facts(
            from,
            to,
            timeline.startingOn(from).orElse(null),
            timeline.startingOn(to).orElse(null)));
  }

  /**
   * Returns what the versions of {@code timeline} include, with {@code texts}, the tags of the
   * texts that are built, by version.
   */
  public Inclusions inclusions(Timeline timeline, Map<Version, TextTags> texts) {
    return new Inclusions(
        timeline, includes.answer(new TheActsAVersionIncludes.Facts(timeline.versions(), texts)));
  }

  /**
   * Returns what the versions of {@code act} in {@code language} include: Cellar's lists, and the
   * acts that their texts tag first. {@code texts} are the tags of the texts in {@code language}
   * that are built.
   *
   * @throws IllegalArgumentException if no version of the act is in {@code language}
   */
  public Inclusions inclusions(Act act, Language language, Map<Version, TextTags> texts) {
    return inclusions(
        in(act, language)
            .orElseThrow(() ->
                new IllegalArgumentException("No version of " + act.id() + " is in " + language)),
        texts);
  }

  /**
   * Returns the acts that the versions after {@code from}, up to and including {@code to}, include,
   * in the order of the versions. The acts include their corrigenda.
   */
  public SequencedSet<ActIdentifier> between(Inclusions included, Version from, Version to) {
    return between.answer(
        new TheActsBetweenTwoVersions.Facts(included.timeline().versions(), included, from, to));
  }

  /**
   * Returns the acts between the two versions of each pair of {@code pairs} ({@link
   * #between(Inclusions, Version, Version)}).
   */
  public ActsBetween between(Inclusions included, Collection<TwoVersions> pairs) {
    var acts = new HashMap<TwoVersions, SequencedSet<ActIdentifier>>();
    pairs.forEach(pair -> acts.put(pair, between(included, pair.from(), pair.to())));
    return new ActsBetween(acts);
  }

  /**
   * Returns the act {@code celex} if it is between {@code from} and {@code to}, or empty if it is
   * not.
   */
  public Optional<ActIdentifier> oneBetween(
      Inclusions included, Version from, Version to, String celex) {
    return oneBetween.answer(
        new OneActBetweenTheVersions.Facts(between(included, from, to), celex));
  }

  /** Returns today, from the instant {@code now} of the clock. */
  public LocalDate today(Instant now) {
    return today.answer(now);
  }
}
