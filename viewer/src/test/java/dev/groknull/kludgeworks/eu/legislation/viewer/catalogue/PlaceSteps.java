// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Location.Found;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.Citations;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.PlacesOfAText;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import io.cucumber.java.en.Then;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * The steps of the rules of places: which occurrences of a text the place of a change is ({@link
 * PlacesOfAText#place}), or the occurrence that holds it ({@link PlacesOfAText#around}). A change
 * is named by its act and its place as the pages name it, and also by what it did there. Each
 * change of the act at that place must give the same answer. An expected occurrence is named as a
 * page names it too, and found in the text. A change can also be named by its act and its place in
 * Cellar's codes, to say how a page names it.
 */
public class PlaceSteps {
  private final TheAct the;
  private final PlacesOfAText places;
  private final Citations citations;

  public PlaceSteps(TheAct the, PlacesOfAText places, Citations citations) {
    this.citations = citations;
    this.the = the;
    this.places = places;
  }

  @Then("in the text of {day}, the change of {act} at {place} is {place}")
  public void is(LocalDate day, ActIdentifier act, Place place, Place occurrence) {
    var text = text(day);
    assertThat(placesOf(day, act, place))
        .as("%s at %s in the text of %s", citations.cited(act), place.words(), day)
        .containsOnly(Optional.of(new Found(List.of(eId(text, occurrence)), false)));
  }

  @Then("in the text of {day}, the {role} of {act} at {place} is {place}")
  public void is(
      LocalDate day, Amendment.Role role, ActIdentifier act, Place place, Place occurrence) {
    var text = text(day);
    assertThat(placesOf(day, role, act, place))
        .as("the %s of %s at %s in the text of %s", role, citations.cited(act), place.words(), day)
        .containsOnly(Optional.of(new Found(List.of(eId(text, occurrence)), false)));
  }

  @Then("in the text of {day}, the change of {act} at {place} is the deleted {place}")
  public void isTheKeptDeletion(LocalDate day, ActIdentifier act, Place place, Place occurrence) {
    var eId = eId(text(day), occurrence);
    assertThat(tags(day).keeps(eId)).as("the text keeps %s", occurrence.words()).isTrue();
    assertThat(placesOf(day, act, place))
        .as("%s at %s in the text of %s", citations.cited(act), place.words(), day)
        .containsOnly(Optional.of(new Found(List.of(eId), false, Set.of(eId))));
  }

  @Then("in the text of {day}, the {role} of {act} at {place} is the deleted {place}")
  public void isTheKeptDeletion(
      LocalDate day, Amendment.Role role, ActIdentifier act, Place place, Place occurrence) {
    var eId = eId(text(day), occurrence);
    assertThat(tags(day).keeps(eId)).as("the text keeps %s", occurrence.words()).isTrue();
    assertThat(placesOf(day, role, act, place))
        .as("the %s of %s at %s in the text of %s", role, citations.cited(act), place.words(), day)
        .containsOnly(Optional.of(new Found(List.of(eId), false, Set.of(eId))));
  }

  @Then("in the text of {day}, the change of {act} at {place} is in {place}")
  public void within(LocalDate day, ActIdentifier act, Place place, Place occurrence) {
    var text = text(day);
    assertThat(placesOf(day, act, place))
        .as("%s at %s in the text of %s", citations.cited(act), place.words(), day)
        .containsOnly(Optional.of(new Found(List.of(eId(text, occurrence)), true)));
  }

  @Then(
      "in the text of {day}, the change of {act} at {place} is each occurrence from {place} to"
          + " {place}")
  public void range(LocalDate day, ActIdentifier act, Place place, Place first, Place last) {
    var eIds = tags(day).eIds();
    var text = TextOccurrences.of(eIds);
    var from = eIds.indexOf(eId(text, first));
    var to = eIds.indexOf(eId(text, last));
    assertThat(placesOf(day, act, place))
        .as("%s at %s in the text of %s", citations.cited(act), place.words(), day)
        .containsOnly(Optional.of(new Found(eIds.subList(from, to + 1), false)));
  }

  @Then("in the text of {day}, the change of {act} at {place} is no occurrence")
  public void none(LocalDate day, ActIdentifier act, Place place) {
    assertThat(placesOf(day, act, place))
        .as("%s at %s in the text of %s", citations.cited(act), place.words(), day)
        .containsOnly(Optional.empty());
  }

  @Then("in the text of {day}, {place} holds the change of {act} at {place}")
  public void heldBy(LocalDate day, Place holder, ActIdentifier act, Place place) {
    var text = text(day);
    assertThat(each(act, place, location -> places.in(location, text)))
        .as("%s at %s is not in the text of %s", citations.cited(act), place.words(), day)
        .containsOnly(Optional.empty());
    assertThat(each(act, place, location -> places.around(location, text)))
        .as("%s at %s in the text of %s", citations.cited(act), place.words(), day)
        .containsOnly(Optional.of(new Found(List.of(eId(text, holder)), true)));
  }

  @Then("in the text of {day}, no occurrence holds the change of {act} at {place}")
  public void heldByNone(LocalDate day, ActIdentifier act, Place place) {
    var text = text(day);
    assertThat(each(act, place, location -> places.around(location, text)))
        .as("%s at %s in the text of %s", citations.cited(act), place.words(), day)
        .containsOnly(Optional.empty());
  }

  @Then("a page names the change of {act} at Cellar's place {string} as {string}")
  public void named(ActIdentifier act, String code, String name) {
    var location = new Location(code);
    var names =
        the.changes(act, Language.ENG).stream()
            .filter(each -> each.location().equals(location))
            .map(each -> each.place().words())
            .toList();
    assertThat(names).as("the changes of %s at %s", citations.cited(act), location).isNotEmpty();
    assertThat(names)
        .as("the names of %s at %s", citations.cited(act), location)
        .containsOnly(name);
  }

  /**
   * Returns the place of each change of {@code act} at {@code place} in the text of {@code day}, by
   * the rules of places, with the tags of the text ({@link PlacesOfAText#place}).
   */
  private List<Optional<Found>> placesOf(LocalDate day, ActIdentifier act, Place place) {
    var tags = tags(day);
    var text = TextOccurrences.of(tags.eIds());
    var changes =
        the.changes(act, Language.ENG).stream()
            .filter(each -> each.place().words().equals(place.words()))
            .toList();
    assertThat(changes)
        .as("the changes of %s at %s", citations.cited(act), place.words())
        .isNotEmpty();
    return changes.stream().map(each -> places.place(each, text, tags)).toList();
  }

  /**
   * Returns the place of each change of {@code act} at {@code place} that did {@code role} there,
   * in the text of {@code day}, as {@link #placesOf(LocalDate, ActIdentifier, Place)} does.
   */
  private List<Optional<Found>> placesOf(
      LocalDate day, Amendment.Role role, ActIdentifier act, Place place) {
    var tags = tags(day);
    var text = TextOccurrences.of(tags.eIds());
    var changes =
        the.changes(act, Language.ENG).stream()
            .filter(each -> each.place().words().equals(place.words()) && each.role() == role)
            .toList();
    assertThat(changes)
        .as("the %s of %s at %s", role, citations.cited(act), place.words())
        .isNotEmpty();
    return changes.stream().map(each -> places.place(each, text, tags)).toList();
  }

  /** Returns what {@code find} answers for each change of {@code act} at {@code place}. */
  private List<Optional<Found>> each(
      ActIdentifier act, Place place, Function<Location, Optional<Found>> find) {
    var changes =
        the.changes(act, Language.ENG).stream()
            .filter(each -> each.place().words().equals(place.words()))
            .toList();
    assertThat(changes)
        .as("the changes of %s at %s", citations.cited(act), place.words())
        .isNotEmpty();
    return changes.stream().map(each -> find.apply(each.location())).toList();
  }

  /** Returns the eId of the occurrence that {@code place} names in {@code text}. */
  private String eId(TextOccurrences text, Place place) {
    var found = places.in(PlaceWords.location(place), text);
    assertThat(found).as("%s in the text", place.words()).isPresent();
    assertThat(found.orElseThrow().eIds()).as("%s in the text", place.words()).hasSize(1);
    return found.orElseThrow().eIds().getFirst();
  }

  /** Returns the occurrences of the built text of the version that starts on {@code day}. */
  private TextOccurrences text(LocalDate day) {
    return TextOccurrences.of(tags(day).eIds());
  }

  /** Returns the tags of the built text of the version that starts on {@code day}. */
  private TextTags tags(LocalDate day) {
    return Objects.requireNonNull(the.texts().get(version(day)), "No built text of " + day);
  }

  /** Returns the one version of the act that starts on {@code day}. */
  private Version version(LocalDate day) {
    var found =
        the.act().timeline().versions().stream().filter(each -> each.date().equals(day)).toList();
    assertThat(found).as("the versions of %s", day).hasSize(1);
    return found.getFirst();
  }
}
