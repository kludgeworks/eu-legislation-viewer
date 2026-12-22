// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * The steps of the rules of the versions of an act: its timeline in a language, as {@link
 * TheVersions#in(Act, Language)} gives it, version by version from the first, or none; and today,
 * by a clock that shows a time in UTC.
 */
public class VersionsSteps {
  private final TheAct the;
  private final TheVersions theVersions;
  private List<Version> versions = List.of();
  private int at;
  private @Nullable LocalDate today;

  public VersionsSteps(TheAct the, TheVersions theVersions) {
    this.the = the;
    this.theVersions = theVersions;
  }

  @Then("in {language}, the first version is the original text of {day}")
  public void first(Language language, LocalDate day) {
    versions = theVersions.in(the.act(), language).orElseThrow().versions();
    at = 0;
    assertThat(versions).as("the versions").isNotEmpty();
    assertThat(versions.getFirst().kind()).as("the first version").isEqualTo(Version.Kind.ORIGINAL);
    assertThat(versions.getFirst().date()).as("the first version").isEqualTo(day);
  }

  @Then("in {language}, the act has no version")
  public void none(Language language) {
    assertThat(theVersions.in(the.act(), language)).as("the versions in %s", language).isEmpty();
  }

  @Then("the next version is the consolidation of {day}")
  public void next(LocalDate day) {
    at++;
    assertThat(versions).size().as("a version after version %d", at).isGreaterThan(at);
    var version = versions.get(at);
    assertThat(version.kind()).as("version %d", at).isEqualTo(Version.Kind.CONSOLIDATED);
    assertThat(version.date()).as("version %d", at).isEqualTo(day);
  }

  @When("the clock shows {word} UTC on {day}")
  public void clock(String time, LocalDate day) {
    var instant = day.atTime(LocalTime.parse(time)).toInstant(ZoneOffset.UTC);
    today = theVersions.today(instant);
  }

  @Then("today is {day}")
  public void today(LocalDate day) {
    assertThat(today).isEqualTo(day);
  }
}
