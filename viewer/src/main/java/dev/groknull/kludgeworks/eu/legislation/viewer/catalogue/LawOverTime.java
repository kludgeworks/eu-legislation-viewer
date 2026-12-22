// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheTextAndTheLawOnADay.Deferred;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * The text and the law of an act over time, in a language: where the text of its versions is not
 * the law, and when. {@link TheLawOfAnAct#of} applies the rules of the feature "The text and the
 * law on a day" one time. A day is then a lookup, {@link TheLawOfAnAct#on}. {@link Laws} gives it.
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
}
