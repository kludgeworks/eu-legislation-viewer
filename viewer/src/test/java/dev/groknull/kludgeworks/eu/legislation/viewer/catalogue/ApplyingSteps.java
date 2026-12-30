// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.ADateCheckedAgainstTheText;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.ADayTheActCanApplyFrom;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.Citations;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.DatesOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.WhenAnActApplies;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.WhenAnActApplies.ACorrectedDateMovesItsAmendments;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.WhenAnActApplies.EnactedDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.WholeActAppliesFrom;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * The steps of the rules of when an act applies: how the dates are read from Cellar, the day from
 * which a whole act applies ({@link WholeActAppliesFrom}), the days from which a provision can
 * apply ({@link ADayTheActCanApplyFrom}), and the dates that a later act amended ({@link
 * ActDate.Clause#amendedBy}) or set ({@link ActDate.Clause#setBy}). They read the dates of the act
 * of the scenario ({@link TheAct}).
 */
public class ApplyingSteps {
  private final TheAct the;
  private final DatesOfAnAct dates;
  private final Citations citations;
  private @Nullable ActIdentifier changed;
  private Set<LocalDate> placeDays = Set.of();
  private @Nullable ActDate rawDate;
  private @Nullable LocalDate publishedDay;
  private @Nullable ActDate resolvedDate;
  private @Nullable LocalDate amendmentsDay;
  private List<LocalDate> checkedDays = List.of();

  public ApplyingSteps(TheAct the, DatesOfAnAct dates, Citations citations) {
    this.citations = citations;
    this.the = the;
    this.dates = dates;
  }

  @Then("{act} applies from {day}")
  public void appliesFrom(ActIdentifier act, LocalDate day) {
    assertThat(the.dated(act).appliesFrom().from().map(ActDate::date))
        .as(citations.cited(act))
        .hasValue(day);
  }

  @Then("{act} has no day from which the whole act applies")
  public void noDay(ActIdentifier act) {
    assertThat(the.dated(act).appliesFrom().from().map(ActDate::date))
        .as(citations.cited(act))
        .isEmpty();
  }

  @Then("no date of {act} tells from which day the whole act applies")
  public void noDateTells(ActIdentifier act) {
    assertThat(the.dated(act).appliesFrom())
        .as(citations.cited(act))
        .isInstanceOfSatisfying(
            WhenAnActApplies.WholeAct.NotKnown.class,
            unknown -> assertThat(unknown.dates()).isEmpty());
  }

  @Then("{act} has a date of application on {day}")
  public void application(ActIdentifier act, LocalDate day) {
    assertThat(the.act().dates().datesOf(act))
        .as(citations.cited(act))
        .anySatisfy(date -> {
          assertThat(date.kind()).isEqualTo(ActDate.Kind.APPLICATION);
          assertThat(date.date()).isEqualTo(day);
          assertThat(date.forPart()).isFalse();
        });
  }

  @Then("Cellar has no dates of {act}")
  public void noDates(ActIdentifier act) {
    assertThat(the.act().dates().datesOf(act)).as(citations.cited(act)).isEmpty();
  }

  @Then("{act} has no date on {day}")
  public void noDate(ActIdentifier act, LocalDate day) {
    assertThat(the.act().dates().datesOf(act))
        .as(citations.cited(act))
        .noneMatch(date -> day.equals(date.date()));
  }

  @Then("the date of {act} on {day} is {int} days after its {word}")
  public void daysAfter(ActIdentifier act, LocalDate day, int days, String anchor) {
    assertThat(datesOn(act, day))
        .anySatisfy(date -> {
          assertThat(date.clause().from()).isEqualTo(anchor(anchor));
          assertThat(date.clause().days()).isEqualTo(days);
        });
  }

  @Then("the date of {act} on {day} is on the day of its {word}")
  public void onTheDayOf(ActIdentifier act, LocalDate day, String anchor) {
    assertThat(datesOn(act, day))
        .anySatisfy(date -> {
          assertThat(date.clause().from()).isEqualTo(anchor(anchor));
          assertThat(date.clause().days()).isNull();
        });
  }

  /**
   * Returns the day that a date counts from, by its name in a step: publication or notification.
   */
  private static ActDate.Anchor anchor(String name) {
    return ActDate.Anchor.valueOf(name.toUpperCase(Locale.ROOT));
  }

  @Then("{string} set(s) a date of {act}")
  public void setByProvisions(String provisions, ActIdentifier act) {
    assertThat(the.act().dates().datesOf(act))
        .as(citations.cited(act))
        .anySatisfy(date -> assertThat(cited(date.clause().provisions())).isEqualTo(provisions));
  }

  @Then("a date of {act} names {string}")
  public void namesProvision(ActIdentifier act, String provision) {
    assertThat(the.act().dates().datesOf(act))
        .as(citations.cited(act))
        .anySatisfy(date ->
            assertThat(date.clause().provisions())
                .extracting(ActDate.Provision::cited)
                .contains(provision));
  }

  /** Returns how a step cites provisions: "Article 2", or "Article 2 and Article 3". */
  private static String cited(List<ActDate.Provision> provisions) {
    var names = new ArrayList<>(provisions.stream().map(ActDate.Provision::cited).toList());
    if (names.size() < 2) {
      return String.join("", names);
    }
    var last = names.removeLast();
    return String.join(", ", names) + " and " + last;
  }

  @Then("{act} applies provisionally from {day}")
  public void provisionally(ActIdentifier act, LocalDate day) {
    provisionally(act, day, false);
  }

  private void provisionally(ActIdentifier act, LocalDate day, boolean forPart) {
    assertThat(the.act().dates().datesOf(act))
        .as(citations.cited(act))
        .anySatisfy(date -> {
          assertThat(date.kind()).isEqualTo(ActDate.Kind.APPLICATION);
          assertThat(date.date()).isEqualTo(day);
          assertThat(date.provisional()).isTrue();
          assertThat(date.forPart()).isEqualTo(forPart);
        });
  }

  @Then("a part of {act} applies provisionally from {day}")
  public void partProvisionally(ActIdentifier act, LocalDate day) {
    provisionally(act, day, true);
  }

  @Then("{act} has no date for a part")
  public void noDateForAPart(ActIdentifier act) {
    assertThat(the.act().dates().datesOf(act)).as(citations.cited(act)).noneMatch(ActDate::forPart);
  }

  @Then("{act} has a date for a part on {day}")
  public void forPart(ActIdentifier act, LocalDate day) {
    assertThat(the.act().dates().datesOf(act))
        .as(citations.cited(act))
        .anySatisfy(date -> {
          assertThat(date.date()).isEqualTo(day);
          assertThat(date.forPart()).isTrue();
        });
  }

  @Then("the Member States apply {act} from {days}")
  public void memberStates(ActIdentifier act, List<LocalDate> days) {
    assertThat(
            the.act().dates().datesOf(act).stream()
                .filter(date -> date.kind() == ActDate.Kind.TRANSPOSITION)
                .map(ActDate::date)
                .filter(Objects::nonNull)
                .distinct())
        .as(citations.cited(act))
        .containsExactlyInAnyOrderElementsOf(days);
  }

  @Then("the only date of {act} is its entry into force, on {day}")
  public void onlyEntryIntoForce(ActIdentifier act, LocalDate day) {
    assertThat(the.act().dates().datesOf(act))
        .as(citations.cited(act))
        .singleElement()
        .satisfies(date -> {
          assertThat(date.kind()).isEqualTo(ActDate.Kind.ENTRY_INTO_FORCE);
          assertThat(date.date()).isEqualTo(day);
        });
  }

  @Then("the date of application of {act} is a placeholder")
  public void placeholder(ActIdentifier act) {
    assertThat(the.act().dates().datesOf(act))
        .as(citations.cited(act))
        .anySatisfy(date -> {
          assertThat(date.kind()).isNotEqualTo(ActDate.Kind.ENTRY_INTO_FORCE);
          assertThat(date.date()).isNull();
        });
  }

  @Then("a provision of {act} can apply from {day}")
  public void canApply(ActIdentifier act, LocalDate day) {
    assertThat(the.dated(act).canApplyFrom().contains(day))
        .as("%s on %s", citations.cited(act), day)
        .isTrue();
  }

  @Then("a provision of {act} cannot apply from {day}")
  public void cannotApply(ActIdentifier act, LocalDate day) {
    assertThat(the.dated(act).canApplyFrom().contains(day))
        .as("%s on %s", citations.cited(act), day)
        .isFalse();
  }

  @Then("Cellar says that {act} is in force")
  public void inForce(ActIdentifier act) {
    assertThat(the.act().id()).isEqualTo(act);
    assertThat(the.act().inForce()).as(citations.cited(act)).isTrue();
  }

  @Then("{act} has no end of validity")
  public void noEnd(ActIdentifier act) {
    assertThat(the.act().id()).isEqualTo(act);
    assertThat(the.act().endOfValidity()).as(citations.cited(act)).isNull();
  }

  @Then("{act} enters into force on {day}")
  public void entersIntoForce(ActIdentifier act, LocalDate day) {
    assertThat(the.act().dates().entryIntoForce(act)).as(citations.cited(act)).hasValue(day);
  }

  @Then("the date of {act} of {day} names {act} as the act that amended it")
  public void amendedBy(ActIdentifier act, LocalDate day, ActIdentifier later) {
    assertThat(datesOn(act, day))
        .allSatisfy(date -> {
          assertThat(date.clause().amendedBy()).containsExactly(later);
          assertThat(date.clause().setBy()).isEmpty();
        });
  }

  @Then("the date of {act} of {day} names {act} as the act that set its day")
  public void setBy(ActIdentifier act, LocalDate day, ActIdentifier later) {
    assertThat(datesOn(act, day))
        .allSatisfy(date -> {
          assertThat(date.clause().setBy()).containsExactly(later);
          assertThat(date.clause().amendedBy()).isEmpty();
        });
  }

  /** Returns the dates of {@code act} on {@code day}. There is at least one. */
  private List<ActDate> datesOn(ActIdentifier act, LocalDate day) {
    var dates =
        the.act().dates().datesOf(act).stream().filter(date -> day.equals(date.date())).toList();
    assertThat(dates).as("the dates of %s on %s", citations.cited(act), day).isNotEmpty();
    return dates;
  }

  @Given("Cellar dates a change of {act} at its place from {day}")
  public void cellarDay(ActIdentifier act, LocalDate day) {
    changed = act;
    placeDays = Set.of(day);
  }

  @Then("a change of {act} applies from a day that {word} {int} of {act} sets")
  public void changeAppliesFromADaySetBy(
      ActIdentifier act, String type, int number, ActIdentifier setting) {
    assertThat(act).isEqualTo(setting);
    assertThat(applying(act, Set.of()))
        .isInstanceOfSatisfying(
            Applying.SetBy.class,
            setBy ->
                assertThat(setBy.dates())
                    .flatExtracting(date -> date.clause().provisions())
                    .extracting(ActDate.Provision::cited)
                    .containsOnly(type + " " + number));
  }

  @Then("a change of {act} applies from {day}, its entry into force")
  public void changeAppliesFromItsEntryIntoForce(ActIdentifier act, LocalDate day) {
    assertThat(applying(act, Set.of()))
        .isInstanceOfSatisfying(
            Applying.From.class,
            from -> {
              assertThat(from.day()).isEqualTo(day);
              assertThat(from.entryIntoForce()).as("only its entry into force").isTrue();
            });
  }

  @Then("a change of {act} is in force from {day}, and the data does not say from when it applies")
  public void changeIsInForce(ActIdentifier act, LocalDate day) {
    assertThat(applying(act, Set.of()))
        .isInstanceOfSatisfying(
            Applying.InForce.class, inForce -> assertThat(inForce.day()).isEqualTo(day));
  }

  @Then("a change of {act} applies from {day}")
  public void changeAppliesFrom(ActIdentifier act, LocalDate day) {
    appliesFromADay(applying(act, Set.of()), day);
  }

  @Then("that change applies from {day}")
  public void thatChangeAppliesFrom(LocalDate day) {
    appliesFromADay(applying(Objects.requireNonNull(changed, "no change given"), placeDays), day);
  }

  @Then("the change of {act} at {place} applies from {day}")
  public void changeAtAPlaceAppliesFrom(ActIdentifier act, Place place, LocalDate day) {
    var days = ActDates.days(the.change(act, place));
    appliesFromADay(applying(act, days), day);
    assertThat(dates.changeAppliesFrom(the.act().dates(), act, days)).hasValue(day);
  }

  @Then("the date of the change of {act} at {place} has no clause")
  public void dateOfAChangeAtAPlaceHasNoClause(ActIdentifier act, Place place) {
    assertThat(applying(act, ActDates.days(the.change(act, place))).dates())
        .as("the dates that have the clause")
        .isEmpty();
  }

  @Then("a change of {act} with the days {days} at its place has no day from which it applies")
  public void noDayFromPlaceDays(ActIdentifier act, List<LocalDate> days) {
    assertThat(dates.applying(the.dated(act), Set.copyOf(days))).isEmpty();
  }

  @Then("that change applies from more than one day")
  public void thatChangeAppliesFromMoreThanOneDay(List<Applying.Start> starts) {
    assertThat(applying(Objects.requireNonNull(changed, "no change given"), placeDays))
        .isInstanceOfSatisfying(
            Applying.FromMoreThanOneDay.class,
            parts -> assertThat(parts.starts()).containsExactlyElementsOf(starts));
  }

  private static void appliesFromADay(Applying applying, LocalDate day) {
    assertThat(applying)
        .isInstanceOfSatisfying(
            Applying.From.class,
            from -> {
              assertThat(from.day()).isEqualTo(day);
              assertThat(from.entryIntoForce()).as("only its entry into force").isFalse();
            });
  }

  /**
   * Returns when a change of {@code act} applies, as its dates tell. {@code days} are the days that
   * Cellar gives for the change at its place.
   */
  private Applying applying(ActIdentifier act, Set<LocalDate> days) {
    var applying = dates.applying(the.dated(act), days);
    assertThat(applying).as("when a change of %s applies", citations.cited(act)).isPresent();
    return applying.orElseThrow();
  }

  @Then("Cellar dates {int} changes of {act} from {day}")
  public void cellarDatesChanges(int count, ActIdentifier act, LocalDate day) {
    var answer = RecordedActs.answer("amendments-" + the.act().id().celex() + ".json");
    assertThat(answer.rows())
        .filteredOn(row -> row.get("subject").equals(act.celex()))
        .as("Cellar's changes of %s", citations.cited(act))
        .hasSize(count)
        .allMatch(row -> row.find("from").map(LocalDate::parse).orElseThrow().equals(day));
  }

  @Then("the {int} changes of {act} apply from {day}")
  public void changesApplyFrom(int count, ActIdentifier act, LocalDate day) {
    assertThat(the.act().amendments())
        .filteredOn(each -> each.act().equals(act))
        .as("the changes of %s", citations.cited(act))
        .hasSize(count)
        .allMatch(each -> day.equals(each.from()));
  }

  @Given("Cellar dates the amendments of an act from {day}")
  public void amendmentsFrom(LocalDate day) {
    amendmentsDay = day;
  }

  @Given("the check against the text gives {days} for the dates of the act on that day")
  public void checkedDays(List<LocalDate> days) {
    checkedDays = List.copyOf(days);
  }

  @Then("the amendments apply from {day}")
  public void amendmentsApplyFrom(LocalDate day) {
    assertThat(
            new ACorrectedDateMovesItsAmendments(
                    Objects.requireNonNull(amendmentsDay, "no day of the amendments given"),
                    Set.copyOf(checkedDays))
                .answer())
        .isEqualTo(day);
  }

  @Given("Cellar gives {day} for {int} day(s) after publication on {day}")
  public void cellarPublicationDate(LocalDate day, int days, LocalDate published) {
    this.rawDate =
        new ActDate(
            day,
            ActDate.Kind.ENTRY_INTO_FORCE,
            false,
            new ActDate.Clause(
                ActDate.Anchor.PUBLICATION,
                days,
                List.of(),
                List.of(),
                List.of(),
                "DATPUB +" + days));
    this.publishedDay = published;
  }

  @Given("the enacted text gives {int} day(s) after publication")
  public void enactedDaysAfterPublication(int days) {
    this.resolvedDate = checked(new EnactedDate.OnPublication(days));
  }

  @Given("the enacted text gives the fixed date {day}")
  public void enactedFixedDate(LocalDate day) {
    this.resolvedDate = checked(new EnactedDate.Fixed(day));
  }

  @Given("the enacted text gives no known rule")
  public void enactedUnknown() {
    this.resolvedDate = checked(new EnactedDate.Unknown());
  }

  /**
   * Returns the date of the scenario, checked against {@code enacted}. The date stays if the rule
   * gives no answer.
   */
  private ActDate checked(EnactedDate enacted) {
    var date = Objects.requireNonNull(rawDate);
    return new ADateCheckedAgainstTheText(date, publishedDay, () -> enacted).answer().orElse(date);
  }

  @Then("the date stays {day} from cellar, and the viewer does not read the enacted text")
  public void notChecked(LocalDate day) {
    var date = Objects.requireNonNull(rawDate);
    assertThat(
            new ADateCheckedAgainstTheText(
                    date,
                    publishedDay,
                    () -> {
                      throw new AssertionError("The viewer read the enacted text");
                    })
                .answer())
        .isEmpty();
    assertThat(date.date()).isEqualTo(day);
    assertThat(date.source()).isEqualTo(ActDate.Source.CELLAR);
  }

  @Then("the resolved date is {day} from {word}")
  public void resolvedDateIs(LocalDate expectedDay, String expectedSource) {
    var actual = Objects.requireNonNull(resolvedDate);
    assertThat(actual.date()).isEqualTo(expectedDay);
    assertThat(actual.source())
        .isEqualTo(ActDate.Source.valueOf(expectedSource.toUpperCase(Locale.ROOT)));
  }
}
