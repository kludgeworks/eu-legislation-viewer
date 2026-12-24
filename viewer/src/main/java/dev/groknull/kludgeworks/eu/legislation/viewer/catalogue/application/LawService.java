// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ChangeOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ChangesNotApplyingYet;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.DeferredApplication;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Divergence;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.LawOnADay;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.LawOverTime;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Laws;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Texts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheLaw;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheLaw.Deferred;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheLaw.Diverged;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.WhenChangesApply;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.DatesOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheLawOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * Gives the text and the law of an act over time, and keeps what it worked out. It decides nothing
 * about the law: {@link TheLawOfAnAct} asks the rules.
 */
@Service
public class LawService implements Laws {

  /**
   * The occurrences in all the texts that {@link #known} keeps, at most. Each is an eId of some
   * tens of characters, so the keys keep about 50 MB at most.
   */
  private static final long OCCURRENCES_KEPT = 500_000;

  private final Texts texts;
  private final DatesOfAnAct dates;
  private final TheLawOfAnAct law;
  private final TheVersions versions;

  public LawService(Texts texts, DatesOfAnAct dates, TheLawOfAnAct law, TheVersions versions) {
    this.texts = texts;
    this.dates = dates;
    this.law = law;
    this.versions = versions;
  }

  /**
   * What was worked out, by what it was worked out from. A page asks two to four times for one
   * request, and each request again: to find the divergences is the most work of a page. The key is
   * the act and the texts themselves, so a change to either works it out again.
   */
  private final Cache<Key, LawOverTime> known =
      Caffeine.newBuilder()
          .maximumWeight(OCCURRENCES_KEPT)
          .weigher((Key key, LawOverTime found) -> key.occurrences())
          .expireAfterAccess(Duration.ofHours(1))
          .build();

  @Override
  public LawOverTime of(Act act, Language language, Map<Version, TextTags> texts) {
    return known.get(
        new Key(act, language, Map.copyOf(texts)),
        key -> law.of(key.act(), key.language(), key.texts()));
  }

  @Override
  public Optional<Version> versionOn(Act act, LocalDate day, Language language) {
    return versions.applicableOn(act.timeline(), day, language);
  }

  @Override
  public Optional<TheLaw> on(Act act, LocalDate day) {
    var timeline = act.timeline();
    var applying = versions.allApplicableOn(timeline, day);
    if (applying.isEmpty()) {
      return Optional.empty();
    }
    var until = timeline.nextStartAfter(day).orElse(null);
    var deferred = deferredApplication(act, applying, day);
    var divergences = divergences(act, applying, day);
    return Optional.of(
        new TheLaw(
            act,
            day,
            applying,
            until,
            deferred,
            divergences,
            dates.provisionallyOn(dates.of(act, act.id()), act, day).orElse(null)));
  }

  @Override
  public LawOnADay onADay(LawOverTime law, LocalDate day) {
    return this.law.on(law, day);
  }

  @Override
  public ChangesNotApplyingYet notApplyingYet(
      LawOverTime law, Version version, LocalDate day, Collection<String> eIds) {
    return this.law.notApplyingYet(law, version, day, eIds);
  }

  @Override
  public WhenChangesApply applying(Act act, Set<ChangeOfAnAct> changes) {
    return dates.applying(act.dates(), changes);
  }

  private @Nullable Deferred deferredApplication(Act act, List<Version> applying, LocalDate date) {
    var languages = new LinkedHashMap<DeferredApplication, List<Language>>();
    applying.stream()
        .flatMap(version -> version.languages().stream())
        .distinct()
        .sorted()
        .forEach(language ->
            Optional.ofNullable(law.on(of(act, language, built(act, language)), date))
                .map(LawOnADay::deferredApplication)
                .ifPresent(each ->
                    languages.computeIfAbsent(each, key -> new ArrayList<>()).add(language)));
    // An act's deferred application applies to the entire act across all official languages.
    // The languages grouped here are those that currently have a text for this version.
    if (languages.size() > 1) {
      throw new IllegalStateException(
          "Act "
              + act.id()
              + " has different deferred applications across languages on "
              + date
              + ": "
              + languages.keySet());
    }
    return languages.entrySet().stream()
        .findFirst()
        .map(each -> new Deferred(each.getKey(), each.getValue()))
        .orElse(null);
  }

  private List<Diverged> divergences(Act act, List<Version> applying, LocalDate date) {
    var languages = new LinkedHashMap<Divergence, List<Language>>();
    applying.stream()
        .flatMap(version -> version.languages().stream())
        .distinct()
        .sorted()
        .forEach(language ->
            law.on(of(act, language, built(act, language)), date)
                .divergences()
                .forEach(each ->
                    languages.computeIfAbsent(each, key -> new ArrayList<>()).add(language)));
    return languages.entrySet().stream()
        .map(each -> new Diverged(each.getKey(), each.getValue()))
        .toList();
  }

  private Map<Version, TextTags> built(Act act, Language language) {
    return texts.tags(texts.preparation(act, language));
  }

  /**
   * What the answer is worked out from.
   *
   * @param occurrences the number of occurrences in the texts, which tells how much memory the key
   *     keeps
   */
  private record Key(Act act, Language language, Map<Version, TextTags> texts, int occurrences) {

    Key(Act act, Language language, Map<Version, TextTags> texts) {
      this(
          act, language, texts, texts.values().stream().mapToInt(text -> text.eIds().size()).sum());
    }
  }
}
