// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.Citations;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.PlacesOfAText;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheHistoryOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;

/**
 * The steps of the rules of the history of an act ({@link TheHistory}). They read the act of the
 * scenario and the texts of its versions that are built ({@link TheAct}), in English unless a step
 * names the language.
 */
public class HistorySteps {
  private final TheAct the;
  private final PlacesOfAText places;
  private final TheVersions versions;
  private final Citations citations;
  private ProvisionHistory history =
      new ProvisionHistory(
          new ProvisionId.Title(), List.of(), List.of(), List.of(), List.of(), Map.of());
  private @Nullable LocalDate historyDay;
  private @Nullable LocalDate from;
  private @Nullable LocalDate to;

  public HistorySteps(TheAct the, PlacesOfAText places, TheVersions versions, Citations citations) {
    this.citations = citations;
    this.the = the;
    this.places = places;
    this.versions = versions;
  }

  @Then("the amending acts of the act in {language} are, oldest first:")
  public void amendingActs(Language language, List<String> cited) {
    var acts = cited.stream().map(Cited::act).toList();
    assertThat(the.amendingActs(language)).containsExactlyElementsOf(acts);
  }

  @Then("Cellar gives no day of publication for these acts, by their CELEX numbers:")
  public void notPublished(List<String> celexes) {
    assertThat(celexes)
        .allSatisfy(celex ->
            assertThat(TheHistoryOfAnAct.published(the.act(), new ActIdentifier(celex))).isEmpty());
  }

  @Then("the last amending acts of the act in {language} are, by their CELEX numbers:")
  public void lastAmendingActs(Language language, List<String> celexes) {
    var acts = the.amendingActs(language);
    assertThat(acts).hasSizeGreaterThan(celexes.size());
    assertThat(acts.subList(acts.size() - celexes.size(), acts.size()))
        .containsExactlyElementsOf(celexes.stream().map(ActIdentifier::new).toList());
  }

  @Then("{act} is an amending act of the act in {language}")
  public void amending(ActIdentifier act, Language language) {
    assertThat(the.amendingActs(language)).contains(act);
  }

  @Then("{act} is not an amending act of the act in {language}")
  public void notAmending(ActIdentifier act, Language language) {
    assertThat(the.amendingActs(language)).doesNotContain(act);
  }

  @Then("no version of the act is in {language}")
  public void noVersionIn(Language language) {
    assertThat(versions.versions(the.act(), language)).isEmpty();
  }

  @Then("Cellar annotates no amendment of {act}")
  public void noAmendmentOf(ActIdentifier act) {
    assertThat(the.act().amendments()).noneMatch(each -> each.act().equals(act));
  }

  @Then("no version of the act includes {act}")
  public void inNoVersion(ActIdentifier act) {
    assertThat(the.act().timeline().versions())
        .noneMatch(version -> version.integrates().contains(act));
  }

  @Then("the Official Journal published {act} on {day}")
  public void published(ActIdentifier act, LocalDate day) {
    assertThat(TheHistoryOfAnAct.published(the.act(), act)).hasValue(day);
  }

  @Then("{act} is before {act} in the amending acts of the act in {language}")
  public void before(ActIdentifier first, ActIdentifier second, Language language) {
    var acts = the.amendingActs(language);
    assertThat(acts).contains(first, second);
    assertThat(acts.indexOf(first)).isLessThan(acts.indexOf(second));
  }

  @Then("the latest text that the viewer makes is the text of {day}")
  public void latest(LocalDate day) {
    assertThat(the.latest()).hasValue(the.text(day));
  }

  @Then("{act} has {int} changes, and the first three, in the order of the text, are at:")
  public void firstInTextOrder(ActIdentifier act, int count, List<String> places) {
    assertThat(the.latest()).isPresent();
    var changes = the.changesInTextOrder(act);
    assertThat(changes).hasSize(count);
    assertThat(words(changes).subList(0, places.size())).containsExactlyElementsOf(places);
  }

  @Then("{act} has {int} changes, and the first three, in the order of the data, are at:")
  public void firstInDataOrder(ActIdentifier act, int count, List<String> places) {
    assertThat(the.latest()).isEmpty();
    var changes = the.changesInTextOrder(act);
    assertThat(changes).hasSize(count);
    assertThat(words(changes).subList(0, places.size())).containsExactlyElementsOf(places);
  }

  @Then("{act} has no changes in {language}")
  public void noChanges(ActIdentifier act, Language language) {
    assertThat(the.changes(act, language)).isEmpty();
  }

  @Then("{act} has changes in {language}")
  public void changes(ActIdentifier act, Language language) {
    assertThat(the.changes(act, language)).isNotEmpty();
  }

  @Then("in the order of the text, these changes of {act} come one after the other:")
  public void followOneAnother(ActIdentifier act, List<String> places) {
    assertThat(the.latest()).isPresent();
    var words = words(the.changesInTextOrder(act));
    assertThat(Collections.indexOfSubList(words, places))
        .as("%s in the order of the text: %s", places, words)
        .isNotNegative();
  }

  @Then("the text of {day} does not have {place}, {place} or {place}")
  public void doesNotHave(LocalDate day, Place first, Place second, Place third) {
    var occurrences = TextOccurrences.of(the.text(day).eIds());
    for (var place : List.of(first, second, third)) {
      assertThat(places.in(PlaceWords.location(place), occurrences)).as(place.words()).isEmpty();
    }
  }

  @Then("{place}, {place} and {place} are in {place} of the text of {day}")
  public void heldBy(Place first, Place second, Place third, Place holder, LocalDate day) {
    var occurrences = TextOccurrences.of(the.text(day).eIds());
    var held = places.in(PlaceWords.location(holder), occurrences).orElseThrow().eIds();
    for (var place : List.of(first, second, third)) {
      assertThat(places.around(PlaceWords.location(place), occurrences).orElseThrow().eIds())
          .as(place.words())
          .isEqualTo(held);
    }
  }

  @Then("the corrigenda of {act} in {language} are {acts}")
  public void corrigenda(ActIdentifier act, Language language, List<ActIdentifier> corrigenda) {
    assertThat(the.history().corrigendaOf(the.act(), act, language))
        .containsExactlyElementsOf(corrigenda);
  }

  @Then("the corrigenda of {act} in {language} are none")
  public void noCorrigenda(ActIdentifier act, Language language) {
    assertThat(the.history().corrigendaOf(the.act(), act, language)).isEmpty();
  }

  private Inclusions included() {
    return versions.inclusions(the.act(), Language.ENG, the.texts());
  }

  private Optional<ActOverTime.AmendmentStart> textsOf(ActIdentifier act) {
    var facts = included();
    return the.history().firstTextOf(act, facts, facts.timeline().versions());
  }

  @Then("the first text of {act} is the text of {day}")
  public void firstText(ActIdentifier act, LocalDate first) {
    assertThat(textsOf(act))
        .hasValueSatisfying(pair -> assertThat(pair.first().date()).isEqualTo(first));
  }

  @Then("the earlier text of {act} is the text of {day}")
  public void earlierText(ActIdentifier act, LocalDate earlier) {
    Optional<Version> earlierText = textsOf(act).map(ActOverTime.AmendmentStart::earlier);
    assertThat(earlierText).map(Version::date).hasValue(earlier);
  }

  @Then("the earlier text of {act} is the act as adopted")
  public void earlierAdopted(ActIdentifier act) {
    Optional<Version> earlierText = textsOf(act).map(ActOverTime.AmendmentStart::earlier);
    assertThat(earlierText).map(Version::kind).hasValue(Version.Kind.ORIGINAL);
  }

  @Then("{act} has no earlier text")
  public void noEarlierText(ActIdentifier act) {
    assertThat(textsOf(act).map(ActOverTime.AmendmentStart::earlier)).isEmpty();
  }

  @Then("the last amending act in a text is {act}")
  public void lastInAText(ActIdentifier act) {
    assertThat(the.history().lastAmendingAct(the.act(), Language.ENG, the.texts())).isEqualTo(act);
  }

  @Then("the last amending act in a text is the act as adopted")
  public void lastInATextIsAdopted() {
    assertThat(the.history().lastAmendingAct(the.act(), Language.ENG, the.texts()))
        .isEqualTo(the.act().id());
  }

  @Then("the text of the act as adopted is the text of {day}")
  public void textAsAdopted(LocalDate day) {
    assertThat(the.history().textAfter(the.act(), the.act().id(), included()))
        .hasValueSatisfying(start -> {
          assertThat(start.first().date()).isEqualTo(day);
          assertThat(start.earlier()).isNull();
        });
  }

  @Then("the act has no text as adopted")
  public void noTextAsAdopted() {
    assertThat(the.history().textAfter(the.act(), the.act().id(), included())).isEmpty();
  }

  @Then("{act} has no first text")
  public void noFirstText(ActIdentifier act) {
    assertThat(textsOf(act)).isEmpty();
  }

  @Then("the occurrences of the change of {act} at {place} are {place} of the first text of {act}")
  public void occurrences(ActIdentifier act, Place place, Place occurrence, ActIdentifier of) {
    assertThat(of).isEqualTo(act);
    var pair = textsOf(act).orElseThrow();
    var first = the.text(pair.first().date());
    assertThat(occurrencesOf(act, place)).containsExactlyElementsOf(eIds(occurrence, first));
  }

  @Then(
      "the occurrences of the change of {act} at {place} are {place} of the text before the first"
          + " text of {act}")
  public void occurrencesBefore(
      ActIdentifier act, Place place, Place occurrence, ActIdentifier of) {
    assertThat(of).isEqualTo(act);
    var pair = textsOf(act).orElseThrow();
    var first = the.text(pair.first().date());
    var earlier = the.text(Objects.requireNonNull(pair.earlier()).date());
    assertThat(places.in(PlaceWords.location(place), TextOccurrences.of(first.eIds())))
        .as("%s in the first text", place.words())
        .isEmpty();
    assertThat(occurrencesOf(act, place)).containsExactlyElementsOf(eIds(occurrence, earlier));
  }

  @Then("the change of {act} at {place} has no occurrences")
  public void noOccurrences(ActIdentifier act, Place place) {
    assertThat(occurrencesOf(act, place)).isEmpty();
  }

  /** Returns the occurrences of the one change of {@code act} at {@code place}. */
  private List<String> occurrencesOf(ActIdentifier act, Place place) {
    var pair = textsOf(act).orElseThrow();
    var first = the.text(pair.first().date());
    var earlier = the.text(Objects.requireNonNull(pair.earlier()).date());
    var changes =
        the.changes(act, Language.ENG).stream()
            .filter(each -> each.place().words().equals(place.words()))
            .toList();
    assertThat(changes).as("%s at %s", citations.cited(act), place.words()).hasSize(1);
    return the.history().occurrencesOf(changes.getFirst(), first, earlier);
  }

  private List<String> eIds(Place occurrence, TextTags text) {
    return places
        .in(PlaceWords.location(occurrence), TextOccurrences.of(text.eIds()))
        .orElseThrow(() -> new AssertionError("No " + occurrence.words() + " in the text"))
        .eIds();
  }

  @Then("the other acts of the first version with {act} are {acts}")
  public void others(ActIdentifier act, List<ActIdentifier> others) {
    assertThat(
            the.history()
                .otherActsOf(
                    act, textsOf(act).map(pair -> included().of(pair.first())).orElseGet(List::of)))
        .containsExactlyElementsOf(others);
  }

  @Then("the other acts of the first version with {act} are none")
  public void noOthers(ActIdentifier act) {
    assertThat(
            the.history()
                .otherActsOf(
                    act, textsOf(act).map(pair -> included().of(pair.first())).orElseGet(List::of)))
        .isEmpty();
  }

  @Then("the first version with {act} is the version of {day}")
  public void firstVersion(ActIdentifier act, LocalDate day) {
    assertThat(textsOf(act).map(pair -> pair.first().date())).hasValue(day);
  }

  @Then("in the text of {day}, the acts that changed {place} are, newest first, {acts}")
  public void history(LocalDate day, Place place, List<ActIdentifier> acts) {
    history = historyOf(day, place);
    assertThat(history.acts()).containsExactlyElementsOf(acts);
  }

  @Then("in the text of {day}, the acts that changed the deleted {place} are, newest first, {acts}")
  public void historyOfADeletedProvision(LocalDate day, Place place, List<ActIdentifier> acts) {
    history = historyOf(day, new ProvisionId.Deleted(occurrence(day, place)));
    assertThat(history.acts()).containsExactlyElementsOf(acts);
  }

  @Then(
      "in the text of {day}, the acts that changed the title of the act are, newest first, {acts}")
  public void historyOfTheTitle(LocalDate day, List<ActIdentifier> acts) {
    history = historyOf(day, new ProvisionId.Title());
    assertThat(history.acts()).containsExactlyElementsOf(acts);
  }

  @Then("in the text of {day}, the title of the act has no history")
  public void noHistoryOfTheTitle(LocalDate day) {
    assertThat(historyOf(day, new ProvisionId.Title()).acts()).isEmpty();
  }

  @Then("the text of {day} has only the deleted {place}")
  public void noLive(LocalDate day, Place place) {
    assertThat(the.text(day).live(occurrence(day, place))).isFalse();
  }

  @Then("the text of {day} tags the title of the act with {act}")
  public void tagsTheTitle(LocalDate day, ActIdentifier act) {
    assertThat(the.text(day).title()).contains(act);
  }

  @Then("the text tags it with {act}, which deleted it")
  public void deletedBy(ActIdentifier act) {
    assertThat(history.deletions()).anyMatch(each -> each.act().equals(act));
  }

  @Then("Cellar names no change of {act} there")
  public void namesNoChange(ActIdentifier act) {
    assertThat(history.changes()).noneMatch(each -> each.act().equals(act));
  }

  @Then("the deletion applies from {day}, the day of the change of {act} at {place}")
  public void deletionAppliesFrom(LocalDate from, ActIdentifier act, Place place) {
    var day = Objects.requireNonNull(historyDay, "No history of a provision");
    var deletion =
        history.deletions().stream()
            .filter(each -> each.act().equals(act))
            .findFirst()
            .orElseThrow(
                () -> new AssertionError(citations.cited(act) + " deleted no provision here"));
    assertThat(deletion.around())
        .anyMatch(each -> each.place().words().equals(place.words()) && from.equals(each.from()));
    var onTheDay =
        the.history()
            .provisionOn(
                the.overTime(Language.ENG),
                the.version(day),
                history.provision(),
                the.texts(),
                day);
    assertThat(onTheDay.deletions())
        .filteredOn(each -> each.act().equals(act))
        .singleElement()
        .extracting(each -> each.onTheDay().appliesFrom())
        .isEqualTo(from);
  }

  @Then("in this history, the change of {act} at {place} applies from {day}")
  public void changeAppliesFrom(ActIdentifier act, Place place, LocalDate from) {
    assertThat(
            provisionOn(Objects.requireNonNull(historyDay, "No history of a provision")).changes())
        .filteredOn(each ->
            each.change().act().equals(act) && each.change().place().words().equals(place.words()))
        .singleElement()
        .extracting(each -> each.onTheDay().appliesFrom())
        .isEqualTo(from);
  }

  @Then("on {day}, the tag of {act} in this history {state}")
  public void tagState(LocalDate day, ActIdentifier act, State state) {
    assertThat(provisionOn(day).tagging())
        .filteredOn(each -> each.act().equals(act))
        .singleElement()
        .extracting(each -> each.onTheDay().state().state())
        .isEqualTo(state);
  }

  /** Returns the history of the provision of the last history step, on {@code day}. */
  private ProvisionOnADay provisionOn(LocalDate day) {
    var reading = Objects.requireNonNull(historyDay, "No history of a provision");
    return the.history()
        .provisionOn(
            the.overTime(Language.ENG),
            the.version(reading),
            history.provision(),
            the.texts(),
            day);
  }

  @Then("in the text of {day}, the acts that changed {place} include {act}")
  public void historyIncludes(LocalDate day, Place place, ActIdentifier act) {
    history = historyOf(day, place);
    assertThat(history.acts()).contains(act);
  }

  @Then("in the text of {day}, {act} did not change {place}")
  public void notInHistory(LocalDate day, ActIdentifier act, Place place) {
    assertThat(historyOf(day, place).acts()).doesNotContain(act);
  }

  @Then("the text of {day} has no link to the history of {place}")
  public void noHistoryLink(LocalDate day, Place place) {
    var provision = new ProvisionId.Occurrence(occurrence(day, place));
    assertThat(the.text(day).has(provision)).isTrue();
    assertThat(the.history().withALink(the.act(), Language.ENG, the.version(day), the.texts()))
        .doesNotContain(provision);
  }

  @Then("the text of {day} has a link to the history of {place}")
  public void historyLink(LocalDate day, Place place) {
    var provision = new ProvisionId.Occurrence(occurrence(day, place));
    assertThat(the.history().withALink(the.act(), Language.ENG, the.version(day), the.texts()))
        .contains(provision);
  }

  @Then("in the text of {day}, the history of {place} opens at its address")
  public void historyOpens(LocalDate day, Place place) {
    var provision = new ProvisionId.Occurrence(occurrence(day, place));
    assertThat(
            the.history().link(the.act(), Language.ENG, the.version(day), provision, the.texts()))
        .isNotEqualTo(HistoryLink.NONE);
  }

  @Then("the text of {day} has a link to the history of the title of the act")
  public void titleHistoryLink(LocalDate day) {
    assertThat(the.history().withALink(the.act(), Language.ENG, the.version(day), the.texts()))
        .contains(new ProvisionId.Title());
  }

  @Then("the text of {day} has a link to the history of the deleted {place}")
  public void deletedHistoryLink(LocalDate day, Place place) {
    var provision = new ProvisionId.Deleted(occurrence(day, place));
    assertThat(the.history().withALink(the.act(), Language.ENG, the.version(day), the.texts()))
        .contains(provision);
  }

  @Then("{act} changed it at {place}")
  public void changedAt(ActIdentifier act, Place place) {
    assertThat(history.changes())
        .anyMatch(each -> each.act().equals(act) && each.place().words().equals(place.words()));
  }

  @Then("its only change by {act} is the {role} at {place}, from {day}")
  public void onlyChange(ActIdentifier act, Amendment.Role role, Place place, LocalDate from) {
    assertThat(history.changes())
        .filteredOn(each -> each.act().equals(act))
        .singleElement()
        .satisfies(each -> {
          assertThat(each.role()).isEqualTo(role);
          assertThat(each.place().words()).isEqualTo(place.words());
          assertThat(each.from()).isEqualTo(from);
        });
  }

  @Then("the text tags it with {act}, which Cellar names no change of there")
  public void tagging(ActIdentifier act) {
    assertThat(history.tagging()).contains(act);
    assertThat(history.changes()).noneMatch(each -> each.act().equals(act));
  }

  @Then("the text of {day} tags {place} with {act}")
  public void tags(LocalDate day, Place place, ActIdentifier act) {
    assertThat(the.text(day).tagging(occurrence(day, place))).contains(act);
  }

  @Then("the text of {day} does not tag {place} with {act}")
  public void doesNotTag(LocalDate day, Place place, ActIdentifier act) {
    assertThat(the.text(day).tagging(occurrence(day, place))).doesNotContain(act);
  }

  @Then("the live {place} in the text of {day} has no tags of its own")
  public void noOwnTags(Place place, LocalDate day) {
    var eId = occurrence(day, place);
    var tags = the.text(day);
    assertThat(tags.live(eId)).isTrue();
    assertThat(tags.tagging(eId)).isEmpty();
  }

  @Then("the text of {day} has {string} only in a kept deletion")
  public void onlyInAKeptDeletion(LocalDate day, String eId) {
    var tags = the.text(day);
    assertThat(tags.eIds()).contains(eId);
    assertThat(tags.keeps(eId)).isFalse();
    assertThat(tags.live(eId)).isFalse();
  }

  @Then("the text of {day} keeps {place}, deleted by {act}")
  public void keeps(LocalDate day, Place place, ActIdentifier act) {
    assertThat(the.text(day).deletedOccurrencesOf(act)).contains(occurrence(day, place));
  }

  @Then("Cellar names a change of {act} at {place}")
  public void cellarNames(ActIdentifier act, Place place) {
    assertThat(the.act().amendments())
        .anyMatch(each -> each.act().equals(act) && each.place().words().equals(place.words()));
  }

  @Then("the amending acts between {day} and {day} are {acts}")
  public void between(LocalDate from, LocalDate to, List<ActIdentifier> acts) {
    assertThat(the.between(from, to, null)).hasValue(acts);
  }

  @Then("the amending acts between {day} and {day} do not include {act}")
  public void notBetween(LocalDate from, LocalDate to, ActIdentifier act) {
    assertThat(the.between(from, to, null))
        .hasValueSatisfying(acts -> assertThat(acts).doesNotContain(act));
  }

  @Then("a comparison of the texts of {day} and of {day} covers {acts}")
  public void covers(LocalDate from, LocalDate to, List<ActIdentifier> acts) {
    assertThat(compared(from, to)).containsExactlyElementsOf(acts);
  }

  @Then("a comparison of the texts of {day} and of {day} does not cover {act}")
  public void doesNotCover(LocalDate from, LocalDate to, ActIdentifier act) {
    assertThat(compared(from, to)).doesNotContain(act);
  }

  /** Returns the amending acts that a comparison of the two whole texts covers. */
  private List<ActIdentifier> compared(LocalDate from, LocalDate to) {
    return the.history()
        .comparedDays(
            the.overTime(Language.ENG), the.version(from), the.version(to), null, to, the.texts())
        .acts();
  }

  @Then("on {day}, the parts of {act} are, by the day from which they apply:")
  public void parts(LocalDate day, ActIdentifier act, List<List<String>> rows) {
    var parts =
        the
            .history()
            .amendingHistory(the.act(), act, Language.ENG, day, day, the.texts())
            .parts()
            .stream()
            .map(each -> {
              var from = each.from();
              return List.of(
                  from == null ? "no one day" : CatalogueTypes.DAY.format(from),
                  String.valueOf(each.changes()));
            })
            .toList();
    assertThat(parts).containsExactlyElementsOf(rows.subList(1, rows.size()));
  }

  @Then("{act} is between the two texts")
  public void betweenTheTexts(ActIdentifier act) {
    assertThat(
            the.history()
                .madeBetween(
                    the.act(),
                    the.version(from()),
                    the.version(to()),
                    the.text(from()),
                    the.text(to()),
                    Language.ENG))
        .contains(act);
  }

  @Then("the act has no amending acts between {day} and {day}")
  public void noneBetween(LocalDate from, LocalDate to) {
    assertThat(the.between(from, to, null)).isEmpty();
  }

  @Then(
      "of the amending acts between {day} and {day}, those that changed {place} in the text of"
          + " {day} are {acts}")
  public void betweenForAProvision(
      LocalDate from, LocalDate to, Place place, LocalDate day, List<ActIdentifier> acts) {
    assertThat(the.between(from, to, historyOf(day, place))).hasValue(acts);
  }

  @Then("the act changes on {int} days")
  public void changeDays(int count) {
    assertThat(the.history().daysOfChange(the.overTime(Language.ENG).amendingActs()))
        .hasSize(count);
  }

  @Then("on {day}, these acts change the act: {acts}")
  public void changedOn(LocalDate day, List<ActIdentifier> acts) {
    assertThat(the.history().daysOfChange(the.overTime(Language.ENG).amendingActs()).get(day))
        .containsExactlyElementsOf(acts);
  }

  @Then("{act} changes the act on {days}")
  public void daysOf(ActIdentifier act, List<LocalDate> days) {
    assertThat(daysOf(act)).containsExactlyElementsOf(days);
  }

  /** Returns the days on which {@code act} changes the act of the scenario, in order. */
  private List<LocalDate> daysOf(ActIdentifier act) {
    return the.history().daysOfChange(the.overTime(Language.ENG).amendingActs()).entrySet().stream()
        .filter(each -> each.getValue().contains(act))
        .map(Entry::getKey)
        .toList();
  }

  @Then("{act} changes the act on no day")
  public void noDay(ActIdentifier act) {
    assertThat(daysOf(act)).isEmpty();
  }

  @Then("the entry into force of {act} is {day}")
  public void entryIntoForce(ActIdentifier act, LocalDate day) {
    assertThat(the.act().dates().entryIntoForce(act)).hasValue(day);
  }

  /** Returns the history of the provision that {@code place} names in the text of {@code day}. */
  private ProvisionHistory historyOf(LocalDate day, Place place) {
    return historyOf(day, new ProvisionId.Occurrence(occurrence(day, place)));
  }

  /** Returns the history of {@code provision} in the text of {@code day}. */
  private ProvisionHistory historyOf(LocalDate day, ProvisionId provision) {
    historyDay = day;
    return the.history().history(the.act(), Language.ENG, the.version(day), provision, the.texts());
  }

  /** Returns the eId of the occurrence that {@code place} names in the text of {@code day}. */
  private String occurrence(LocalDate day, Place place) {
    return places
        .in(PlaceWords.location(place), TextOccurrences.of(the.text(day).eIds()))
        .orElseThrow(() -> new AssertionError("No " + place.words() + " in the text of " + day))
        .eIds()
        .getFirst();
  }

  /** Returns the places of {@code changes}, in their order. */
  private static List<String> words(List<Amendment> changes) {
    return changes.stream().map(each -> each.place().words()).toList();
  }

  @Given("the two texts of {day} and of {day}")
  public void twoTexts(LocalDate earlier, LocalDate later) {
    from = earlier;
    to = later;
  }

  @Then("Cellar's amendments that count are those of {acts}")
  public void countingActs(List<ActIdentifier> acts) {
    assertThat(counting().stream().map(Amendment::act)).hasSameElementsAs(Set.copyOf(acts));
  }

  @Then("none of the amendments of {act} count")
  public void noneOf(ActIdentifier act) {
    assertThat(counting()).noneMatch(each -> each.act().equals(act));
  }

  @Then("Cellar's amendment of {act} at {place} does not count: it applies from {day}")
  public void after(ActIdentifier act, Place place, LocalDate day) {
    var at =
        the.changes(act, Language.ENG).stream()
            .filter(each -> each.place().words().equals(place.words()))
            .toList();
    assertThat(at).as("%s at %s", citations.cited(act), place.words()).isNotEmpty();
    assertThat(at).allSatisfy(each -> assertThat(each.from()).isEqualTo(day));
    assertThat(counting()).doesNotContainAnyElementsOf(at);
  }

  @Then("Cellar's amendment of {act} at {place} changes words in {language}")
  public void changesWords(ActIdentifier act, Place place, Language language) {
    assertThat(amendments(act, place))
        .allSatisfy(each -> assertThat(each.changes(language)).isTrue());
  }

  @Then("Cellar's amendment of {act} at {place} changes no words in {language}")
  public void changesNoWords(ActIdentifier act, Place place, Language language) {
    assertThat(amendments(act, place))
        .allSatisfy(each -> assertThat(each.changes(language)).isFalse());
  }

  @Then("Cellar's amendment at {location} changes no words in {language}")
  public void changesNoWordsAt(Location location, Language language) {
    var at =
        the.act().amendments().stream().filter(each -> each.location().equals(location)).toList();
    assertThat(at).as("the amendments at %s", location.code()).isNotEmpty();
    assertThat(at).allSatisfy(each -> assertThat(each.changes(language)).isFalse());
  }

  @Then("Cellar's renumberings of {act} change words in {language}")
  public void renumberings(ActIdentifier act, Language language) {
    var renumberings =
        the.act().amendments().stream()
            .filter(each -> each.act().equals(act) && each.location().code().contains("DEVIENT"))
            .toList();
    assertThat(renumberings).as("the renumberings of %s", citations.cited(act)).isNotEmpty();
    assertThat(renumberings).allSatisfy(each -> assertThat(each.changes(language)).isTrue());
  }

  /** Returns Cellar's amendments of the act by {@code act} at {@code place}. One at least. */
  private List<Amendment> amendments(ActIdentifier act, Place place) {
    var at =
        the.act().amendments().stream()
            .filter(each -> each.act().equals(act) && each.place().words().equals(place.words()))
            .toList();
    assertThat(at).as("%s at %s", citations.cited(act), place.words()).isNotEmpty();
    return at;
  }

  @Then("Cellar's amendment of {act} at {place} counts")
  public void counts(ActIdentifier act, Place place) {
    assertThat(counting())
        .anyMatch(each -> each.act().equals(act) && each.place().words().equals(place.words()));
  }

  @Then("the viewer finds Cellar's repeals of {act} at {place} and {place} on the earlier text")
  public void onTheEarlierText(ActIdentifier act, Place first, Place second) {
    var earlier = the.text(from()).eIds();
    for (var place : List.of(first, second)) {
      var found = placed(act, place);
      assertThat(found)
          .as("where %s at %s is found", citations.cited(act), place.words())
          .isNotEmpty();
      assertThat(earlier).as(place.words()).containsAll(found);
    }
  }

  @Then("the viewer finds Cellar's repeal of {act} at {place} in {place} of the later text")
  public void atTheLaterText(ActIdentifier act, Place place, Place occurrence) {
    var expected =
        places
            .in(PlaceWords.location(occurrence), TextOccurrences.of(the.text(to()).eIds()))
            .orElseThrow(() -> new AssertionError("The later text has no " + occurrence.words()))
            .eIds();
    assertThat(placed(act, place)).containsExactlyElementsOf(expected);
  }

  @Then("the viewer finds Cellar's replacement of {act} at {place} at {string} and {string}")
  public void atTheTwoTexts(ActIdentifier act, Place place, String earlier, String later) {
    assertThat(the.text(from()).eIds()).contains(earlier).doesNotContain(later);
    assertThat(the.text(to()).eIds()).contains(later).doesNotContain(earlier);
    assertThat(placed(act, place, role -> role == Amendment.Role.REPLACEMENT))
        .containsExactlyInAnyOrder(earlier, later);
  }

  /** Returns the occurrences at which the removals of {@code act} at {@code place} are found. */
  private List<String> placed(ActIdentifier act, Place place) {
    return placed(act, place, Amendment.Role::removes);
  }

  private List<String> placed(ActIdentifier act, Place place, Predicate<Amendment.Role> role) {
    return amended().byOccurrence().entrySet().stream()
        .filter(each ->
            each.getValue().stream()
                .anyMatch(amendment ->
                    amendment.act().equals(act)
                        && role.test(amendment.role())
                        && amendment.place().words().equals(place.words())))
        .map(Map.Entry::getKey)
        .toList();
  }

  /** Returns the amendments that count between the two texts, each one time. */
  private List<Amendment> counting() {
    return amended().byOccurrence().values().stream().flatMap(List::stream).distinct().toList();
  }

  /** Returns Cellar's amendments that count between the two texts, at their occurrences. */
  private Amended amended() {
    return the.history()
        .amended(
            the.act(),
            the.version(from()),
            the.version(to()),
            the.text(from()),
            the.text(to()),
            Language.ENG);
  }

  private LocalDate from() {
    return Objects.requireNonNull(from, "No texts: the scenario gives \"the two texts of …\"");
  }

  private LocalDate to() {
    return Objects.requireNonNull(to, "No texts: the scenario gives \"the two texts of …\"");
  }
}
