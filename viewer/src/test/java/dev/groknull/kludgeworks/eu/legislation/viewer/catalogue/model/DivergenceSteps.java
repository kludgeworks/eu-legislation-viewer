// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.DeferredApplication;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Divergence;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.LawOnADay;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Place;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextOccurrences;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import io.cucumber.java.en.Then;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * The steps of the rules of the text and the law on a day: the version that a reader gets on a day
 * ({@link LawOnADay#version}), the divergences of the versions in English ({@link
 * LawOnADay#divergences}), the deferred application of the act ({@link
 * LawOnADay#deferredApplication}) and the acts that made a text in a language ({@link
 * LawOnADay#madeBy}). They read the act of the scenario and the texts of its versions that are
 * built ({@link TheAct}).
 */
public class DivergenceSteps {
  private final TheAct the;
  private final TheTextAndTheLawOnADay.TheActsThatMadeATextInTheLanguage madeBy;
  private final TheTextAndTheLawOnADay.TheActsThatCanMakeADivergence canDiffer;
  private final TheVersions versions;
  private final Citations citations;
  private @Nullable Divergence divergence;

  DivergenceSteps(
      TheAct the,
      TheTextAndTheLawOnADay.TheActsThatMadeATextInTheLanguage madeBy,
      TheTextAndTheLawOnADay.TheActsThatCanMakeADivergence canDiffer,
      TheVersions versions,
      Citations citations) {
    this.citations = citations;
    this.the = the;
    this.madeBy = madeBy;
    this.canDiffer = canDiffer;
    this.versions = versions;
  }

  @Then("on {day}, the reader gets the version of {day}")
  public void version(LocalDate day, LocalDate version) {
    assertThat(versions.applicableOn(the.act().timeline(), day, Language.ENG).map(Version::date))
        .as("the version on %s", day)
        .hasValue(version);
  }

  /** Returns the one version of the act that starts on {@code day}. */
  private Version version(LocalDate day) {
    var found =
        the.act().timeline().versions().stream().filter(each -> each.date().equals(day)).toList();
    assertThat(found).as("the versions of %s", day).hasSize(1);
    return found.getFirst();
  }

  @Then("on {day}, the reader gets no version")
  public void noVersion(LocalDate day) {
    assertThat(versions.applicableOn(the.act().timeline(), day, Language.ENG))
        .as("the version on %s", day)
        .isEmpty();
  }

  @Then("the text of {day} does not have the place of the change of {act} at {place}")
  public void textLacks(LocalDate day, ActIdentifier act, Place place) {
    var text = Objects.requireNonNull(the.texts().get(version(day)), "No built text of " + day);
    assertThat(the.places().in(the.change(act, place).location(), TextOccurrences.of(text.eIds())))
        .as("%s in the text of %s", place.words(), day)
        .isEmpty();
  }

  @Then("the version date of the change of {act} at {place} is {day}")
  public void versionDate(ActIdentifier act, Place place, LocalDate day) {
    assertThat(
            the.law()
                .versionDateOf(the.act(), Language.ENG, the.texts(), the.change(act, place))
                .map(VersionDate::version)
                .map(Version::date))
        .as("%s at %s", citations.cited(act), place.words())
        .hasValue(day);
  }

  @Then("{act} is a pending amendment from {day}, until the version of {day} includes it")
  public void pending(ActIdentifier act, LocalDate from, LocalDate included) {
    divergence = the(act);
    assertThat(divergence.kind()).isEqualTo(Divergence.Kind.PENDING);
    assertThat(divergence.appliesFrom()).isEqualTo(from);
    assertThat(divergence.included()).isNotNull().extracting(Version::date).isEqualTo(included);
  }

  @Then("{act} is a prospective amendment from the version of {day}, until it applies on {day}")
  public void prospective(ActIdentifier act, LocalDate included, LocalDate applies) {
    divergence = the(act);
    assertThat(divergence.kind()).isEqualTo(Divergence.Kind.PROSPECTIVE);
    assertThat(divergence.included()).isNotNull().extracting(Version::date).isEqualTo(included);
    assertThat(divergence.appliesFrom()).isEqualTo(applies);
  }

  @Then("{act} is an undated pending amendment from {day}")
  public void undated(ActIdentifier act, LocalDate from) {
    divergence = the(act);
    assertThat(divergence.kind()).isEqualTo(Divergence.Kind.UNDATED);
    assertThat(divergence.appliesFrom()).isEqualTo(from);
  }

  @Then("{act} makes no divergence")
  public void none(ActIdentifier act) {
    assertThat(divergencesOf(act)).as(citations.cited(act)).isEmpty();
  }

  @Then("{act} cannot make the text and the law different in {language}")
  public void cannotDiffer(ActIdentifier act, Language language) {
    var versions = this.versions.versions(the.act(), language);
    assertThat(
            canDiffer.answer(
                new TheTextAndTheLawOnADay.TheActsThatCanMakeADivergence.Facts(
                    the.act(), versions, language)))
        .as(citations.cited(act))
        .doesNotContain(act);
  }

  @Then("{act} makes one divergence of {int} places")
  public void one(ActIdentifier act, int places) {
    divergence = the(act);
    count(places);
  }

  @Then("each amendment of {act} is for other languages only")
  public void otherLanguages(ActIdentifier act) {
    var own = the.act().amendments().stream().filter(each -> each.act().equals(act)).toList();
    assertThat(own).as("the amendments of %s", citations.cited(act)).isNotEmpty();
    assertThat(own).noneMatch(each -> each.changes(Language.ENG));
  }

  @Then("its divergence is at {place}")
  public void at(Place place) {
    assertThat(places()).as("the places of the divergence").contains(place.words());
  }

  @Then("its divergence is not at {place}")
  public void notAt(Place place) {
    assertThat(places()).as("the places of the divergence").doesNotContain(place.words());
  }

  @Then("its divergence is at {int} places")
  public void count(int places) {
    assertThat(places()).as("the places of the divergence").hasSize(places);
  }

  @Then("its divergence is at no place")
  public void nowhere() {
    assertThat(places()).as("the places of the divergence").isEmpty();
  }

  @Then("the first two places of its divergence are {place} and {place}")
  public void firstTwo(Place first, Place second) {
    assertThat(places())
        .as("the places of the divergence")
        .startsWith(first.words(), second.words());
  }

  @Then("on {day}, {act} makes the text and the law different")
  public void differ(LocalDate day, ActIdentifier act) {
    assertThat(on(day, act)).as("%s on %s", citations.cited(act), day).isTrue();
  }

  @Then("on {day}, {act} does not make the text and the law different")
  public void agree(LocalDate day, ActIdentifier act) {
    assertThat(on(day, act)).as("%s on %s", citations.cited(act), day).isFalse();
  }

  @Then("on {day}, the act has no deferred application")
  public void notDeferred(LocalDate day) {
    assertThat(
            Optional.ofNullable(
                the.law()
                    .on(the.law().of(the.act(), Language.ENG, Map.of()), day)
                    .deferredApplication()))
        .as(day.toString())
        .isEmpty();
  }

  @Then("on {day}, the act has a deferred application: it applies in full from {day}")
  public void deferred(LocalDate day, LocalDate until) {
    var deferred =
        Optional.ofNullable(
            the.law()
                .on(the.law().of(the.act(), Language.ENG, Map.of()), day)
                .deferredApplication());
    assertThat(deferred)
        .as(day.toString())
        .map(DeferredApplication::inFull)
        .map(ActDate::date)
        .hasValue(until);
    assertThat(deferred).as(day.toString()).map(DeferredApplication::partial).hasValue(false);
  }

  @Then("on {day}, the act has a deferred application in part: it applies in full from {day}")
  public void partial(LocalDate day, LocalDate until) {
    var deferred =
        Optional.ofNullable(
            the.law()
                .on(the.law().of(the.act(), Language.ENG, Map.of()), day)
                .deferredApplication());
    assertThat(deferred).as(day.toString()).map(DeferredApplication::day).hasValue(until);
    assertThat(deferred).as(day.toString()).map(DeferredApplication::partial).hasValue(true);
  }

  @Then("in {language}, no act made the text of {day}")
  public void madeByNone(Language language, LocalDate day) {
    assertThat(
            madeBy.answer(
                new TheTextAndTheLawOnADay.TheActsThatMadeATextInTheLanguage.Facts(
                    the.act(), version(day), language)))
        .isEmpty();
  }

  @Then("in {language}, these acts made the text of {day}: {acts}")
  public void madeBy(Language language, LocalDate day, List<ActIdentifier> acts) {
    assertThat(
            madeBy.answer(
                new TheTextAndTheLawOnADay.TheActsThatMadeATextInTheLanguage.Facts(
                    the.act(), version(day), language)))
        .containsExactlyElementsOf(acts);
  }

  @Then("on {day}, the text is not the law for {acts}")
  public void notTheLaw(LocalDate day, List<ActIdentifier> acts) {
    assertThat(notTheLaw(day)).containsExactlyElementsOf(acts);
  }

  /**
   * Returns the acts for which the text of {@code day} is not the law: the act itself while its
   * application is deferred, then the acts of the divergences of the day.
   */
  private List<ActIdentifier> notTheLaw(LocalDate day) {
    return the.law().on(the.lawOverTime(), day).notTheLaw().acts(the.act().id());
  }

  @Then("on {day}, the text is the law")
  public void theLaw(LocalDate day) {
    assertThat(notTheLaw(day)).isEmpty();
  }

  private boolean on(LocalDate day, ActIdentifier act) {
    return the.law().on(the.lawOverTime(), day).divergences().stream()
        .anyMatch(each -> each.act().equals(act));
  }

  private Divergence the(ActIdentifier act) {
    var found = divergencesOf(act);
    assertThat(found).as("the divergences of %s", citations.cited(act)).hasSize(1);
    return found.getFirst();
  }

  private List<Divergence> divergencesOf(ActIdentifier act) {
    return the.lawOverTime().divergences().stream().filter(each -> each.act().equals(act)).toList();
  }

  private List<String> places() {
    var found = Objects.requireNonNull(divergence, "No divergence: name the divergence first");
    return found.places().stream().map(each -> each.place().words()).toList();
  }
}
