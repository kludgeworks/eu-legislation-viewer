// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import dev.groknull.kludgeworks.eu.legislation.viewer.RuleBooks;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment.Role;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/**
 * Tests the rule that compares the date of each changed provision with the first version that tags
 * it. The act is made up: a base act with an annex, and one amending act that replaces point 1.1.
 */
class DivergencesTest {
  private static final TheLawOfAnAct LAW = RuleBooks.catalogue(TheLawOfAnAct.class);
  private static final PlacesOfAText PLACES = RuleBooks.catalogue(PlacesOfAText.class);
  private static final TheTextAComparisonShows.TheTextForADay TEXT_FOR_A_DAY =
      RuleBooks.catalogue(TheTextAComparisonShows.TheTextForADay.class);
  private static final ActIdentifier BASE = new ActIdentifier("32015R1998");
  private static final ActIdentifier AMENDING = new ActIdentifier("32017R0815");
  private static final String POINT = "anx/pnt_1.1";
  private static final List<String> OCCURRENCES = List.of("anx", "anx/pnt_1", POINT, "anx/pnt_1.2");

  private final List<Planned> planned = new ArrayList<>();
  private final Map<ActIdentifier, List<ActDate>> dates = new HashMap<>();
  private @Nullable LocalDate placeDate;
  private Set<Language> changedLanguages = Set.of();

  @Test
  void aPlaceDateThatIsNotADateOfTheActIsRejected() {
    application("2017-06-07");
    place("2017-05-01");
    version("2016-02-29", false);
    version("2017-06-07", true, POINT);

    assertThat(divergences()).isEmpty();
  }

  @Test
  void theVersionOnThePlaceDateIsTheVersionDateIfItNewlyTagsTheProvision() {
    application("2017-06-01");
    place("2017-06-01");
    version("2016-02-29", false);
    version("2017-05-01", true, POINT);
    version("2017-05-15", true);
    version("2017-06-01", true, POINT);

    assertThat(divergences()).isEmpty();
  }

  @Test
  void aProvisionOfAnActThatNoVersionIncludesIsAPendingAmendmentFromItsDate() {
    application("2026-11-12");
    place("2026-11-12");
    version("2016-02-29", false);
    version("2017-06-07", false);

    assertThat(divergences())
        .extracting(Divergence::kind, Divergence::appliesFrom, Divergence::included)
        .containsExactly(tuple(Divergence.Kind.PENDING, LocalDate.parse("2026-11-12"), null));
  }

  @Test
  void anActThatNoVersionIncludesIsNoPendingAmendmentUntilEveryTextIsBuilt() {
    application("2026-11-12");
    place("2026-11-12");
    version("2016-02-29", false);
    version("2017-06-07", false);

    var act = act();
    var texts = new LinkedHashMap<>(texts(act));
    texts.remove(act.timeline().versions().getLast());

    assertThat(LAW.of(act, Language.ENG, texts).divergences()).isEmpty();
  }

  @Test
  void anActWhoseProvisionsNoVersionTagsIsComparedAsAWhole() {
    application("2017-06-01");
    place("2017-06-01");
    version("2016-02-29", false);
    version("2017-06-07", true, "anx/pnt_1.2");

    assertThat(divergences())
        .extracting(
            Divergence::kind,
            Divergence::appliesFrom,
            DivergencesTest::included,
            DivergencesTest::places)
        .containsExactly(
            tuple(
                Divergence.Kind.PENDING,
                LocalDate.parse("2017-06-01"),
                LocalDate.parse("2017-06-07"),
                List.of()));
  }

  @Test
  void anActThatChangesOnlyOtherLanguagesIsNoPendingAmendment() {
    application("2017-06-01");
    place("2017-06-01");
    version("2016-02-29", false);
    version("2017-06-07", true, POINT);
    changedLanguages = Set.of(Language.SWE, Language.POL);

    assertThat(divergences()).isEmpty();

    changedLanguages = Set.of(Language.SWE, Language.ENG);

    assertThat(divergences()).extracting(Divergence::kind).containsExactly(Divergence.Kind.PENDING);
  }

  @Test
  void aPendingAmendmentIsAtItsOccurrenceInTheTextOrTheOccurrenceThatHoldsIt() {
    application("2017-06-01");
    place("2017-06-01");
    version("2016-02-29", false);
    version("2017-06-07", true, POINT);

    var pending = divergences().getFirst();

    assertThat(PLACES.occurrences(pending, OCCURRENCES))
        .containsExactly(new Divergence.Occurrence(POINT, false, pending.places()));
    assertThat(PLACES.occurrences(pending, List.of("anx", "anx/pnt_1", "anx/pnt_1.2")))
        .containsExactly(new Divergence.Occurrence("anx/pnt_1", true, pending.places()));
  }

  @Test
  void theTextForADayWithAPendingAmendmentThatNoVersionIncludesIsTheVersionOfTheDay() {
    application("2017-06-01");
    place("2017-06-01");
    version("2016-02-29", false);
    var act = act();

    assertThat(
            Optional.ofNullable(
                LAW.on(LAW.of(act, Language.ENG, texts(act)), LocalDate.parse("2017-06-03"))
                    .shown()))
        .hasValue(act.timeline().versions().get(1));
  }

  @Test
  void theTextForADayWithAPendingAmendmentIsTheFirstTextThatIncludesIt() {
    version("2016-02-29", false);
    version("2017-06-07", true);
    var versions = act().timeline().versions();

    assertThat(textForADay(versions.get(1), List.of(pending("32017R0815", versions.get(2)))))
        .hasValue(versions.get(2));
  }

  @Test
  void theTextForADayWithTwoPendingAmendmentsIsTheLatestOfTheirTexts() {
    version("2016-02-29", false);
    version("2017-06-07", true);
    version("2017-09-01", true);
    var versions = act().timeline().versions();

    assertThat(
            textForADay(
                versions.get(1),
                List.of(
                    pending("32017R0837", versions.get(3)),
                    pending("32017R0815", versions.get(2)))))
        .hasValue(versions.get(3));
  }

  @Test
  void theTextForADayWithNoPendingAmendmentIsTheVersionThatApplies() {
    version("2016-02-29", false);
    var applies = act().timeline().versions().get(1);

    assertThat(textForADay(applies, List.of())).hasValue(applies);
    assertThat(textForADay(null, List.of())).isEmpty();
  }

  private static Optional<Version> textForADay(
      @Nullable Version applies, List<Divergence> ofTheDay) {
    return TEXT_FOR_A_DAY.answer(
        new TheTextAComparisonShows.TheTextForADay.Facts(applies, ofTheDay));
  }

  /** A pending amendment of 1 June 2017 by the act {@code celex}, which {@code included} has. */
  private static Divergence pending(String celex, Version included) {
    var from = LocalDate.parse("2017-06-01");
    return new Divergence(
        Divergence.Kind.PENDING,
        new ActIdentifier(celex),
        new ActDate(
            from,
            Kind.APPLICATION,
            false,
            new ActDate.Clause(null, null, List.of(), List.of(), List.of(), "")),
        included,
        from,
        included.date(),
        List.of());
  }

  // ------------------------------------------------------------------------------------ helpers

  private void application(String day) {
    date(day, Kind.APPLICATION, false);
  }

  private void date(String day, Kind kind, boolean forPart) {
    dates
        .computeIfAbsent(AMENDING, act -> new ArrayList<>())
        .add(
            new ActDate(
                LocalDate.parse(day),
                kind,
                forPart,
                new ActDate.Clause(null, null, List.of(), List.of(), List.of(), "")));
  }

  private void place(String day) {
    placeDate = LocalDate.parse(day);
  }

  /**
   * Adds a consolidated version that starts on {@code day}, whose text tags {@code occurrences}
   * with the amending act. {@code lists} tells whether the Publications Office lists the act for
   * it.
   */
  private void version(String day, boolean lists, String... occurrences) {
    planned.add(new Planned(LocalDate.parse(day), lists, Set.of(occurrences), OCCURRENCES));
  }

  private List<Divergence> divergences() {
    var act = act();
    return LAW.of(act, Language.ENG, texts(act)).divergences();
  }

  private Map<Version, TextTags> texts(Act act) {
    var texts = new LinkedHashMap<Version, TextTags>();
    var versions = act.timeline().versions();
    for (var i = 1; i < versions.size(); i++) {
      var each = planned.get(i - 1);
      var tagged = each.tags();
      texts.put(
          versions.get(i),
          new TextTags(
              each.occurrences(),
              Set.copyOf(each.occurrences()),
              tagged.isEmpty() ? Map.of() : Map.of(AMENDING, tagged),
              Map.of(),
              tagged.isEmpty() ? Set.of() : Set.of(AMENDING),
              Map.of(),
              Map.of(),
              Set.of()));
    }
    texts.put(
        versions.getFirst(),
        new TextTags(
            OCCURRENCES,
            Set.copyOf(OCCURRENCES),
            Map.of(),
            Map.of(),
            Set.of(),
            Map.of(),
            Map.of(),
            Set.of()));
    return texts;
  }

  private Act act() {
    var languages = EnumSet.of(Language.ENG);
    var versions = new ArrayList<Version>();
    versions.add(Version.original(LocalDate.parse("2015-11-15"), BASE, languages, Map.of()));
    for (var each : planned) {
      versions.add(
          new Version(
              Version.Kind.CONSOLIDATED,
              each.start(),
              "02015R1998-" + each.start().toString().replace("-", ""),
              false,
              each.lists() ? List.of(AMENDING) : List.of(),
              languages,
              Map.of()));
    }
    return new Act(
        BASE,
        null,
        new ResourceType("REG_IMPL"),
        Map.of(),
        null,
        true,
        null,
        List.of(),
        new Timeline(versions),
        new ActDates(BASE, List.of(), dates),
        List.of(
            new Amendment(
                AMENDING,
                new Location("AN PO 1.1"),
                new Place("annex point 1.1"),
                Role.REPLACEMENT,
                placeDate,
                null,
                changedLanguages)),
        Map.of());
  }

  private static @Nullable LocalDate included(Divergence divergence) {
    var included = divergence.included();
    return included == null ? null : included.date();
  }

  private static List<String> places(Divergence divergence) {
    return divergence.places().stream()
        .map(place -> Objects.requireNonNull(place.location()).code())
        .toList();
  }

  /**
   * A consolidated version of the made-up act.
   *
   * @param start the day it starts
   * @param lists whether the Publications Office lists the amending act for it
   * @param tags the occurrences that its text tags with the amending act
   * @param occurrences the eIds of the occurrences of its text
   */
  private record Planned(
      LocalDate start, boolean lists, Set<String> tags, List<String> occurrences) {}
}
