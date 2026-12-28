// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.DatesOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheDatesTheOriginalTextShows;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * The steps of the rules of the versions of an act: its timeline in a language, as {@link
 * TheVersions#in(Act, Language)} gives it, version by version from the first, or none; and today,
 * by a clock that shows a time in UTC; and what a version tells of the days from which the act
 * applies ({@link DatesOfAnAct#originalTextShows}).
 */
public class VersionsSteps {
  private final TheAct the;
  private final TheVersions theVersions;
  private final DatesOfAnAct dates;
  private List<Version> versions = List.of();
  private int at;
  private @Nullable LocalDate today;
  private @Nullable Version shown;

  public VersionsSteps(TheAct the, TheVersions theVersions, DatesOfAnAct dates) {
    this.the = the;
    this.theVersions = theVersions;
    this.dates = dates;
  }

  @Then("in {language}, the first version is the original text of {day}")
  public void first(Language language, LocalDate day) {
    versions = theVersions.in(the.act(), language).orElseThrow().versions();
    at = 0;
    assertThat(versions).as("the versions").isNotEmpty();
    assertThat(versions.getFirst().kind()).as("the first version").isEqualTo(Version.Kind.ORIGINAL);
    assertThat(versions.getFirst().date()).as("the first version").isEqualTo(day);
  }

  @Then("in {language}, the first version is the consolidation of {day}")
  public void firstConsolidation(Language language, LocalDate day) {
    versions = theVersions.in(the.act(), language).orElseThrow().versions();
    at = 0;
    assertThat(versions).as("the versions").isNotEmpty();
    assertThat(versions.getFirst().kind())
        .as("the first version")
        .isEqualTo(Version.Kind.CONSOLIDATED);
    assertThat(versions.getFirst().date()).as("the first version").isEqualTo(day);
  }

  @Then("the act has no original text")
  public void noOriginal() {
    assertThat(the.act().timeline().versions()).noneMatch(v -> v.kind() == Version.Kind.ORIGINAL);
  }

  @Then("in {language}, on {day} the reader gets the consolidation of {day}")
  public void versionOn(Language language, LocalDate day, LocalDate start) {
    shown = theVersions.applicableOn(the.act().timeline(), day, language).orElseThrow();
    assertThat(shown.kind()).as("the version on %s", day).isEqualTo(Version.Kind.CONSOLIDATED);
    assertThat(shown.date()).as("the version on %s", day).isEqualTo(start);
  }

  @Then("that version has no {language} text")
  public void noText(Language language) {
    assertThat(Objects.requireNonNull(shown, "no version given").languages())
        .doesNotContain(language);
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

  @Then(
      "the original text of {day} tells that the act applies in part from {day}, and in full from"
          + " {day}")
  public void tellsInPart(LocalDate day, LocalDate from, LocalDate inFull) {
    assertThat(tells(Version.Kind.ORIGINAL, day))
        .hasValue(new TheDatesTheOriginalTextShows.Shown(from, true, inFull));
  }

  @Then("the original text of {day} tells that the act applies in part from {day}")
  public void tellsOnlyInPart(LocalDate day, LocalDate from) {
    assertThat(tells(Version.Kind.ORIGINAL, day))
        .hasValue(new TheDatesTheOriginalTextShows.Shown(from, true, null));
  }

  @Then("the original text of {day} tells that the act applies from {day}")
  public void tellsFrom(LocalDate day, LocalDate from) {
    assertThat(tells(Version.Kind.ORIGINAL, day))
        .hasValue(new TheDatesTheOriginalTextShows.Shown(from, false, null));
  }

  @Then("the original text of {day} tells no day from which the act applies")
  public void originalTellsNothing(LocalDate day) {
    assertThat(tells(Version.Kind.ORIGINAL, day)).isEmpty();
  }

  @Then("the consolidation of {day} tells no day from which the act applies")
  public void consolidationTellsNothing(LocalDate day) {
    assertThat(tells(Version.Kind.CONSOLIDATED, day)).isEmpty();
  }

  /** Returns what the version of {@code kind} that starts on {@code day} tells. */
  private Optional<TheDatesTheOriginalTextShows.Shown> tells(Version.Kind kind, LocalDate day) {
    var version =
        the.act().timeline().versions().stream()
            .filter(each -> each.kind() == kind && each.date().equals(day))
            .findFirst()
            .orElseThrow(() -> new AssertionError("No " + kind + " of " + day));
    return dates.originalTextShows(the.act(), version);
  }
}
