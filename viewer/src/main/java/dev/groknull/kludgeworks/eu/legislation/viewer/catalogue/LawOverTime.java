// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheTextAndTheLawOnADay.Deferred;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * The text and the law of an act over time, in a language: where the text of its versions is not
 * the law, and when. {@link TheLawOfAnAct#of} applies the rules of the feature "The text and the
 * law on a day" one time. A day is then a lookup, {@link #on}. {@link Laws} gives it.
 *
 * @param act the act
 * @param language the language of the texts
 * @param texts the tags of the texts in the language that are built, by version
 * @param divergences each period in which the text of the versions is not the law, in the order of
 *     the day on which they start. The act itself is not among them.
 * @param deferred the period in which the application of the act itself is deferred, or null if it
 *     has none
 */
public record LawOverTime(
    Act act,
    Language language,
    Map<Version, TextTags> texts,
    List<Divergence> divergences,
    @Nullable Deferred deferred) {

  public LawOverTime {
    texts = Map.copyOf(texts);
    divergences = List.copyOf(divergences);
  }

  /** Returns the text and the law on {@code day}. */
  public LawOnADay on(LocalDate day) {
    var version = act.timeline().applicableOn(day, language);
    var notTheLaw =
        TheTextAndTheLawOnADay.whereTheTextOfADayIsNotTheLaw(
            Optional.ofNullable(deferred)
                .filter(each -> each.on(day))
                .map(each ->
                    new DeferredApplication(
                        each.inFull(), act.dates().appliesInPartOn(act.id(), day)))
                .orElse(null),
            divergences,
            day);
    return new LawOnADay(
        day,
        version.orElse(null),
        version
            .map(each ->
                TheTextAndTheLawOnADay.theActsThatMadeATextInTheLanguage(act, each, language))
            .orElseGet(List::of),
        TheTextAComparisonShows.theTextForADay(
                act.timeline(language).flatMap(each -> each.applicableOn(day)).orElse(null),
                notTheLaw.divergences())
            .orElse(null),
        notTheLaw,
        DatedAct.of(act, act.id()).provisionallyOn(act, day).orElse(null));
  }

  /**
   * Returns the occurrences of the text of {@code version} that have a change that does not apply
   * on {@code day} yet. Empty if the text of {@code version} is not built.
   */
  public Prospective changesThatDoNotApplyYet(Version version, LocalDate day) {
    return Prospective.of(day, texts.get(version), on(day).divergences());
  }
}
