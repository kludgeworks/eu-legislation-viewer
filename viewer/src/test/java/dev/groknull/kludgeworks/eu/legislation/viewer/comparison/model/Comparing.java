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
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Replaced;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import io.cucumber.java.en.Given;
import java.time.LocalDate;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * The comparison that a scenario is about: an act as Cellar's recorded answers make it, and two of
 * its versions, or two sample texts of an act that the recorded answers do not hold. The steps of
 * several rules share it: Cucumber makes one for each scenario and gives it to each step class that
 * asks for it in its constructor.
 *
 * <p>The texts of the versions are the converter's sample texts, where it has them.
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
    return differ.differences(from, LegalTexts.tagging(from), to, LegalTexts.tagging(to), Set.of());
  }

  private static final String MEMO_OFF = "false";

  /**
   * Returns the {@link #differences} of {@code to} from {@code from}. Two texts are compared one
   * time in a run, because many scenarios are about the same sample texts. A text with other
   * content is a different key.
   */
  static Differ.Compared keptDifferences(Differ differ, Element from, Element to) {
    return keptDifferences(differ, from, to, Set.of());
  }

  /**
   * Returns the {@link #keptDifferences} of the texts of two versions of {@code act}. The
   * replacements that Cellar records at a different place in each text also pair two occurrences,
   * as in the viewer.
   */
  static Differ.Compared keptDifferences(Differ differ, Act act, Version from, Version to) {
    var earlier = text(from);
    var later = text(to);
    return keptDifferences(differ, earlier, later, replaced(act, from, to, earlier, later));
  }

  /**
   * Returns the {@link #keptDifferences} of the texts of the comparison. Two texts of versions are
   * also paired by the replacements in Cellar.
   */
  Differ.Compared keptDifferences(Differ differ) {
    return earlier == null && later == null
        ? keptDifferences(differ, act(), from(), to())
        : keptDifferences(differ, earlier(), later());
  }

  private static Differ.Compared keptDifferences(
      Differ differ, Element from, Element to, Set<Replaced> replaced) {
    // The run of tests per method (tools/testsperline) turns the memo off: each test runs its code.
    if (MEMO_OFF.equals(System.getProperty("testsperline.memo"))) {
      return compared(differ, from, to, replaced);
    }
    return COMPARED.computeIfAbsent(
        new Pair(differ, from, to, replaced),
        pair -> compared(pair.differ(), pair.from(), pair.to(), pair.replaced()));
  }

  /**
   * Returns the replacements that Cellar records for the texts of two versions of {@code act}, at
   * the occurrences of the texts where each is.
   */
  static Set<Replaced> replaced(Act act, Version from, Version to, Element earlier, Element later) {
    return CatalogueApis.histories()
        .amended(act, from, to, tags(earlier), tags(later), Language.ENG)
        .placesOfEachReplacement()
        .stream()
        .map(Replaced::new)
        .collect(Collectors.toUnmodifiableSet());
  }

  /**
   * Returns the replacements in Cellar for the texts of the comparison, as the viewer reads them.
   * Two texts that a scenario gives are not texts of versions, so they have none.
   */
  Set<Replaced> replaced() {
    return earlier == null && later == null
        ? replaced(act(), from(), to(), earlier(), later())
        : Set.of();
  }

  private static Differ.Compared compared(
      Differ differ, Element from, Element to, Set<Replaced> replaced) {
    return differ.differences(from, LegalTexts.tagging(from), to, LegalTexts.tagging(to), replaced);
  }

  /**
   * All that the result of a comparison depends on: the rules of the differ, the texts and the
   * replacements that pair two occurrences.
   */
  private record Pair(Differ differ, Element from, Element to, Set<Replaced> replaced) {}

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
