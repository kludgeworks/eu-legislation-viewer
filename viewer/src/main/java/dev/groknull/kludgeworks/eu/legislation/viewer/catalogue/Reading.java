// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outline;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * What a reader gets who asks for the law of an act on a day, in a language. {@link Readings} gives
 * it. A page only shows the case that it gets.
 */
public sealed interface Reading {

  /** Returns what the rules tell of the act for each day. */
  ActOverTime overTime();

  /** Returns the version that the page is of. On a day before the act, its first version. */
  Version version();

  /** Returns today, for the tense of the words and the labels of the versions. */
  LocalDate today();

  /**
   * The day is before the first version of the act: it has no text.
   *
   * @param version the first version of the act
   * @param today today, for the tense of the words
   */
  @ValueObject
  record BeforeTheAct(ActOverTime overTime, Version version, LocalDate today) implements Reading {}

  /**
   * The act has no version in the language.
   *
   * @param version the version that applies on the day, in another language
   * @param law the text and the law on the day
   * @param today today, for the tense of the words and the links
   */
  @ValueObject
  record NotInTheLanguage(ActOverTime overTime, Version version, LawOnADay law, LocalDate today)
      implements Reading {}

  /**
   * The viewer prepares the act in the language.
   *
   * @param version the version that applies on the day
   * @param preparation how far the preparation is
   * @param now this instant, which tells how long the preparation takes
   * @param today today, for the labels of the versions
   */
  @ValueObject
  record Preparing(
      ActOverTime overTime, Version version, Preparation preparation, Instant now, LocalDate today)
      implements Reading {}

  /**
   * The act is prepared in the language.
   *
   * @param version the version that applies on the day
   * @param preparation the texts of the act, each built or not
   * @param law the text and the law on the day
   * @param named the acts that the text of the version names and the text of the version before
   *     does not, for a version for which the Publications Office lists no acts
   * @param text the tags of the text of the version, or null if it is not built
   * @param included the acts that the version and the versions before it include, in the order of
   *     the versions
   * @param touched the occurrences of the text that each divergence of {@code law} touches. Empty
   *     if the text is not built.
   * @param outline the outline of the text of the version, or null if it is not built
   * @param provisions the provisions of the text that have a link to their history
   * @param today today, for the tense of the words and the links
   */
  @ValueObject
  record Prepared(
      ActOverTime overTime,
      Version version,
      Preparation preparation,
      LawOnADay law,
      List<ActIdentifier> named,
      @Nullable TextTags text,
      List<ActIdentifier> included,
      Map<Divergence, List<Divergence.Occurrence>> touched,
      @Nullable Outline outline,
      List<ProvisionId> provisions,
      LocalDate today)
      implements Reading {

    public Prepared {
      named = List.copyOf(named);
      included = List.copyOf(included);
      touched = Map.copyOf(touched);
      provisions = List.copyOf(provisions);
    }
  }
}
