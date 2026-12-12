// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActOverTime;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Inclusions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Place;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.PlaceWords;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.AmendmentTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attributed;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attribution;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.TheChangesOfOneAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * The steps of the rules about the changes of one act, and about the differences that one of
 * several acts made. The differences are those that the Differ finds between the converter's sample
 * texts of the comparison ({@link Comparing}), each with who made it ({@link Attribution#of}). The
 * steps reach the domain only.
 */
public class OneActSteps {
  private final Comparing comparing;

  private @Nullable Act history;
  private boolean samples;

  @Given("the comparison history of {act}")
  public void history(ActIdentifier act) {
    history = RecordedActs.act(act);
  }

  @Given("the comparison uses the sample texts")
  public void samples() {
    samples = true;
  }

  @Then("the changes of {act} show between the texts of {day} and of {day}")
  public void showsBetween(ActIdentifier selected, LocalDate earlier, LocalDate later) {
    var pair = historyOf(selected).orElseThrow();
    assertThat(Objects.requireNonNull(pair.earlier()).date()).isEqualTo(earlier);
    assertThat(pair.later().date()).isEqualTo(later);
  }

  @Then("the first text of {act} is the text of {day}")
  public void firstText(ActIdentifier selected, LocalDate first) {
    var act = Objects.requireNonNull(history);
    var included = included(act);
    assertThat(
            ActOverTime.firstTextOf(act, selected, included, included.timeline().versions())
                .orElseThrow()
                .first()
                .date())
        .isEqualTo(first);
  }

  @Then("no texts show the changes of {act}")
  public void noTexts(ActIdentifier selected) {
    assertThat(historyOf(selected)).isEmpty();
  }

  @Then("the act as adopted has only the text of {day}")
  public void adopted(LocalDate original) {
    var pair = historyOf(Objects.requireNonNull(history).id()).orElseThrow();
    assertThat(pair.earlier()).isNull();
    assertThat(pair.later().date()).isEqualTo(original);
  }

  private Inclusions included(Act act) {
    var timeline = act.timeline().in(Language.ENG).orElseThrow();
    var tags =
        timeline.versions().stream()
            .filter(version -> samples && Comparing.hasText(version))
            .collect(
                Collectors.toMap(
                    Function.identity(), version -> Comparing.tags(Comparing.text(version))));
    return act.inclusions(Language.ENG, tags);
  }

  private Optional<AmendmentTexts> historyOf(ActIdentifier selected) {
    var act = Objects.requireNonNull(history);
    var included = included(act);
    var versions = included.timeline().versions();
    return ActOverTime.firstTextOf(act, selected, included, versions)
        .map(start ->
            AmendmentTexts.of(
                start,
                versions.stream()
                    .filter(version ->
                        samples
                            && !version.date().isBefore(start.first().date())
                            && Comparing.hasText(version))
                    .toList(),
                (from, to) ->
                    attributed(act, included, from, to).stream()
                        .anyMatch(each -> each.made().attribution().acts().contains(selected))));
  }

  private List<Attributed> unnamed = List.of();
  private List<Difference> changes = List.of();

  public OneActSteps(Comparing comparing) {
    this.comparing = comparing;
  }

  @When("the reader asks which acts made the differences that the data names no act for")
  public void unnamed() {
    unnamed =
        attributed(comparing.from(), comparing.to()).stream()
            .filter(each -> each.made().attribution().acts().isEmpty())
            .toList();
  }

  @Then("one of {acts} made {int} difference(s), and the data does not identify the act")
  public void madeByOneOf(List<ActIdentifier> acts, int count) {
    assertThat(unnamed).hasSize(count);
    assertThat(unnamed)
        .allSatisfy(each ->
            assertThat(each.made().attribution().candidates()).containsExactlyElementsOf(acts));
  }

  @Then("the sidenote names no act for each of them")
  public void namesNoActForAny() {
    assertThat(unnamed)
        .isNotEmpty()
        .allSatisfy(each -> assertThat(each.made().attribution().candidates()).isEmpty());
  }

  @Then("{int} differences count for {act}")
  public void countFor(int count, ActIdentifier act) {
    assertThat(attributed(comparing.from(), comparing.to()))
        .filteredOn(
            each -> TheChangesOfOneAct.thisActOrADifferentAct(act, each.made().attribution()))
        .hasSize(count);
  }

  @Then("a difference made by {act} counts for {act} and not for {act}")
  public void countsForTheAct(ActIdentifier made, ActIdentifier counts, ActIdentifier other) {
    assertThat(attributed(comparing.from(), comparing.to()))
        .anySatisfy(each -> {
          var attribution = each.made().attribution();
          assertThat(attribution.acts()).containsExactly(made);
          assertThat(TheChangesOfOneAct.thisActOrADifferentAct(counts, attribution)).isTrue();
          assertThat(TheChangesOfOneAct.thisActOrADifferentAct(other, attribution)).isFalse();
        });
  }

  @When("the reader asks for the changes of {act} at {place}")
  public void changesAt(ActIdentifier act, Place place) {
    var found = inclusion(act);
    var attributed = attributed(Objects.requireNonNull(found.earlier()), found.later());
    var later = Occurrences.of(Comparing.text(found.later()));
    var at =
        PlaceWords.location(place)
            .in(List.copyOf(later.byEId().keySet()))
            .orElseThrow(() -> new AssertionError("The text has no " + place.words()));
    assertThat(at.eIds()).as(place.words()).hasSize(1);
    var differences = attributed.stream().map(Attributed::difference).toList();
    assertThat(TheChangesOfOneAct.differencesAtAPlace(differences, at.eIds()))
        .as("%s has no difference of its own", place.words())
        .isEmpty();
    changes = TheChangesOfOneAct.chapterTheAnnexKeepsFlat(attributed, at.eIds(), act);
  }

  @When("the reader asks for the differences at {place}")
  public void differencesAt(Place place) {
    var differences = Differ.differences(comparing.earlier(), comparing.later()).differences();
    changes = TheChangesOfOneAct.differencesAtAPlace(differences, List.of(eId(place)));
  }

  @Then("they are the difference at {place}")
  public void theDifferenceAt(Place place) {
    assertThat(changes).extracting(Difference::eId).containsExactly(eId(place));
  }

  @Then("they are {int} differences in {place}")
  public void differencesIn(int count, Place place) {
    var holder = eId(place);
    assertThat(changes).hasSize(count);
    assertThat(changes).allSatisfy(each -> assertThat(each.eId()).startsWith(holder + "/"));
  }

  /** Returns the eId of the occurrence that {@code place} names in the later text. */
  private String eId(Place place) {
    var later = Occurrences.of(comparing.later());
    var found =
        PlaceWords.location(place)
            .in(List.copyOf(later.byEId().keySet()))
            .orElseThrow(() -> new AssertionError("The later text has no " + place.words()));
    assertThat(found.eIds()).as(place.words()).hasSize(1);
    return found.eIds().getFirst();
  }

  @Then("its changes are {int} difference(s) in Attachment {word}")
  public void changesIn(int count, String attachment) {
    assertThat(changes).hasSize(count);
    assertThat(changes)
        .allSatisfy(
            each -> assertThat(each.eId()).contains("level_ATTACHMENT-" + attachment + "/"));
  }

  /** Returns the texts of the changes of {@code act} in the comparison. */
  private AmendmentTexts inclusion(ActIdentifier act) {
    var timeline = comparing.act().timeline().in(Language.ENG).orElseThrow();
    return ActOverTime.firstTextOf(
            comparing.act(),
            act,
            Inclusions.listed(timeline),
            timeline.versions().stream()
                .filter(version -> !version.date().isAfter(comparing.to().date()))
                .toList())
        .map(start -> AmendmentTexts.of(start, List.of(), (from, to) -> false))
        .orElseThrow(() -> new AssertionError("No text includes " + act.cited()));
  }

  /** Returns each difference between the texts of {@code from} and {@code to}, with who made it. */
  private List<Attributed> attributed(Version from, Version to) {
    var act = comparing.act();
    return attributed(act, Inclusions.listed(act.timeline()), from, to);
  }

  private static List<Attributed> attributed(
      Act act, Inclusions included, Version from, Version to) {
    var earlier = Comparing.text(from);
    var later = Comparing.text(to);
    var amended =
        act.amended(from, to, Comparing.tags(earlier), Comparing.tags(later), Language.ENG);
    return Differ.differences(earlier, later).differences().stream()
        .map(difference ->
            new Attributed(
                difference,
                Attributed.Made.by(
                    Attribution.of(
                        act,
                        included,
                        from,
                        to,
                        difference.kind(),
                        difference.tags().later(),
                        Attribution.amendmentsOf(
                            amended, difference, Comparing.tags(later), included, from, to),
                        Attribution.removalsOf(amended, difference))),
                List.of()))
        .toList();
  }
}
