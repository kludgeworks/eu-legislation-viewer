// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Inclusions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Location;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Place;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.CatalogueApis;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Applicability;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.Asking;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.WhenItApplies;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * The steps of the rules about from when a change applies, on 2015/1998 as Cellar's recorded
 * answers make it ({@link Comparing}). A step can give an amending act dates of its own, for a case
 * that the recorded acts do not have. The steps reach the domain only: {@link WhenItApplies} and
 * the catalogue's acts.
 */
public class ApplicabilitySteps {
  private final Comparing comparing;
  private final WhenItApplies whenItApplies;
  private final List<Amendment> amendments = new ArrayList<>();

  private @Nullable Applicability applicability;
  private @Nullable ActIdentifier asked;

  public ApplicabilitySteps(Comparing comparing, WhenItApplies whenItApplies) {
    this.comparing = comparing;
    this.whenItApplies = whenItApplies;
  }

  @Given("Cellar dates the change of {act} at the occurrence from {day}")
  public void cellarDay(ActIdentifier amending, LocalDate day) {
    amendments.add(
        new Amendment(
            amending,
            Location.parse("AN PO 1"),
            new Place("annex point 1"),
            Amendment.Role.REPLACEMENT,
            day,
            null,
            Set.of()));
  }

  @When("the reader asks from when the change of {act} applies")
  public void when(ActIdentifier amending) {
    asked = amending;
    applicability =
        Asking.of(
                whenItApplies,
                act(),
                Inclusions.listed(act().timeline()),
                comparing.from(),
                comparing.to(),
                amending,
                amendments,
                false)
            .orElse(null);
  }

  @Then("it applies from {day}")
  public void appliesFrom(LocalDate day) {
    assertThat(applying())
        .isInstanceOfSatisfying(Applying.From.class, from -> assertThat(from.day()).isEqualTo(day));
  }

  @Then("it applies from more than one day")
  public void appliesFromMoreThanOneDay(List<Applying.Start> starts) {
    assertThat(applying())
        .isInstanceOfSatisfying(
            Applying.FromMoreThanOneDay.class,
            parts -> assertThat(parts.starts()).containsExactlyElementsOf(starts));
  }

  @Then("it applies from a day that Cellar does not know")
  public void appliesFromADayNotKnown() {
    assertThat(applying()).isInstanceOf(Applying.SetBy.class);
  }

  @Then("{word} {int} is the clause that sets the date")
  public void clause(String type, int number) {
    assertThat(applies().clause())
        .extracting(ActDate.Provision::cited)
        .containsExactly(type + " " + number);
  }

  @Then("the sidenote says nothing of when it applies")
  public void nothing() {
    assertThat(applicability).isNull();
  }

  @Then("{act} moved the date")
  public void moved(ActIdentifier mover) {
    assertThat(applies().amendedBy()).containsExactly(mover);
  }

  @Then("no act moved the date")
  public void notMoved() {
    assertThat(applies().amendedBy()).isEmpty();
  }

  @Then("it corrects {act} from {day}")
  public void corrects(ActIdentifier corrected, LocalDate day) {
    var corrects = correction();
    assertThat(corrects.corrected()).isEqualTo(corrected);
    assertThat(corrects.from()).isEqualTo(day);
  }

  @Then("the first text between the two days that has it is of {day}")
  public void firstIn(LocalDate day) {
    assertThat(correction().firstIn()).isEqualTo(day);
  }

  @Then("the change applies from a different day than its act")
  public void apartFromADifferentDay() {
    assertThat(apartFromTheAct()).containsInstanceOf(Applying.From.class);
  }

  @Then("the change applies from more than one day, apart from its act")
  public void apartFromMoreThanOneDay() {
    assertThat(apartFromTheAct()).containsInstanceOf(Applying.FromMoreThanOneDay.class);
  }

  @Then("the change applies from a day that a clause sets, apart from its act")
  public void apartFromADayAClauseSets() {
    assertThat(apartFromTheAct()).containsInstanceOf(Applying.SetBy.class);
  }

  @Then("the change applies from no day apart from its act")
  public void notApart() {
    assertThat(apartFromTheAct()).isEmpty();
  }

  private Optional<Applying> apartFromTheAct() {
    var wholeAct =
        CatalogueApis.histories().wholeActDates(act(), Objects.requireNonNull(asked)).from();
    return whenItApplies.apart(applying(), wholeAct);
  }

  private Applicability.Applies applies() {
    assertThat(applicability).isInstanceOf(Applicability.Applies.class);
    return (Applicability.Applies) Objects.requireNonNull(applicability);
  }

  private Applying applying() {
    return applies().applying();
  }

  private Applicability.Corrects correction() {
    assertThat(applicability).isInstanceOf(Applicability.Corrects.class);
    return (Applicability.Corrects) Objects.requireNonNull(applicability);
  }

  private Act act() {
    return comparing.act();
  }
}
