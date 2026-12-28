// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Place;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.PlaceWords;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Timeline;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.VersionsCompared;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.CatalogueApis;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import io.cucumber.java.en.Given;
import java.time.LocalDate;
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
 * versions. 692/2008 has the texts of 31 July 2008, 19 June 2011, 4 June and 2 August 2012, 19
 * March and 1 July 2013, 4 February 2015, 1 January and 16 May 2016, and 27 July 2017, and
 * 2018/2019 the texts of 20 February and 23 June 2025. Regulation 2020/466 has the texts of 2 June
 * 2020 and 2 February 2021. For one case each: the agreement 22004A1204(01) has its texts of 31
 * January 2014 and of 1 January 2026, the agreement 22019A1114(01) its texts of 19 April 2022 and
 * of 1 January 2023, and Decision 2023/740 its text as adopted and of 16 December 2025.
 */
public class Comparing {
  /** The results of {@link #keptDifferences}. A {@link Differ.Compared} does not change. */
  private static final Map<Pair, Differ.Compared> COMPARED = new ConcurrentHashMap<>();

  private @Nullable Act act;
  private @Nullable VersionsCompared versions;
  private @Nullable Element earlier;
  private @Nullable Element later;

  @Given("the comparison of the texts of {act} of {day} and of {day}")
  public void comparison(ActIdentifier compared, LocalDate earlierDay, LocalDate laterDay) {
    act = RecordedActs.act(compared);
    versions =
        CatalogueApis.histories()
            .versions(act, Language.ENG, earlierDay, laterDay, null, Map.of())
            .orElseThrow(
                () -> new AssertionError("No texts of " + earlierDay + " and " + laterDay));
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

  /** The versions of the act in English. */
  Timeline timeline() {
    return versions().timeline();
  }

  private VersionsCompared versions() {
    return Objects.requireNonNull(versions, "no comparison given");
  }

  /** The earlier version. */
  Version from() {
    return versions().from();
  }

  /** The later version. */
  Version to() {
    return versions().to();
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
    return TextTags.of(LegalTexts.outline(text), LegalTexts.tagging(text));
  }

  /** Returns the differences of {@code to} from {@code from}, each text with its tags. */
  public static Differ.Compared differences(Differ differ, Element from, Element to) {
    return differ.differences(from, LegalTexts.tagging(from), to, LegalTexts.tagging(to));
  }

  /**
   * Returns the {@link #differences} of {@code to} from {@code from}. Two texts are compared one
   * time in a run, because many scenarios are about the same sample texts. A text with other
   * content is a different key.
   */
  static Differ.Compared keptDifferences(Differ differ, Element from, Element to) {
    // The run of tests per method (tools/testsperline) turns the memo off: each test runs its code.
    if ("false".equals(System.getProperty("testsperline.memo"))) {
      return differences(differ, from, to);
    }
    return COMPARED.computeIfAbsent(
        new Pair(differ, from, to), pair -> differences(pair.differ(), pair.from(), pair.to()));
  }

  /** All that the result of a comparison depends on: the rules of the differ, and the texts. */
  private record Pair(Differ differ, Element from, Element to) {}

  /** Returns the occurrences {@code eIds} of {@code later}, with the tags of {@code later}. */
  static Map<String, NeighboursOfAText.Neighbour> neighbours(
      NeighboursOfAText neighbours, Element later, Set<String> eIds) {
    return neighbours.of(later, LegalTexts.tagging(later), eIds);
  }

  /** The occurrences of {@code text}, with its tags. */
  static Occurrences occurrences(Element text) {
    return Occurrences.of(text, LegalTexts.tagging(text));
  }

  /** Returns the eId of the one occurrence of {@code text} that is {@code place}. */
  static String eId(Place place, Occurrences text) {
    return PlaceWords.eId(place, text.byEId().keySet());
  }
}
