// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Inclusions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Laws;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Place;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.PlaceWords;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.SampleTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.VersionsCompared;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.CatalogueApis;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.AmendmentTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attributed;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.MadeBy;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.Asking;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.TheChangesOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.WhoMadeIt;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * The steps of the rules about the changes of one act, and about the differences that one of
 * several acts made. The differences are those that the Differ finds between the converter's sample
 * texts of the comparison ({@link Comparing}), each with who made it ({@link WhoMadeIt#of}). The
 * steps ask the domain services of the comparison, and the catalogue through {@link CatalogueApis}.
 */
public class OneActSteps {
  private static final Laws LAWS = CatalogueApis.laws();

  private final Comparing comparing;
  private final WhoMadeIt who;
  private final TheChangesOfAnAct theChanges;
  private final Differ differ;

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

  @Then("the changes of {act} show between the act as adopted and the text of {day}")
  public void showsFromAdopted(ActIdentifier selected, LocalDate later) {
    var pair = historyOf(selected).orElseThrow();
    assertThat(Objects.requireNonNull(pair.earlier()).kind()).isEqualTo(Version.Kind.ORIGINAL);
    assertThat(pair.later().date()).isEqualTo(later);
  }

  private Optional<AmendmentTexts> historyOf(ActIdentifier selected) {
    var act = Objects.requireNonNull(history);
    var timeline = act.timeline();
    var tags =
        timeline.versions().stream()
            .filter(version -> samples && Comparing.hasText(version))
            .collect(
                Collectors.toMap(
                    Function.identity(), version -> Comparing.tags(Comparing.text(version))));
    return firstText(act, selected, timeline.latest(), tags)
        .map(found -> {
          var start = Objects.requireNonNull(found.start());
          return theChanges.texts(
              start,
              found.timeline().versions().stream()
                  .filter(version ->
                      samples
                          && !version.date().isBefore(start.first().date())
                          && Comparing.hasText(version))
                  .toList(),
              (from, to) ->
                  attributed(act, found.included(), from, to).stream()
                      .anyMatch(each ->
                          theChanges.changeOf(selected, null, each.made().attribution().acts())));
        });
  }

  /**
   * Returns the versions of {@code act} up to {@code last}, with the first text that includes
   * {@code selected}. Empty if no text up to {@code last} includes it, so {@code start()} is never
   * null.
   */
  private static Optional<VersionsCompared> firstText(
      Act act, ActIdentifier selected, Version last, Map<Version, TextTags> tags) {
    return CatalogueApis.histories()
        .versions(
            act, Language.ENG, act.timeline().first().date(), last.date(), selected.celex(), tags);
  }

  private List<Attributed> unnamed = List.of();
  private List<Difference> changes = List.of();

  public OneActSteps(
      Comparing comparing, WhoMadeIt who, TheChangesOfAnAct theChanges, Differ differ) {
    this.comparing = comparing;
    this.who = who;
    this.theChanges = theChanges;
    this.differ = differ;
  }

  @When("the reader asks which acts made the differences that the data names no act for")
  public void unnamed() {
    unnamed =
        attributed(comparing.from(), comparing.to()).stream()
            .filter(each -> each.made().attribution().acts().isEmpty())
            .toList();
  }

  /** Returns the differences that the data names no act for, as the reader asked for them. */
  List<Attributed> unnamedDifferences() {
    return unnamed;
  }

  @Then("{int} differences count for {act}")
  public void countFor(int count, ActIdentifier act) {
    assertThat(attributed(comparing.from(), comparing.to()))
        .filteredOn(each -> theChanges.changeOf(act, null, each.made().attribution().acts()))
        .hasSize(count);
  }

  @Then(
      "each of its {int} differences counts in the comparison of the text after {act} with the"
          + " text after {act}")
  public void eachCounts(int count, ActIdentifier act, ActIdentifier comparedWith) {
    assertThat(attributed(comparing.from(), comparing.to()))
        .hasSize(count)
        .allSatisfy(each ->
            assertThat(theChanges.changeOf(act, comparedWith, each.made().attribution().acts()))
                .isTrue());
  }

  @Then("the data names no act for {int} of them")
  public void namesNoActFor(int count) {
    assertThat(attributed(comparing.from(), comparing.to()))
        .filteredOn(each -> each.made().attribution().acts().isEmpty())
        .hasSize(count);
  }

  @Then("a difference made by {act} counts for {act} and not for {act}")
  public void countsForTheAct(ActIdentifier made, ActIdentifier counts, ActIdentifier other) {
    assertThat(attributed(comparing.from(), comparing.to()))
        .anySatisfy(each -> {
          var acts = each.made().attribution().acts();
          assertThat(acts).containsExactly(made);
          assertThat(theChanges.changeOf(counts, null, acts)).isTrue();
          assertThat(theChanges.changeOf(other, null, acts)).isFalse();
        });
  }

  @Then("the sidenote names no act for each of them")
  public void namesNoActForAny() {
    assertThat(unnamed)
        .isNotEmpty()
        .allSatisfy(each -> assertThat(each.made().attribution().candidates()).isEmpty());
  }

  @When("the reader asks for the changes of {act} at {place}")
  public void changesAt(ActIdentifier act, Place place) {
    var found = inclusion(act);
    var attributed = attributed(Objects.requireNonNull(found.earlier()), found.later());
    var later = Comparing.occurrences(Comparing.text(found.later()));
    var at = List.of(PlaceWords.eId(place, later.byEId().keySet()));
    var differences = attributed.stream().map(Attributed::difference).toList();
    assertThat(theChanges.at(differences, at, null, Optional::empty))
        .as("%s has no difference of its own", place.words())
        .hasValueSatisfying(none -> assertThat(none.differences()).isEmpty());
    changes =
        theChanges
            .at(differences, at, act, () -> Optional.of(attributed))
            .orElseThrow()
            .differences();
  }

  @When("the reader asks for the differences at {place}")
  public void differencesAt(Place place) {
    var differences =
        Comparing.keptDifferences(differ, comparing.earlier(), comparing.later()).differences();
    changes =
        theChanges
            .at(differences, List.of(eId(place)), null, Optional::empty)
            .orElseThrow()
            .differences();
  }

  @When("the reader asks for the differences at the place of these provisions")
  public void differencesAtAPlaceOf(List<String> provisions) {
    var differences =
        Comparing.keptDifferences(differ, comparing.earlier(), comparing.later()).differences();
    changes =
        theChanges
            .at(differences, eIds(provisions), null, Optional::empty)
            .orElseThrow()
            .differences();
  }

  @Then("they are the differences at these provisions")
  public void theDifferencesAt(List<String> provisions) {
    assertThat(changes).extracting(Difference::eId).containsExactlyElementsOf(eIds(provisions));
  }

  private List<String> eIds(List<String> provisions) {
    return provisions.stream().map(words -> eId(new Place(words))).toList();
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

  @Then("the comparison says that the change of {act} at {place} does not apply yet")
  public void notApplyingYet(ActIdentifier act, Place place) {
    var eId = eId(place);
    var law = LAWS.of(comparing.act(), Language.ENG, SampleTexts.of(comparing.act(), null));
    assertThat(
            dayOfTheLaw(null)
                .flatMap(
                    day -> LAWS.notApplyingYet(law, comparing.to(), day, List.of(eId)).at(eId)))
        .as("the change at %s", place.words())
        .hasValue(act);
  }

  @Then("the comparison of only the changes of {act} does not say that a change does not apply yet")
  public void noneNotApplyingYet(ActIdentifier act) {
    assertThat(dayOfTheLaw(act)).isEmpty();
  }

  /**
   * Returns the day on which the comparison finds the changes that do not apply yet. Empty if it
   * gives no day, and so finds no such change.
   */
  private Optional<LocalDate> dayOfTheLaw(@Nullable ActIdentifier only) {
    return Optional.ofNullable(theChanges.dayOfTheLaw(only, comparing.to().date()));
  }

  /** Returns the eId of the occurrence that {@code place} names in the later text. */
  private String eId(Place place) {
    return Comparing.eId(place, Comparing.occurrences(comparing.later()));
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
    return firstText(comparing.act(), act, comparing.to(), Map.of())
        .map(found -> Objects.requireNonNull(found.start()))
        .map(start -> theChanges.texts(start, List.of(), (from, to) -> false))
        .orElseThrow(() -> new AssertionError("No text includes " + act.celex()));
  }

  /** Returns each difference between the texts of {@code from} and {@code to}, with who made it. */
  private List<Attributed> attributed(Version from, Version to) {
    var act = comparing.act();
    return attributed(act, Inclusions.listed(act.timeline()), from, to);
  }

  private List<Attributed> attributed(Act act, Inclusions included, Version from, Version to) {
    var earlier = Comparing.text(from);
    var later = Comparing.text(to);
    var amended =
        CatalogueApis.histories()
            .amended(act, from, to, Comparing.tags(earlier), Comparing.tags(later), Language.ENG);
    return Comparing.keptDifferences(differ, earlier, later).differences().stream()
        .map(difference ->
            new Attributed(
                difference,
                Attributed.Made.by(
                    new MadeBy.BySteps(
                        who.of(
                            act,
                            included,
                            from,
                            to,
                            Asking.between(included, from, to),
                            difference.kind(),
                            difference.tags().later(),
                            who.amendmentsOf(
                                amended, difference, Comparing.tags(later), included, from, to),
                            who.atAndAround(amended, difference)),
                        List.of())),
                List.of()))
        .toList();
  }
}
