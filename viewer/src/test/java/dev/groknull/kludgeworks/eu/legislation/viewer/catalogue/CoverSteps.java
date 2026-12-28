// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import io.cucumber.java.en.Then;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * The steps of what a comparison covers: its two versions, the version of a day in a language, and
 * the acts between its versions. The timeline is the act's in English.
 */
public class CoverSteps {
  private final TheAct the;
  private final TheVersions versions;

  public CoverSteps(TheAct the, TheVersions versions) {
    this.the = the;
    this.versions = versions;
  }

  private Timeline english() {
    return versions.in(the.act(), Language.ENG).orElseThrow();
  }

  @Then("a comparison is of the versions of {day} and of {day}")
  public void canonical(LocalDate from, LocalDate to) {
    var two = versions.versionsStartingOn(english(), from, to).orElseThrow();
    assertThat(List.of(two.from().date(), two.to().date())).containsExactly(from, to);
  }

  @Then("no comparison is at {day} and {day}")
  public void notCanonical(LocalDate from, LocalDate to) {
    assertThat(versions.versionsStartingOn(english(), from, to)).isEmpty();
  }

  @Then("in {language}, the version of {day} is the original text")
  public void original(Language language, LocalDate day) {
    var version = versions.applicableOn(the.act().timeline(), day, language).orElseThrow();
    assertThat(version.kind()).isEqualTo(Version.Kind.ORIGINAL);
    assertThat(version.languages()).contains(language);
  }

  @Then("in {language}, the version of {day} is the consolidation")
  public void consolidation(Language language, LocalDate day) {
    var version = versions.applicableOn(the.act().timeline(), day, language).orElseThrow();
    assertThat(version.kind()).isEqualTo(Version.Kind.CONSOLIDATED);
    assertThat(version.languages()).contains(language);
  }

  @Then("Cellar lists {acts} for the version of {day}")
  public void listed(List<ActIdentifier> acts, LocalDate day) {
    assertThat(english().startingOn(day).orElseThrow().integrates())
        .containsExactlyElementsOf(acts);
  }

  @Then("the version of {day} includes {acts}")
  public void includes(LocalDate day, List<ActIdentifier> acts) {
    var timeline = english();
    assertThat(
            versions.inclusions(timeline, the.texts()).of(timeline.startingOn(day).orElseThrow()))
        .containsExactlyElementsOf(acts);
  }

  @Then("Cellar's list for the version of {day} has {act}")
  public void listedHas(LocalDate day, ActIdentifier act) {
    assertThat(english().startingOn(day).orElseThrow().integrates()).contains(act);
  }

  @Then("the text of {day} names {act}")
  public void names(LocalDate day, ActIdentifier act) {
    var text = Objects.requireNonNull(the.texts().get(english().startingOn(day).orElseThrow()));
    assertThat(text.names(act)).isTrue();
  }

  @Then("the version of {day} includes {act} one time")
  public void includesOnce(LocalDate day, ActIdentifier act) {
    assertThat(included(day)).containsOnlyOnce(act);
  }

  @Then("the version of {day} does not include {act}")
  public void doesNotInclude(LocalDate day, ActIdentifier act) {
    assertThat(included(day)).doesNotContain(act);
  }

  private List<ActIdentifier> included(LocalDate day) {
    var timeline = english();
    return versions.inclusions(timeline, the.texts()).of(timeline.startingOn(day).orElseThrow());
  }

  @Then("the text of {day} tags {act} only at deleted provisions that it keeps")
  public void tagsOnlyDeleted(LocalDate day, ActIdentifier act) {
    var text = Objects.requireNonNull(the.texts().get(english().startingOn(day).orElseThrow()));
    assertThat(text.occurrencesOf(act)).isEmpty();
    assertThat(text.deletedOccurrencesOf(act)).isNotEmpty();
    assertThat(text.names(act)).isTrue();
  }

  @Then("the acts between the versions of {day} and of {day} include {acts}")
  public void between(LocalDate from, LocalDate to, List<ActIdentifier> acts) {
    assertThat(betweenActs(from, to)).containsAll(acts);
  }

  @Then("the acts between the versions of {day} and of {day} have this order: {acts}")
  public void betweenInOrder(LocalDate from, LocalDate to, List<ActIdentifier> acts) {
    assertThat(betweenActs(from, to)).containsSubsequence(acts);
  }

  @Then("the acts between the versions of {day} and of {day} do not include {acts}")
  public void notBetween(LocalDate from, LocalDate to, List<ActIdentifier> acts) {
    assertThat(betweenActs(from, to)).doesNotContainAnyElementsOf(acts);
  }

  @Then("a comparison of the versions of {day} and of {day} can show the changes of {act} only")
  public void oneAct(LocalDate from, LocalDate to, ActIdentifier act) {
    assertThat(oneBetween(from, to, act)).isTrue();
  }

  @Then("a comparison of the versions of {day} and of {day} cannot show the changes of {act} only")
  public void notOneAct(LocalDate from, LocalDate to, ActIdentifier act) {
    assertThat(oneBetween(from, to, act)).isFalse();
  }

  private boolean oneBetween(LocalDate from, LocalDate to, ActIdentifier act) {
    var timeline = english();
    return versions
        .oneBetween(
            versions.inclusions(timeline, the.texts()),
            timeline.startingOn(from).orElseThrow(),
            timeline.startingOn(to).orElseThrow(),
            act.celex())
        .isPresent();
  }

  private List<ActIdentifier> betweenActs(LocalDate from, LocalDate to) {
    var timeline = english();
    return List.copyOf(
        versions.between(
            versions.inclusions(timeline, the.texts()),
            timeline.startingOn(from).orElseThrow(),
            timeline.startingOn(to).orElseThrow()));
  }
}
