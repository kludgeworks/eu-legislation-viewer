// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheTextAndTheLawOnADay.APlaceDateTheActCanApplyFrom;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheTextAndTheLawOnADay.ActDivergenceRule;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheTextAndTheLawOnADay.DeferredApplicationOfTheAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheTextAndTheLawOnADay.Differs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheTextAndTheLawOnADay.PlaceDivergenceRule;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.springframework.plugin.core.PluginRegistry;

/**
 * Asks the rules of the feature "The text and the law on a day" about one act: where the text of
 * its versions is not the law, and when. It finds the facts that the rules read and gives each
 * answer to the facts of the next rule. It decides nothing about the law.
 */
@Service
public class TheLawOfAnAct {

  private final DeferredApplicationOfTheAct deferred;
  private final PluginRegistry<TheVersionDateOfAChange, TheVersionDateOfAChange.Facts> versionDate;
  private final APlaceDateTheActCanApplyFrom placeDate;
  private final PluginRegistry<PlaceDivergenceRule, PlaceDivergenceRule.Facts> placeDivergence;
  private final PluginRegistry<ActDivergenceRule, ActDivergenceRule.Facts> actDivergence;
  private final DatesOfAnAct dates;
  private final PlacesOfAText places;

  TheLawOfAnAct(
      DeferredApplicationOfTheAct deferred,
      List<TheVersionDateOfAChange> versionDate,
      APlaceDateTheActCanApplyFrom placeDate,
      List<PlaceDivergenceRule> placeDivergence,
      List<ActDivergenceRule> actDivergence,
      DatesOfAnAct dates,
      PlacesOfAText places) {
    this.deferred = deferred;
    this.versionDate = PluginRegistry.of(versionDate);
    this.placeDate = placeDate;
    this.placeDivergence = PluginRegistry.of(placeDivergence);
    this.actDivergence = PluginRegistry.of(actDivergence);
    this.dates = dates;
    this.places = places;
  }

  /**
   * Returns the text and the law of {@code act} over time, in {@code language}. It asks the rules
   * one time. A day is then a lookup, {@link LawOverTime#on}.
   *
   * <p>An amending act that does not change the text in {@code language} makes no divergence. For
   * example, 2017/837 corrects only the Swedish and the Polish text of 2015/1998.
   *
   * @param texts the tags of the texts in {@code language} that are built, by version. They tell
   *     which version first includes each provision.
   */
  public LawOverTime of(Act act, Language language, Map<Version, TextTags> texts) {
    var versions = versions(act, language);
    var itself =
        deferred.answer(
            new DeferredApplicationOfTheAct.Facts(
                versions.stream().findFirst().map(Version::date).orElse(null),
                act.dates().entryIntoForce(act.id()).orElse(null),
                dates.of(act, act.id()).appliesFrom()));
    var found = new ArrayList<Divergence>();
    if (!versions.isEmpty()) {
      var amending = new LinkedHashSet<ActIdentifier>();
      versions.forEach(each -> amending.addAll(each.integrates()));
      act.amendments().forEach(each -> amending.add(each.act()));
      amending.remove(act.id());
      var built = new BuiltTexts(act, language, versions, texts);
      amending.forEach(each -> found.addAll(divergences(built, each)));
      found.sort(Comparator.comparing(Divergence::from));
    }
    return new LawOverTime(act, language, texts, found, itself.orElse(null));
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
    return versionDate(new BuiltTexts(act, language, versions(act, language), texts), change);
  }

  /** Returns the divergences that {@code amending} makes. */
  private List<Divergence> divergences(BuiltTexts texts, ActIdentifier amending) {
    var act = texts.act;
    var own = act.amendments().stream().filter(each -> each.act().equals(amending)).toList();
    var changed = own.stream().filter(each -> each.changes(texts.language)).toList();
    if (!own.isEmpty() && changed.isEmpty()) {
      // It changes the text in other languages only.
      return List.of();
    }
    var dated = dates.of(act, amending);
    var groups = new LinkedHashMap<Differs, List<Amendment>>();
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
        groups.computeIfAbsent(differs, key -> new ArrayList<>()).add(place);
      }
    }
    var found = new ArrayList<Divergence>();
    groups.forEach((differs, at) ->
        found.add(differs.divergence(amending, texts.inTextOrder(at, differs.included()))));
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

  private static List<Version> versions(Act act, Language language) {
    return act.timeline(language).map(Timeline::versions).orElseGet(List::of);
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
