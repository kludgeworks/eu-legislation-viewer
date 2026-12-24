// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.content.model;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Place;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.PlaceWords;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextOccurrences;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.PlacesOfAText;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.ContentTypes;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Tagging;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * The steps of the rule about the tags of an occurrence, on the consolidated versions of the
 * converter's samples, as the content module stores them and reads them back. The tags are those
 * that {@link TheTagsOfAText#of} reads. A step names a place as the pages do, and an act by its
 * number ({@link ContentTypes}).
 */
public class TagsSteps {
  private final PlacesOfAText places;
  private final TheTagsOfAText tagsOfAText;
  private @Nullable Tagging tagging;
  private List<String> eIds = List.of();
  private List<Found> tags = List.of();
  private boolean withoutTables;

  /**
   * A tag as the steps compare it: its act, its modification, and the eId of the occurrence that it
   * was taken from, or null for an own tag.
   */
  private record Found(String act, Modification modification, @Nullable String takenFrom) {}

  public TagsSteps(PlacesOfAText places, TheTagsOfAText tagsOfAText) {
    this.places = places;
    this.tagsOfAText = tagsOfAText;
  }

  @Given("the consolidated version of {act} of {day}")
  public void consolidatedVersion(ActIdentifier act, LocalDate day) {
    var element = LegalTexts.consolidated(act.celex(), day);
    tagging = tagsOfAText.of(element);
    eIds = Outlines.of(element).eIds();
  }

  @When("the reader asks for the tags of {place}")
  public void tagsOf(Place place) {
    var eId = eId(place);
    var found = withoutTables ? tagging().tagsOutsideTables(eId) : tagging().tagsOf(eId);
    tags =
        found.tags().stream()
            .map(tag -> new Found(tag.act(), tag.modification(), found.takenFrom()))
            .toList();
  }

  @Given("the tags in the tables do not count")
  public void theTagsInTheTablesDoNotCount() {
    withoutTables = true;
  }

  @When("the reader asks for the tags of the deleted {place}")
  public void tagsOfTheDeleted(Place place) {
    tags =
        tagging().deletedOccurrences().getOrDefault(eId(place), List.of()).stream()
            .map(tag -> new Found(tag.act(), tag.modification(), null))
            .toList();
  }

  @Then("the tags are")
  public void theTagsAre(List<ContentTypes.TagRow> expected) {
    assertThat(tags)
        .containsExactlyElementsOf(
            expected.stream()
                .map(row ->
                    new Found(
                        row.act().celex(),
                        row.modification(),
                        row.takenFrom() == null
                            ? null
                            : eId(Objects.requireNonNull(row.takenFrom()))))
                .toList());
  }

  @Then("the tags do not name {act}")
  public void theTagsDoNotName(ActIdentifier act) {
    assertThat(tags).extracting(Found::act).doesNotContain(act.celex());
  }

  @Then("there are no tags")
  public void thereAreNoTags() {
    assertThat(tags).isEmpty();
  }

  /** Returns the eId of the one occurrence of the text that is {@code place}. */
  private String eId(Place place) {
    var found =
        places
            .in(PlaceWords.location(place), TextOccurrences.of(eIds))
            .orElseThrow(() -> new AssertionError("The text has no " + place.words()));
    assertThat(found.eIds()).as(place.words()).hasSize(1);
    assertThat(found.within()).as(place.words()).isFalse();
    return found.eIds().getFirst();
  }

  private Tagging tagging() {
    return Objects.requireNonNull(tagging, "no consolidated version given");
  }
}
