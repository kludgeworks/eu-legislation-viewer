// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ChangesNotApplyingYet;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Divergence;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.LawOnADay;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.LawOverTime;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.LegalState;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Location;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextOccurrences;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheTextAComparisonShows.ChangesThatDoNotApplyYet;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheTextAComparisonShows.TheTextForADay;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheTextAndTheLawOnADay.APlaceDateTheActCanApplyFrom;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheTextAndTheLawOnADay.ActDivergenceRule;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheTextAndTheLawOnADay.DeferredApplicationOfTheAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheTextAndTheLawOnADay.Differs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheTextAndTheLawOnADay.PlaceDivergenceRule;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheTextAndTheLawOnADay.PlacesWithTheSameAnswerAreOneDivergence;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheTextAndTheLawOnADay.TheActsThatCanMakeADivergence;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheTextAndTheLawOnADay.TheActsThatMadeATextInTheLanguage;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheTextAndTheLawOnADay.TheDeferredApplicationOfADay;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheTextAndTheLawOnADay.WhereTheTextOfADayIsNotTheLaw;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.plugin.core.PluginRegistry;
import org.springframework.stereotype.Service;

/**
 * Asks the rules of the features "The text and the law on a day" and "The text a comparison shows"
 * about one act: where the text of its versions is not the law, and when, and which text a reader
 * gets on a day. It finds the facts that the rules read and gives each answer to the facts of the
 * next rule. It decides nothing about the law.
 */
@Service
public class TheLawOfAnAct {

  private final DeferredApplicationOfTheAct deferred;
  private final TheActsThatCanMakeADivergence canDiffer;
  private final PluginRegistry<TheVersionDateOfAChange, TheVersionDateOfAChange.Facts> versionDate;
  private final APlaceDateTheActCanApplyFrom placeDate;
  private final PluginRegistry<PlaceDivergenceRule, PlaceDivergenceRule.Facts> placeDivergence;
  private final PluginRegistry<ActDivergenceRule, ActDivergenceRule.Facts> actDivergence;
  private final PlacesWithTheSameAnswerAreOneDivergence oneDivergence;
  private final TheDeferredApplicationOfADay deferredOnADay;
  private final WhereTheTextOfADayIsNotTheLaw notTheLaw;
  private final TheActsThatMadeATextInTheLanguage madeBy;
  private final TheTextForADay shown;
  private final ChangesThatDoNotApplyYet notApplyingYet;
  private final DatesOfAnAct dates;
  private final PlacesOfAText places;
  private final TheVersions versions;

  TheLawOfAnAct(
      DeferredApplicationOfTheAct deferred,
      TheActsThatCanMakeADivergence canDiffer,
      List<TheVersionDateOfAChange> versionDate,
      APlaceDateTheActCanApplyFrom placeDate,
      List<PlaceDivergenceRule> placeDivergence,
      List<ActDivergenceRule> actDivergence,
      PlacesWithTheSameAnswerAreOneDivergence oneDivergence,
      TheDeferredApplicationOfADay deferredOnADay,
      WhereTheTextOfADayIsNotTheLaw notTheLaw,
      TheActsThatMadeATextInTheLanguage madeBy,
      TheTextForADay shown,
      ChangesThatDoNotApplyYet notApplyingYet,
      DatesOfAnAct dates,
      PlacesOfAText places,
      TheVersions versions) {
    this.deferred = deferred;
    this.canDiffer = canDiffer;
    this.versionDate = PluginRegistry.of(versionDate);
    this.placeDate = placeDate;
    this.placeDivergence = PluginRegistry.of(placeDivergence);
    this.actDivergence = PluginRegistry.of(actDivergence);
    this.oneDivergence = oneDivergence;
    this.deferredOnADay = deferredOnADay;
    this.notTheLaw = notTheLaw;
    this.madeBy = madeBy;
    this.shown = shown;
    this.notApplyingYet = notApplyingYet;
    this.dates = dates;
    this.places = places;
    this.versions = versions;
  }

  /**
   * Returns the text and the law of {@code act} over time, in {@code language}. It asks the rules
   * one time. A day is then a lookup, {@link #on}.
   *
   * @param texts the tags of the texts in {@code language} that are built, by version. They tell
   *     which version first includes each provision.
   */
  public LawOverTime of(Act act, Language language, Map<Version, TextTags> texts) {
    var versions = this.versions.versions(act, language);
    var itself =
        deferred.answer(
            new DeferredApplicationOfTheAct.Facts(
                versions.stream().findFirst().map(Version::date).orElse(null),
                act.dates().entryIntoForce(act.id()).orElse(null),
                dates.of(act, act.id()).appliesFrom()));
    var found = new ArrayList<Divergence>();
    if (!versions.isEmpty()) {
      var built = new BuiltTexts(act, language, versions, texts);
      canDiffer
          .answer(new TheActsThatCanMakeADivergence.Facts(act, versions, language))
          .forEach(each -> found.addAll(divergences(built, each)));
      found.sort(Comparator.comparing(Divergence::from));
    }
    return new LawOverTime(act, language, texts, found, itself.orElse(null));
  }

  /**
   * Returns the text and the law of the act of {@code law} on {@code day}: the version that the
   * reader gets, the acts that made its text, the version whose text a comparison shows, and where
   * the text is not the law.
   */
  public LawOnADay on(LawOverTime law, LocalDate day) {
    var act = law.act();
    var language = law.language();
    var version = versions.applicableOn(act.timeline(), day, language);
    var state = dates.state(dates.of(act, act.id()), act).on(day);
    var notTheLawOnTheDay =
        notTheLaw.answer(
            new WhereTheTextOfADayIsNotTheLaw.Facts(
                deferredOnADay
                    .answer(new TheDeferredApplicationOfADay.Facts(law.deferred(), day, state))
                    .orElse(null),
                law.divergences(),
                day));
    return new LawOnADay(
        day,
        version.orElse(null),
        version
            .map(each ->
                madeBy.answer(new TheActsThatMadeATextInTheLanguage.Facts(act, each, language)))
            .orElseGet(List::of),
        shown
            .answer(
                new TheTextForADay.Facts(
                    versions
                        .in(act, language)
                        .flatMap(each -> versions.applicableOn(each, day))
                        .orElse(null),
                    notTheLawOnTheDay.divergences()))
            .orElse(null),
        notTheLawOnTheDay,
        state instanceof LegalState.AppliesProvisionally provisional ? provisional : null);
  }

  /**
   * Returns the occurrences of the text of {@code version} that have a change that does not apply
   * on {@code day} yet: each with the act of a prospective amendment of the day that changes it
   * ({@link PlacesOfAText#occurrences}). Empty if the text of {@code version} is not built.
   */
  public Prospective changesThatDoNotApplyYet(LawOverTime law, Version version, LocalDate day) {
    var byOccurrence = new HashMap<String, ActIdentifier>();
    var text = law.texts().get(version);
    if (text != null) {
      for (var divergence : on(law, day).divergences()) {
        if (divergence.kind() == Divergence.Kind.PROSPECTIVE) {
          places
              .occurrences(divergence, text.eIds())
              .forEach(occurrence -> byOccurrence.put(occurrence.eId(), divergence.act()));
        }
      }
    }
    return new Prospective(day, byOccurrence);
  }

  /**
   * Returns the act of each change at an occurrence of {@code eIds} in the text of {@code version}
   * that does not apply on {@code day} yet ({@link #changesThatDoNotApplyYet}, then {@link
   * ChangesThatDoNotApplyYet} for each eId).
   */
  public ChangesNotApplyingYet notApplyingYet(
      LawOverTime law, Version version, LocalDate day, Collection<String> eIds) {
    var prospective = changesThatDoNotApplyYet(law, version, day);
    var acts = new HashMap<String, ActIdentifier>();
    for (var eId : eIds) {
      notApplyingYet
          .answer(new ChangesThatDoNotApplyYet.Facts(eId, prospective.byOccurrence()))
          .ifPresent(act -> acts.put(eId, act));
    }
    return new ChangesNotApplyingYet(day, Set.copyOf(eIds), acts);
  }

  /**
   * Returns the version date of {@code change}: a change that an amending act makes to {@code act}
   * ({@link TheVersionDateOfAChange}).
   *
   * @param texts the tags of the texts in {@code language} that are built, by version
   * @return the version date. It has no version if no version includes the amending act. Empty if
   *     the texts that are built do not tell it.
   */
  public Optional<VersionDate> versionDateOf(
      Act act, Language language, Map<Version, TextTags> texts, Amendment change) {
    return versionDate(
        new BuiltTexts(act, language, versions.versions(act, language), texts), change);
  }

  /** Returns the divergences that {@code amending} makes. */
  private List<Divergence> divergences(BuiltTexts texts, ActIdentifier amending) {
    var act = texts.act;
    var changed =
        act.amendments().stream()
            .filter(each -> each.act().equals(amending) && each.changes(texts.language))
            .toList();
    var dated = dates.of(act, amending);
    var differing = new ArrayList<Map.Entry<Amendment, Differs>>();
    var answered = false;
    for (var place : changed) {
      var date = versionDate(texts, place);
      if (date.isEmpty()) {
        continue;
      }
      var facts =
          new PlaceDivergenceRule.Facts(
              placeDate
                  .answer(
                      new APlaceDateTheActCanApplyFrom.Facts(
                          place.from(), dated.canApplyFrom(), dated.dates()))
                  .orElse(null),
              date.orElseThrow().version());
      var answer = placeDivergence.getPluginFor(facts).map(rule -> rule.answer(facts));
      answered |= answer.isPresent();
      if (answer.orElse(null) instanceof Differs differs) {
        differing.add(Map.entry(place, differs));
      }
    }
    var found =
        new ArrayList<>(
            oneDivergence.answer(
                new PlacesWithTheSameAnswerAreOneDivergence.Facts(
                    amending, differing, texts::inTextOrder)));
    var facts =
        new ActDivergenceRule.Facts(
            answered,
            dated.appliesFrom(),
            texts.versions.stream()
                .filter(each -> texts.includes(each, amending))
                .findFirst()
                .orElse(null),
            texts.texts.keySet().containsAll(texts.versions),
            dated.dates());
    for (var rule : actDivergence.getPluginsFor(facts)) {
      var differs = rule.answer(facts);
      found.add(
          differs.divergence(
              amending,
              differs.kind() == Divergence.Kind.UNDATED
                  ? texts.inTextOrder(changed, null)
                  : List.of()));
    }
    return found;
  }

  /**
   * Returns the version date of {@code change} ({@link TheVersionDateOfAChange}). The place of the
   * change in the text of each version that is built is found first ({@link PlacesOfAText#place}).
   */
  private Optional<VersionDate> versionDate(BuiltTexts texts, Amendment change) {
    var placed = new HashMap<Version, Location.Found>();
    texts.texts.forEach((version, text) ->
        places
            .place(change, texts.occurrencesOf(version, text), text)
            .ifPresent(found -> placed.put(version, found)));
    var facts =
        TheVersionDateOfAChange.Facts.of(
            change.act(),
            change,
            texts.versions,
            texts.texts,
            placed,
            each -> texts.includes(each, change.act()));
    return versionDate.getRequiredPluginFor(facts).answer(facts);
  }

  /** The texts of one act in one language. It keeps the occurrences of each text ready. */
  private final class BuiltTexts {
    private final Act act;
    private final Language language;
    private final List<Version> versions;
    private final Map<Version, TextTags> texts;
    private final Map<Version, TextOccurrences> occurrences = new HashMap<>();

    BuiltTexts(Act act, Language language, List<Version> versions, Map<Version, TextTags> texts) {
      this.act = act;
      this.language = language;
      this.versions = versions;
      this.texts = texts;
    }

    /**
     * Returns {@code places} in the order of the text of {@code version}, or of the latest built
     * text if {@code version} is null or has none. A place that the text does not have is last.
     */
    List<Amendment> inTextOrder(List<Amendment> places, @Nullable Version version) {
      var of =
          Optional.ofNullable(version)
              .filter(texts::containsKey)
              .or(() -> versions.reversed().stream().filter(texts::containsKey).findFirst());
      if (of.isEmpty()) {
        return places;
      }
      var text = Objects.requireNonNull(texts.get(of.orElseThrow()));
      var eIds = text.eIds();
      var ready = occurrencesOf(of.orElseThrow(), text);
      return places.stream()
          .sorted(Comparator.comparingInt(place -> position(place, eIds, ready)))
          .toList();
    }

    /** Returns the occurrences of {@code text}, the text of {@code version}, made ready once. */
    TextOccurrences occurrencesOf(Version version, TextTags text) {
      return occurrences.computeIfAbsent(version, each -> TextOccurrences.of(text.eIds()));
    }

    /**
     * Returns whether {@code version} includes {@code amending}: the Publications Office lists it,
     * or its text tags it ({@link TextTags#names}).
     */
    boolean includes(Version version, ActIdentifier amending) {
      var text = texts.get(version);
      return version.integrates().contains(amending) || (text != null && text.names(amending));
    }

    /**
     * Returns where {@code place} is among {@code eIds}, or {@link Integer#MAX_VALUE} if they do
     * not have it.
     */
    private int position(Amendment place, List<String> eIds, TextOccurrences occurrences) {
      var found = places.in(place.location(), occurrences);
      return found.isPresent()
          ? eIds.indexOf(found.orElseThrow().eIds().getFirst())
          : Integer.MAX_VALUE;
    }
  }
}
