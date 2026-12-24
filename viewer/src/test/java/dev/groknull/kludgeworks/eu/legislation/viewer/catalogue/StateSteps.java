// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.Citations;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.DatesOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/**
 * The steps of the rules of the state on a day: the state of an act, or of one of its changes
 * ({@link DatesOfAnAct#state}), and how an amending act stands ({@link DatesOfAnAct#amending},
 * {@link Stands#state}). The changes are those to the English text. They read the act of the
 * scenario ({@link TheAct}).
 */
public class StateSteps {
  private final TheAct the;
  private final DatesOfAnAct dates;
  private final Citations citations;
  private @Nullable Stands standing;

  public StateSteps(TheAct the, DatesOfAnAct dates, Citations citations) {
    this.citations = citations;
    this.the = the;
    this.dates = dates;
  }

  @Then("on {day}, {act} {state}")
  public void state(LocalDate day, ActIdentifier act, State state) {
    var own = the.act().id().equals(act);
    assertThat(
            (own ? dates.state(the.dated(act), the.act()) : dates.state(the.dated(act), Set.of()))
                .on(day)
                .state())
        .as("%s on %s", citations.cited(act), day)
        .isEqualTo(state);
  }

  @Then("{act} repealed {act}")
  public void repealed(ActIdentifier repealing, ActIdentifier act) {
    assertThat(the.act().id()).as("the act").isEqualTo(act);
    assertThat(the.act().repealedBy()).containsExactly(repealing);
  }

  @Then("on {day}, the change of {act} at {place} {state}")
  public void stateOfChange(LocalDate day, ActIdentifier act, Place place, State state) {
    var days = ActDates.days(the.change(act, place));
    assertThat(dates.state(the.dated(act), days).on(day).state())
        .as("%s at %s on %s", citations.cited(act), place.words(), day)
        .isEqualTo(state);
  }

  @Then("on {day}, a change of {act} for which Cellar gives no day {state}")
  public void stateOfChangeWithNoDay(LocalDate day, ActIdentifier act, State state) {
    assertThat(dates.state(the.dated(act), Set.of()).on(day).state())
        .as("a change of %s on %s", citations.cited(act), day)
        .isEqualTo(state);
  }

  @Then("Cellar gives {day} for the change of {act} at {place}")
  public void dayOfPlace(LocalDate day, ActIdentifier act, Place place) {
    assertThat(ActDates.days(the.change(act, place))).as(place.words()).containsExactly(day);
  }

  @Then("Cellar gives no day for the change of {act} at {place}")
  public void noDayOfPlace(ActIdentifier act, Place place) {
    assertThat(ActDates.days(the.change(act, place))).as(place.words()).isEmpty();
  }

  @Then("{act} applies from more than one day: {days}")
  public void parts(ActIdentifier act, List<LocalDate> days) {
    assertThat(dates.applying(the.dated(act), Set.of()))
        .get()
        .isInstanceOfSatisfying(
            Applying.FromMoreThanOneDay.class,
            parts ->
                assertThat(parts.starts().stream().map(Applying.Start::day))
                    .containsExactlyElementsOf(days));
  }

  @Then("a clause of {act} sets one more day that Cellar does not give")
  public void oneMoreDay(ActIdentifier act) {
    assertThat(dates.oneMoreDay(the.dated(act))).as(citations.cited(act)).isTrue();
  }

  @Then("no clause of {act} sets one more day that Cellar does not give")
  public void noMoreDay(ActIdentifier act) {
    assertThat(dates.oneMoreDay(the.dated(act))).as(citations.cited(act)).isFalse();
  }

  @Then("Cellar gives the entry into force of {act} on {days}")
  public void entriesIntoForce(ActIdentifier act, List<LocalDate> days) {
    assertThat(datesOfEntryIntoForce(act).map(ActDate::date))
        .containsExactlyInAnyOrderElementsOf(days);
  }

  @Then("the entry into force of {act} is a placeholder")
  public void entryIntoForcePlaceholder(ActIdentifier act) {
    assertThat(datesOfEntryIntoForce(act))
        .as(citations.cited(act))
        .anyMatch(date -> date.date() == null);
  }

  private Stream<ActDate> datesOfEntryIntoForce(ActIdentifier act) {
    return the.act().dates().datesOf(act).stream()
        .filter(date -> date.kind() == ActDate.Kind.ENTRY_INTO_FORCE);
  }

  @Then("Cellar lists no changed place for {act}")
  public void noChangedPlace(ActIdentifier act) {
    assertThat(the.changes(act, Language.ENG)).as(citations.cited(act)).isEmpty();
  }

  @When("the reader asks for the state of {act} on {day}")
  public void stands(ActIdentifier act, LocalDate day) {
    standing = the.history().amending(the.act(), act, Language.ENG).stands().on(day);
  }

  @Then(
      "{int} of its changes apply, {int} do not apply yet and {int} have a state that is not known")
  public void counts(int applies, int notApplying, int notKnown) {
    var stands = standing();
    assertThat(List.of(stands.applies(), stands.notApplying(), stands.notKnown()))
        .containsExactly(applies, notApplying, notKnown);
  }

  @Then("as a whole it {state}")
  public void whole(State state) {
    assertThat(standing().state()).isEqualTo(state);
  }

  private Stands standing() {
    return Objects.requireNonNull(standing, "No standing: ask how the act stands first");
  }
}
