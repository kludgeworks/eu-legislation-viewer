// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import dev.groknull.kludgeworks.eu.legislation.viewer.RuleBooks;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment.Role;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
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
import org.assertj.core.groups.Tuple;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/**
 * Tests the rule that compares the date of each changed provision with the first version that tags
 * it. Some tests use 2015/1998, 2018/1862 and 185/2010 as Cellar has them. The other tests use a
 * made-up act: a base act with an annex, and one amending act that replaces point 1.1. No real act
 * of the samples has their cases.
 */
class DivergencesTest {
  private static final TheLawOfAnAct LAW = RuleBooks.catalogue(TheLawOfAnAct.class);
  private static final PlacesOfAText PLACES = RuleBooks.catalogue(PlacesOfAText.class);
  private static final TheVersions VERSIONS = RuleBooks.catalogue(TheVersions.class);
  private static final Act ACT_1998 = RecordedActs.act(new ActIdentifier("32015R1998"));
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
    // 2015/1998: Cellar gives 31 December 2020 for 2019/1583 at annex point 11.1.2. The act enters
    // into force on 31 December 2021.
    assertThat(real(ACT_1998).divergences())
        .extracting(Divergence::act)
        .doesNotContain(new ActIdentifier("32019R1583"));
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
    // 2015/1998: 2017/815 inserted annex point 4.1.3.4. The text of 29 February 2016 does not
    // have it, and the text of 7 June 2017 has it.
    var texts = SampleTexts.of(ACT_1998, null);
    var pending =
        real(ACT_1998).divergences().stream()
            .filter(each -> each.act().equals(AMENDING))
            .findFirst()
            .orElseThrow();

    assertThat(occurrencesOf4134(pending, texts, "2017-06-07"))
        .containsExactly(tuple("anx/pnt_4.1.3.4", false));
    assertThat(occurrencesOf4134(pending, texts, "2016-02-29"))
        .containsExactly(tuple("anx/pnt_4.1.3", true));
  }

  private static List<Tuple> occurrencesOf4134(
      Divergence pending, Map<Version, TextTags> texts, String day) {
    var text =
        texts.entrySet().stream()
            .filter(each -> each.getKey().date().equals(LocalDate.parse(day)))
            .findFirst()
            .orElseThrow()
            .getValue();
    return PLACES.occurrences(pending, text.eIds()).stream()
        .filter(each ->
            each.places().stream().anyMatch(p -> p.location().code().equals("AN PO 4.1.3.4")))
        .map(each -> tuple(each.eId(), each.holds()))
        .toList();
  }

  @Test
  void theTextForADayWithAnAmendmentThatNoVersionIncludesIsTheVersionOfTheDay() {
    // 2018/1862: no version includes 2021/1133.
    var act = RecordedActs.act(new ActIdentifier("32018R1862"));
    var day = LocalDate.of(2022, 1, 1);

    assertThat(real(act).divergences())
        .extracting(Divergence::act, Divergence::included)
        .contains(tuple(new ActIdentifier("32021R1133"), null));
    assertThat(shown(act, day)).isEqualTo(VERSIONS.applicableOn(act.timeline(), day, Language.ENG));
  }

  @Test
  void theTextForADayWithAPendingAmendmentIsTheFirstTextThatIncludesIt() {
    // 2015/1998: 2017/815 applies from 1 June 2017. The version of 7 June 2017 includes it.
    assertThat(shown(ACT_1998, LocalDate.of(2017, 6, 3)))
        .map(Version::date)
        .hasValue(LocalDate.of(2017, 6, 7));
  }

  @Test
  void theTextForADayWithTwoPendingAmendmentsIsTheLatestOfTheirTexts() {
    // 185/2010: 1103/2013 applies from 8 November 2013 and the version of 9 April 2014 includes
    // it. 1116/2013 applies from 29 November 2013 and the version of 31 January 2014 includes it.
    var act = RecordedActs.act(new ActIdentifier("32010R0185"));

    assertThat(shown(act, LocalDate.of(2013, 12, 1)))
        .map(Version::date)
        .hasValue(LocalDate.of(2014, 4, 9));
  }

  @Test
  void theTextForADayWithNoPendingAmendmentIsTheVersionThatApplies() {
    assertThat(shown(ACT_1998, LocalDate.of(2016, 3, 1)))
        .map(Version::date)
        .hasValue(LocalDate.of(2016, 2, 29));
    assertThat(shown(ACT_1998, LocalDate.of(2015, 11, 14))).isEmpty();
  }

  private static LawOverTime real(Act act) {
    return LAW.of(act, Language.ENG, SampleTexts.of(act, null));
  }

  private static Optional<Version> shown(Act act, LocalDate day) {
    return Optional.ofNullable(LAW.on(real(act), day).shown());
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
