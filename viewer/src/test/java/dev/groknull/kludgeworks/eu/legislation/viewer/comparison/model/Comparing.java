// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.RuleBooks;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Place;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.PlaceWords;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextOccurrences;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.Citations;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.PlacesOfAText;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.Outlines;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.TheTagsOfAText;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import io.cucumber.java.en.Given;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.jspecify.annotations.Nullable;

/**
 * The comparison that a scenario is about: an act as Cellar's recorded answers make it, and two of
 * its versions, or two sample texts of an act that the recorded answers do not hold. The steps of
 * several rules share it: Cucumber makes one for each scenario and gives it to each step class that
 * asks for it in its constructor.
 *
 * <p>The texts of the versions are the converter's sample texts, where it has them: 2015/1998 has
 * its original text and the texts of 29 February 2016, 7 June 2017, 16 February and 2 July 2020, 15
 * March and 31 December 2021, and of 1 January, 22 March and 1 October 2026. Directive 2013/36 has
 * the texts of 17 January 2025 and of 11 January 2026, and 767/2008 the text of each of its
 * versions. For the tables, 692/2008 has the texts of 31 July 2008, 19 June 2011, 4 June and 2
 * August 2012, 19 March and 1 July 2013, 4 February 2015 and 1 January 2016, and 2018/2019 the
 * texts of 20 February and 23 June 2025. Regulation 2020/466 has the texts of 2 June 2020 and 2
 * February 2021. For one case each: the agreement 22004A1204(01) has its texts of 31 January 2014
 * and of 1 January 2026, and Decision 2023/740 its text as adopted and of 16 December 2025.
 */
public class Comparing {
  private static final PlacesOfAText PLACES = RuleBooks.catalogue(PlacesOfAText.class);
  private static final TheTagsOfAText TAGGING = RuleBooks.content(TheTagsOfAText.class);

  /** The results of {@link #keptDifferences}. A {@link Differ.Compared} does not change. */
  private static final Map<Pair, Differ.Compared> COMPARED = new ConcurrentHashMap<>();

  private final Citations citations;
  private final TheVersions versions;
  private @Nullable Act act;
  private @Nullable Version from;
  private @Nullable Version to;
  private @Nullable Element earlier;
  private @Nullable Element later;

  public Comparing(Citations citations, TheVersions versions) {
    this.citations = citations;
    this.versions = versions;
  }

  @Given("the comparison of the texts of {act} of {day} and of {day}")
  public void comparison(ActIdentifier compared, LocalDate earlierDay, LocalDate laterDay) {
    act = RecordedActs.act(compared);
    from = version(act, earlierDay);
    to = version(act, laterDay);
  }

  /** Compares two sample texts, of an act that Cellar's recorded answers need not hold. */
  void texts(Element earlierText, Element laterText) {
    earlier = earlierText;
    later = laterText;
  }

  /** The act whose texts are compared. */
  Act act() {
    return Objects.requireNonNull(act, "no comparison given");
  }

  /** The earlier version. */
  Version from() {
    return Objects.requireNonNull(from, "no comparison given");
  }

  /** The later version. */
  Version to() {
    return Objects.requireNonNull(to, "no comparison given");
  }

  /** The earlier text: the one given, or else the text of the earlier version. */
  Element earlier() {
    return earlier != null ? earlier : text(from());
  }

  /** The later text: the one given, or else the text of the later version. */
  Element later() {
    return later != null ? later : text(to());
  }

  /** Returns whether the converter has a sample text of {@code version}. */
  static boolean hasText(Version version) {
    var name = version.celex() + ".xml";
    return LegalTexts.samples().anyMatch(sample -> sample.endsWith("/" + name));
  }

  /** The text of {@code version}, as the converter builds it from its sample. */
  static Element text(Version version) {
    return sample(version.celex());
  }

  /** The sample text of the consolidated version of {@code act} of {@code day}. */
  static Element consolidated(ActIdentifier act, LocalDate day) {
    return LegalTexts.consolidated(act.celex(), day);
  }

  /** The sample text {@code name}, as the converter builds it. */
  static Element sample(String name) {
    return LegalTexts.stored(name);
  }

  /**
   * The tags of {@code text} by act, as the catalogue finds them in the eIds of its outline and in
   * its tags.
   */
  static TextTags tags(Element text) {
    return TextTags.of(Outlines.of(text), TAGGING.of(text));
  }

  /** Returns the differences of {@code to} from {@code from}, each text with its tags. */
  public static Differ.Compared differences(Differ differ, Element from, Element to) {
    return differ.differences(from, TAGGING.of(from), to, TAGGING.of(to));
  }

  /**
   * Returns the {@link #differences} of {@code to} from {@code from}. Two texts are compared one
   * time in a run, because many scenarios are about the same sample texts. A text with other
   * content is a different key.
   */
  static Differ.Compared keptDifferences(Differ differ, Element from, Element to) {
    return COMPARED.computeIfAbsent(
        new Pair(differ, from, to), pair -> differences(pair.differ(), pair.from(), pair.to()));
  }

  /** All that the result of a comparison depends on: the rules of the differ, and the texts. */
  private record Pair(Differ differ, Element from, Element to) {}

  /** Returns the occurrences {@code eIds} of {@code later}, with the tags of {@code later}. */
  static Map<String, NeighboursOfAText.Neighbour> neighbours(
      NeighboursOfAText neighbours, Element later, Set<String> eIds) {
    return neighbours.of(later, TAGGING.of(later), eIds);
  }

  /** The occurrences of {@code text}, with its tags. */
  static Occurrences occurrences(Element text) {
    return Occurrences.of(text, TAGGING.of(text));
  }

  /** Returns the eId of the one occurrence of {@code text} that is {@code place}. */
  static String eId(Place place, Occurrences text) {
    var found =
        PLACES
            .in(PlaceWords.location(place), TextOccurrences.of(List.copyOf(text.byEId().keySet())))
            .orElseThrow(() -> new AssertionError("The text has no " + place.words()));
    assertThat(found.eIds()).as(place.words()).hasSize(1);
    assertThat(found.within()).as(place.words()).isFalse();
    return found.eIds().getFirst();
  }

  private Version version(Act act, LocalDate day) {
    return versions
        .startingOn(act.timeline(), day, Language.ENG)
        .orElseThrow(
            () -> new AssertionError(citations.cited(act, act.id()) + " has no text of " + day));
  }
}
