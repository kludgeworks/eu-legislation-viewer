// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.Citations;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.DatedAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.DatesOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.PlacesOfAText;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheHistoryOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheLawOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import io.cucumber.java.en.Given;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * The act of a scenario, as Cellar has it: its dates, the dates of the acts that amend it, and
 * their amendments. Cellar's answers are recorded ({@link RecordedActs}), so the rules run on real
 * data. With them, the tags of the texts of its versions that are built ({@link SampleTexts}): none
 * until a step builds them. The steps of the rules share it.
 */
public class TheAct {
  private final DatesOfAnAct dates;
  private final TheHistory history;
  private final TheLawOfAnAct law;
  private final PlacesOfAText places;
  private final Citations citations;
  private final TheVersions versions;
  private @Nullable Act act;
  private Map<Version, TextTags> texts = Map.of();

  public TheAct(
      DatesOfAnAct dates,
      TheHistory history,
      TheLawOfAnAct law,
      PlacesOfAText places,
      Citations citations,
      TheVersions versions) {
    this.citations = citations;
    this.versions = versions;
    this.dates = dates;
    this.history = history;
    this.law = law;
    this.places = places;
  }

  @Given("the act {act} as Cellar has it")
  public void cellar(ActIdentifier id) {
    act = RecordedActs.act(id);
  }

  @Given("the viewer makes its texts where the converter has a sample")
  public void built() {
    texts = SampleTexts.of(act(), null);
  }

  @Given("the viewer does not make the text of {day}")
  public void notBuilt(LocalDate day) {
    texts = SampleTexts.of(act(), day);
  }

  /** The act of the scenario. */
  public Act act() {
    return Objects.requireNonNull(
        act, "No act: the scenario starts with \"the act … as Cellar has it\"");
  }

  /** The tags of the texts of the act's versions that are built, by version. */
  public Map<Version, TextTags> texts() {
    return Collections.unmodifiableMap(texts);
  }

  /** The tags of the built text of the version that starts on {@code day}. */
  public TextTags text(LocalDate day) {
    return Objects.requireNonNull(texts.get(version(day)), "No built text of " + day);
  }

  /** The one version of the act that starts on {@code day}. */
  public Version version(LocalDate day) {
    var found =
        act().timeline().versions().stream().filter(each -> each.date().equals(day)).toList();
    assertThat(found).as("the versions of %s", day).hasSize(1);
    return found.getFirst();
  }

  /** What the dates of {@code id} tell: the act of the scenario, or an act that amends it. */
  public DatedAct dated(ActIdentifier id) {
    return dates.of(act(), id);
  }

  /** The domain service of the rules of the history of an act. */
  public TheHistory history() {
    return history;
  }

  /** The domain service of the rules of the text and the law on a day. */
  public TheLawOfAnAct law() {
    return law;
  }

  /**
   * The text and the law of the act of the scenario over time, by the English texts that are built.
   */
  public LawOverTime lawOverTime() {
    return law.of(act(), Language.ENG, texts);
  }

  /** The domain service of the rules of places. */
  public PlacesOfAText places() {
    return places;
  }

  /** What the rules tell of the act of the scenario, for each day. */
  public ActOverTime overTime(Language language) {
    return history.of(act(), language);
  }

  /** The amending acts of the act of the scenario, oldest first. */
  public List<ActIdentifier> amendingActs(Language language) {
    return overTime(language).amendingActs().stream().map(ActOverTime.Amending::act).toList();
  }

  /** The tags of the latest English text that is built, or empty if none is. */
  public Optional<TextTags> latest() {
    return TheHistoryOfAnAct.latestBuiltText(versions.versions(act(), Language.ENG), texts);
  }

  /** The changes of {@code amending}, in the order of the data. */
  public List<Amendment> changes(ActIdentifier amending, Language language) {
    return history.changesOf(act(), amending, language, null);
  }

  /** The one change of {@code amending} to the English text at {@code place}. */
  public Amendment change(ActIdentifier amending, Place place) {
    var found =
        changes(amending, Language.ENG).stream()
            .filter(each -> each.place().words().equals(place.words()))
            .toList();
    assertThat(found).as("%s at %s", citations.cited(amending), place.words()).hasSize(1);
    return found.getFirst();
  }

  /** The changes of {@code amending} to the English text, in the order of the text. */
  public List<Amendment> changesInTextOrder(ActIdentifier amending) {
    return history.changesOf(act(), amending, Language.ENG, latest().orElse(null));
  }

  /**
   * The amending acts between two days, by the English texts that are built: of the whole act, or
   * of the one provision whose history is {@code provision}.
   */
  public Optional<List<ActIdentifier>> between(
      LocalDate from, LocalDate to, @Nullable ProvisionHistory provision) {
    return history.amendingActsBetween(lawOverTime(), overTime(Language.ENG), from, to, provision);
  }
}
