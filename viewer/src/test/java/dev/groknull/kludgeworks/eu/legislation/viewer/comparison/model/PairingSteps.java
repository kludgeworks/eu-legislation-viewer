// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Place;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Replaced;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Tag;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import org.assertj.core.groups.Tuple;
import org.jspecify.annotations.Nullable;

/**
 * The steps of the rules about how the occurrences of two texts pair, and how a difference shows
 * the rows of a table. The texts are the converter's sample texts of the comparison ({@link
 * Comparing}), or of the Council Resolution on a Model Agreement for setting up a Joint
 * Investigation Team, which has no number. The steps reach the comparison's domain only.
 */
public class PairingSteps {
  private static final String ROWS = "rows";

  /** The CELEX of the Council Resolution on a Model Agreement for a Joint Investigation Team. */
  private static final String RESOLUTION = "32017G0119";

  private final Comparing comparing;
  private final PairsOfTwoTexts pairs;
  private final Differ differ;
  private final Wording wording;
  private @Nullable Difference difference;
  private boolean readsCellar = true;

  public PairingSteps(Comparing comparing, PairsOfTwoTexts pairs, Differ differ, Wording wording) {
    this.comparing = comparing;
    this.pairs = pairs;
    this.differ = differ;
    this.wording = wording;
  }

  @Given(
      "the texts of the Council Resolution on a Model Agreement for a Joint Investigation Team"
          + " of {day} and of {day}")
  public void resolution(LocalDate from, LocalDate to) {
    comparing.texts(
        Comparing.consolidated(new ActIdentifier(RESOLUTION), from),
        Comparing.consolidated(new ActIdentifier(RESOLUTION), to));
  }

  @Then("the occurrence {string} pairs with {string}")
  public void occurrencePairs(String later, String earlier) {
    var before = Comparing.occurrences(comparing.earlier());
    var after = Comparing.occurrences(comparing.later());
    assertThat(
            pairs.pairing(before, after, replaced()).was(Objects.requireNonNull(after.get(later))))
        .isEqualTo(before.get(earlier));
  }

  @Then("the occurrence {string} of the second text has no pair")
  public void occurrenceHasNoPair(String later) {
    var before = Comparing.occurrences(comparing.earlier());
    var after = Comparing.occurrences(comparing.later());
    assertThat(
            pairs.pairing(before, after, replaced()).was(Objects.requireNonNull(after.get(later))))
        .isNull();
  }

  @Given(
      "the unnumbered occurrences {string} and {string} have the same words in provisions with"
          + " different numbers")
  public void sameWordsInDifferentProvisions(String earlier, String later) {
    var before = Comparing.occurrences(comparing.earlier());
    var after = Comparing.occurrences(comparing.later());
    var was = Objects.requireNonNull(before.get(earlier));
    var is = Objects.requireNonNull(after.get(later));
    assertThat(List.of(Comparer.sibling(wording, was).num(), Comparer.sibling(wording, is).num()))
        .containsOnly("");
    assertThat(HowTwoTextsPair.substantive(was)).isEqualTo(HowTwoTextsPair.substantive(is));
    var earlierHolder = Objects.requireNonNull(before.around(earlier, was.parent()));
    var laterHolder = Objects.requireNonNull(after.around(later, is.parent()));
    assertThat(Comparer.sibling(wording, earlierHolder).num()).isNotBlank();
    assertThat(Comparer.sibling(wording, laterHolder).num())
        .isNotBlank()
        .isNotEqualTo(Comparer.sibling(wording, earlierHolder).num());
  }

  @Then("the unique words {string} pair occurrences {string} and {string}")
  public void uniqueWordsPair(String words, String earlier, String later) {
    var before = Comparing.occurrences(comparing.earlier());
    var after = Comparing.occurrences(comparing.later());
    assertThat(words.length()).isGreaterThanOrEqualTo(30);
    assertThat(before.byEId().values())
        .filteredOn(occurrence -> HowTwoTextsPair.substantive(occurrence).equals(words))
        .extracting(Occurrences.Occurrence::eId)
        .containsExactly(earlier);
    assertThat(after.byEId().values())
        .filteredOn(occurrence -> HowTwoTextsPair.substantive(occurrence).equals(words))
        .extracting(Occurrences.Occurrence::eId)
        .containsExactly(later);
    occurrencePairs(later, earlier);
  }

  @Given("the comparison does not read the replacements in Cellar")
  public void readsNoCellar() {
    readsCellar = false;
  }

  /** The replacements in Cellar that the pairing reads, as in the viewer, unless a step says no. */
  private Set<Replaced> replaced() {
    return readsCellar ? comparing.replaced() : Set.of();
  }

  @Then("{place} of the later text pairs with {place} of the earlier text")
  public void pairs(Place is, Place was) {
    var before = Comparing.occurrences(comparing.earlier());
    var after = Comparing.occurrences(comparing.later());
    var paired =
        pairs
            .pairing(before, after, replaced())
            .was(Objects.requireNonNull(after.get(Comparing.eId(is, after))));
    assertThat(paired).as(is.words()).isNotNull();
    assertThat(Objects.requireNonNull(paired).eId())
        .as(is.words())
        .isEqualTo(Comparing.eId(was, before));
  }

  @Then("{place} of the later text has no pair in the earlier text")
  public void pairsWithNone(Place is) {
    var before = Comparing.occurrences(comparing.earlier());
    var after = Comparing.occurrences(comparing.later());
    assertThat(
            pairs
                .pairing(before, after, replaced())
                .was(Objects.requireNonNull(after.get(Comparing.eId(is, after)))))
        .as(is.words())
        .isNull();
  }

  @Then("{place} of the earlier text has no pair in the later text")
  public void earlierPairsWithNone(Place was) {
    var before = Comparing.occurrences(comparing.earlier());
    var after = Comparing.occurrences(comparing.later());
    assertThat(
            pairs
                .pairing(before, after, replaced())
                .is(Objects.requireNonNull(before.get(Comparing.eId(was, before)))))
        .as(was.words())
        .isNull();
  }

  @Then("the later text keeps {place}, deleted by {act}")
  public void keeps(Place place, ActIdentifier act) {
    var after = Comparing.occurrences(comparing.later());
    assertThat(after.tags().deletedOccurrences().get(Comparing.eId(place, after)))
        .extracting(Tag::act)
        .containsExactly(act.celex());
  }

  @Then("the later text also has a live {place}")
  public void hasLive(Place place) {
    var after = Comparing.occurrences(comparing.later());
    assertThat(after.get(Comparing.eId(place, after))).as(place.words()).isNotNull();
  }

  @Then("{place} of the earlier text pairs with the kept deletion")
  public void pairsWithTheKeptDeletion(Place was) {
    var before = Comparing.occurrences(comparing.earlier());
    assertThat(pairs.keptDeletionPairsFirst(before, Comparing.occurrences(comparing.later())))
        .contains(Comparing.eId(was, before));
  }

  @Then("{place} of the earlier text does not pair with the kept deletion")
  public void doesNotPairWithTheKeptDeletion(Place was) {
    var before = Comparing.occurrences(comparing.earlier());
    assertThat(pairs.keptDeletionPairsFirst(before, Comparing.occurrences(comparing.later())))
        .doesNotContain(Comparing.eId(was, before));
  }

  @When("the reader examines the difference at the {word} {place}")
  public void difference(String kind, Place place) {
    var expected = Kind.valueOf(kind.toUpperCase(Locale.ROOT));
    var text =
        Comparing.occurrences(expected == Kind.DELETED ? comparing.earlier() : comparing.later());
    var eId = Comparing.eId(place, text);
    difference =
        comparing.keptDifferences(differ).differences().stream()
            .filter(each -> each.eId().equals(eId) && each.kind() == expected)
            .findFirst()
            .orElseThrow(
                () -> new AssertionError("No " + kind + " difference at " + place.words()));
  }

  @Then("the point has the same place in the two texts")
  public void sameEId() {
    var shown = Objects.requireNonNull(difference, "no difference given");
    assertThat(Comparing.occurrences(comparing.earlier()).get(shown.eId()))
        .as(shown.eId())
        .isNotNull();
  }

  @Then("its {word} show, in order: {string}")
  public void show(String what, String expected) {
    var shown = Objects.requireNonNull(difference, "no difference given").shown();
    var pieces = new ArrayList<Element>();
    if (ROWS.equals(what)) {
      collect(shown, "tr", pieces);
    } else {
      for (var block : shown.children()) {
        if (!Set.of("occurrence", "num", "heading", "subheading").contains(block.name())) {
          pieces.add(block);
        }
      }
    }
    assertThat(pieces.stream().map(PairingSteps::shows).toList())
        .as(what)
        .containsExactly(expected.split(", "));
  }

  @Then("its tags name {act}, which {modification} it")
  public void tagged(ActIdentifier act, Modification modification) {
    assertThat(Objects.requireNonNull(difference, "no difference given").tags().later())
        .extracting(Difference.Tag::act, Difference.Tag::modification)
        .contains(Tuple.tuple(act.celex(), modification));
  }

  /** Returns what a block or a row shows: inserted, deleted, changed or the same. */
  private static String shows(Element piece) {
    var words = new ArrayList<String>();
    marks(piece, "plain", words);
    var inserted = words.contains(Edits.INSERTED);
    var deleted = words.contains(Edits.DELETED);
    if (!inserted && !deleted) {
      return "the same";
    }
    var plain = words.contains("plain");
    if (!plain && !deleted) {
      return "inserted";
    }
    if (!plain && !inserted) {
      return "deleted";
    }
    return "changed";
  }

  /** Adds to {@code found} how each word of {@code element} shows: plain, inserted or deleted. */
  private static void marks(Element element, String mark, List<String> found) {
    var at =
        Edits.INSERTED.equals(element.name()) || Edits.DELETED.equals(element.name())
            ? element.name()
            : mark;
    var words = element.attribute("v");
    if (words != null && !words.isBlank()) {
      found.add(at);
    }
    element.children().forEach(child -> marks(child, at, found));
  }

  private static void collect(Element element, String name, List<Element> found) {
    if (element.name().equals(name)) {
      found.add(element);
      return;
    }
    element.children().forEach(child -> collect(child, name, found));
  }
}
