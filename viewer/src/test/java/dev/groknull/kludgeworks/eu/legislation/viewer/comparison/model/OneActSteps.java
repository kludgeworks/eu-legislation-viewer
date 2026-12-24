// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.RuleBooks;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Inclusions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Place;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.PlaceWords;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.SampleTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextOccurrences;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.Citations;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.PlacesOfAText;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.Prospective;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheLawOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheVersions;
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
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * The steps of the rules about the changes of one act, and about the differences that one of
 * several acts made. The differences are those that the Differ finds between the converter's sample
 * texts of the comparison ({@link Comparing}), each with who made it ({@link WhoMadeIt#of}). The
 * steps reach the domain only.
 */
public class OneActSteps {
  private static final TheHistory HISTORY = RuleBooks.catalogue(TheHistory.class);
  private static final PlacesOfAText PLACES = RuleBooks.catalogue(PlacesOfAText.class);
  private static final TheLawOfAnAct LAW = RuleBooks.catalogue(TheLawOfAnAct.class);

  private final Comparing comparing;
  private final TheVersions versions;
  private final Citations citations;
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

  private Inclusions included(Act act) {
    var timeline = versions.in(act, Language.ENG).orElseThrow();
    var tags =
        timeline.versions().stream()
            .filter(version -> samples && Comparing.hasText(version))
            .collect(
                Collectors.toMap(
                    Function.identity(), version -> Comparing.tags(Comparing.text(version))));
    return versions.inclusions(timeline, tags);
  }

  private Optional<AmendmentTexts> historyOf(ActIdentifier selected) {
    var act = Objects.requireNonNull(history);
    var included = included(act);
    var versions = included.timeline().versions();
    return HISTORY
        .firstTextOf(selected, included, versions)
        .map(start ->
            theChanges.texts(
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

  public OneActSteps(
      Comparing comparing,
      TheVersions versions,
      Citations citations,
      WhoMadeIt who,
      TheChangesOfAnAct theChanges,
      Differ differ) {
    this.comparing = comparing;
    this.versions = versions;
    this.citations = citations;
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

  @Then("one of {acts} made {int} differences, and the data does not identify the act")
  public void madeByOneOf(List<ActIdentifier> acts, int count) {
    assertThat(unnamed).hasSize(count);
    assertThat(unnamed)
        .allSatisfy(each ->
            assertThat(each.made().attribution().candidates()).containsExactlyElementsOf(acts));
  }

  /** Returns the differences that the data names no act for, as the reader asked for them. */
  List<Attributed> unnamedDifferences() {
    return unnamed;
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
    var at =
        PLACES
            .in(PlaceWords.location(place), TextOccurrences.of(List.copyOf(later.byEId().keySet())))
            .orElseThrow(() -> new AssertionError("The text has no " + place.words()));
    assertThat(at.eIds()).as(place.words()).hasSize(1);
    var differences = attributed.stream().map(Attributed::difference).toList();
    assertThat(theChanges.at(differences, at.eIds(), null, Optional::empty))
        .as("%s has no difference of its own", place.words())
        .hasValueSatisfying(none -> assertThat(none.differences()).isEmpty());
    changes =
        theChanges
            .at(differences, at.eIds(), act, () -> Optional.of(attributed))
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
    var law = LAW.of(comparing.act(), Language.ENG, SampleTexts.of(comparing.act(), null));
    assertThat(
            prospective(null)
                .flatMap(found ->
                    LAW.notApplyingYet(law, comparing.to(), found.day(), List.of(eId)).at(eId)))
        .as("the change at %s", place.words())
        .hasValue(act);
  }

  @Then("the comparison of only the changes of {act} does not say that a change does not apply yet")
  public void noneNotApplyingYet(ActIdentifier act) {
    assertThat(prospective(act).map(Prospective::byOccurrence)).isEmpty();
  }

  /**
   * Returns the changes that do not apply yet that the comparison finds in its later text, on the
   * day that the domain gives for the comparison. Empty if it gives no day.
   */
  private Optional<Prospective> prospective(@Nullable ActIdentifier only) {
    var later = comparing.to();
    var law = LAW.of(comparing.act(), Language.ENG, SampleTexts.of(comparing.act(), null));
    return Optional.ofNullable(theChanges.dayOfTheLaw(only, later.date()))
        .map(day -> LAW.changesThatDoNotApplyYet(law, later, day));
  }

  /** Returns the eId of the occurrence that {@code place} names in the later text. */
  private String eId(Place place) {
    var later = Comparing.occurrences(comparing.later());
    var found =
        PLACES
            .in(PlaceWords.location(place), TextOccurrences.of(List.copyOf(later.byEId().keySet())))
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
    var timeline = versions.in(comparing.act(), Language.ENG).orElseThrow();
    return HISTORY
        .firstTextOf(
            act,
            Inclusions.listed(timeline),
            timeline.versions().stream()
                .filter(version -> !version.date().isAfter(comparing.to().date()))
                .toList())
        .map(start -> theChanges.texts(start, List.of(), (from, to) -> false))
        .orElseThrow(() -> new AssertionError("No text includes " + citations.cited(act)));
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
        HISTORY.amended(
            act, from, to, Comparing.tags(earlier), Comparing.tags(later), Language.ENG);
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
