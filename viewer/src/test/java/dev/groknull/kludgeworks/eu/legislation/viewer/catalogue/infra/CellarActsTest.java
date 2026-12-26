// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.tuple;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate.Anchor;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate.Clause;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate.Provision;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate.Source;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment.Role;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CatalogueServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.DeferredApplication;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Divergence;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Eli;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Publication;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ResourceType;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.Citations;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.DatesOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheLawOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.cellar.CellarException;
import dev.groknull.kludgeworks.eu.legislation.viewer.cellar.SparqlResult;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

/**
 * Tests how {@link CellarActAssembler} folds Cellar's answers into acts. The answers are recorded
 * in {@code viewer/src/test/resources/acts}.
 */
class CellarActsTest {
  private static final DatesOfAnAct DATES = CatalogueServices.get(DatesOfAnAct.class);
  private static final TheLawOfAnAct LAW = CatalogueServices.get(TheLawOfAnAct.class);
  private static final TheVersions VERSIONS = CatalogueServices.get(TheVersions.class);
  private static final TheHistory HISTORY = CatalogueServices.get(TheHistory.class);
  private static final Citations CITATIONS = CatalogueServices.get(Citations.class);
  private static final String CDM = "http://publications.europa.eu/ontology/cdm#";

  static final ActIdentifier AVSEC = new ActIdentifier("32015R1998");
  static final ActIdentifier REPEALED = new ActIdentifier("32010R0185");
  static final Set<Language> ALL_BUT_IRISH = EnumSet.complementOf(EnumSet.of(Language.GLE));
  private static final CellarDates.EnactedDateLookup UNKNOWN = _ -> List.of();

  @Test
  void readsHowItAndTheActsItsVersionsIntegrateWerePublished() {
    var act = act(AVSEC);
    // The act itself, the acts its versions integrate, corrigenda included, and 2026/2338, which
    // amends it and is in no version. No consolidation.
    var integrated =
        act.timeline().versions().stream()
            .filter(version ->
                version.date().isAfter(first(act).date())
                    && !version.date().isAfter(last(act).date()))
            .flatMap(version -> version.integrates().stream())
            .distinct()
            .count();
    assertThat(act.publications()).hasSize((int) integrated + 2);
    assertThat(reference(act, "32026R2338")).isPresent();
    assertThat(act.publication(new ActIdentifier("32026R0449")))
        .hasValueSatisfying(published -> {
          assertThat(published.eli()).isEqualTo(new Eli("reg_impl", 2026, "449"));
          assertThat(published.title(Language.ENG))
              .hasValueSatisfying(title ->
                  assertThat(title).startsWith("Commission Implementing Regulation (EU) 2026/449"));
        });
    assertThat(reference(act, "32026R0449")).hasValue("OJ L, 2026/449, 2.3.2026");
    assertThat(reference(act, "32018R0055")).hasValue("OJ L 10, 13.1.2018");
    assertThat(reference(act, "32019R0103")).hasValue("OJ L 21, 24.1.2019");
    assertThat(reference(act, AVSEC.celex())).hasValue("OJ L 299, 14.11.2015");
  }

  private static Optional<String> reference(Act act, String celex) {
    return act.publication(new ActIdentifier(celex))
        .map(Publication::journal)
        .map(Publication.Journal::reference);
  }

  private static Version first(Act act) {
    return act.timeline().versions().getFirst();
  }

  private static Version last(Act act) {
    return act.timeline().versions().getLast();
  }

  @Test
  void readsAnActInForceWithItsVersions() {
    var act = act(AVSEC);

    assertThat(act.eli()).isEqualTo(new Eli("reg_impl", 2015, "1998"));
    assertThat(act.type()).isEqualTo(new ResourceType("REG_IMPL"));
    assertThat(act.dateOfDocument()).isEqualTo(LocalDate.of(2015, 11, 5));
    assertThat(act.inForce()).isTrue();
    assertThat(act.endOfValidity()).isNull();
    var versions = act.timeline().versions();
    assertThat(versions).hasSize(23);
    var original = versions.getFirst();
    assertThat(original.kind()).isEqualTo(Version.Kind.ORIGINAL);
    assertThat(original.date()).isEqualTo(LocalDate.of(2015, 11, 15));
    assertThat(original.celex()).isEqualTo(AVSEC.celex());
    assertThat(original.languages()).hasSameElementsAs(ALL_BUT_IRISH);
    assertThat(original.formex()).containsOnlyKeys(ALL_BUT_IRISH);
    assertThat(versions.get(1).celex()).isEqualTo("02015R1998-20160229");
    assertThat(versions.getLast().celex()).isEqualTo("02015R1998-20261001");
  }

  @Test
  void theOriginalTextAppliesFromTheEntryIntoForceUntilTheFirstConsolidation() {
    var timeline = act(AVSEC).timeline();

    assertThat(VERSIONS.applicableOn(timeline, LocalDate.of(2015, 11, 14))).isEmpty();
    assertThat(VERSIONS.applicableOn(timeline, LocalDate.of(2016, 2, 1)).orElseThrow().kind())
        .isEqualTo(Version.Kind.ORIGINAL);
    assertThat(VERSIONS.applicableOn(timeline, LocalDate.of(2026, 1, 15)).orElseThrow().celex())
        .isEqualTo("02015R1998-20260101");
  }

  @Test
  void aTreatyIsNotAnAct() {
    var work =
        new SparqlResult(
            List.of("eli", "type", "dateOfDocument", "entryIntoForce"),
            List.of(
                new SparqlResult.Row(
                    Map.of(
                        "eli", "http://data.europa.eu/eli/treaty/tfeu_2016/oj",
                        "type",
                            "http://publications.europa.eu/resource/authority/resource-type/TREATY",
                        "dateOfDocument", "2016-06-07",
                        "entryIntoForce", "1958-01-01"))));

    assertThat(
            CellarReading.assembler()
                .act(
                    new ActIdentifier("12012M/TXT"),
                    work,
                    result(),
                    noLanguages(),
                    noDates(),
                    noTitles(),
                    noAmendments(),
                    noPublications(),
                    UNKNOWN))
        .isEmpty();
  }

  @Test
  void onlyAVersionPublishedWithoutAPdfIsInterim() {
    var versions = act(AVSEC).timeline().versions();

    assertThat(versions.getLast().interim()).isTrue();
    assertThat(versions.subList(0, versions.size() - 1)).noneMatch(Version::interim);
  }

  @Test
  void aVersionIntegratesTheAmendingActsAndCorrigendaCellarListsButNotOtherConsolidations() {
    var versions = act(AVSEC).timeline().versions();

    assertThat(version(versions, "02015R1998-20260322").integrates())
        .containsExactly(new ActIdentifier("32026R0449"), new ActIdentifier("32026R0449R(01)"));
    // The public consolidation lists only the base act, but its production version lists 2018/55.
    assertThat(version(versions, "02015R1998-20180206").integrates())
        .containsExactly(new ActIdentifier("32018R0055"));
    // Cellar also lists 02010R0358-20160201 here. That is a consolidation of another act.
    assertThat(version(versions, "02015R1998-20190201").integrates())
        .containsExactly(new ActIdentifier("32019R0103"));
    // Cellar lists the consolidation before it, 02013L0036-20250117, and the act itself.
    assertThat(
            version(
                    act(new ActIdentifier("32013L0036")).timeline().versions(),
                    "02013L0036-20260111")
                .integrates())
        .isEmpty();
  }

  @Test
  void aPlaceholderIsNoDateOfDocument() {
    // 31968R5759 has only the placeholder 1003-03-03 as its date of document, and no dates. So
    // the viewer cannot find the first day of its original text.
    assertThatExceptionOfType(CellarException.class)
        .isThrownBy(() -> act(new ActIdentifier("31968R5759")))
        .withMessageContaining("neither an entry into force nor a date of document");
  }

  @Test
  void aRepealedActKeepsItsLastVersion() {
    var act = act(REPEALED);

    assertThat(act.inForce()).isFalse();
    assertThat(act.endOfValidity()).isEqualTo(LocalDate.of(2015, 11, 14));
    assertThat(act.timeline().versions()).hasSize(17);
    assertThat(act.timeline().versions().getFirst().date()).isEqualTo(LocalDate.of(2010, 3, 25));
    assertThat(
            VERSIONS
                .applicableOn(act.timeline(), LocalDate.of(2020, 1, 1), Language.ENG)
                .orElseThrow()
                .celex())
        .isEqualTo("02010R0185-20160201");
  }

  @Test
  void eachVersionIsInTheLanguagesCellarHasItsFormexIn() {
    var versions = act(REPEALED).timeline().versions();
    var withoutCroatian = EnumSet.copyOf(ALL_BUT_IRISH);
    withoutCroatian.remove(Language.HRV);

    // Croatian starts at Croatia's accession in 2013. The original was translated into it then.
    assertThat(versions.getFirst().languages()).hasSameElementsAs(ALL_BUT_IRISH);
    assertThat(version(versions, "02010R0185-20140701").languages())
        .hasSameElementsAs(withoutCroatian);
    assertThat(version(versions, "02010R0185-20150301").languages())
        .hasSameElementsAs(ALL_BUT_IRISH);
    assertThat(act(AVSEC).timeline().versions())
        .allSatisfy(v -> assertThat(v.languages()).hasSameElementsAs(ALL_BUT_IRISH));
  }

  @Test
  void eachVersionHasItsFormexInEachLanguageWithTheFixityOfItsFiles() {
    var versions = act(AVSEC).timeline().versions();

    // Made final on the day it was recorded: one file, with its SHA-1.
    assertThat(version(versions, "02015R1998-20261001").formex())
        .containsEntry(
            Language.ENG,
            new Version.Formex(
                CellarReading.assembler().fixity("5d311d6d4be77f9acc47e7bf3203ccb7444e08d7"),
                Instant.parse("2026-11-12T13:54:59.435Z")));
    // Cellar has no technical metadata of the early versions.
    assertThat(version(versions, "02015R1998-20160229").formex())
        .containsEntry(
            Language.BUL, new Version.Formex(null, Instant.parse("2016-04-13T17:07:44.543Z")));
  }

  @Test
  void theFixityOfAManifestationIsItsFilesFixitiesInAnyOrder() {
    var one = CellarReading.assembler().fixity("b1a2 a3c4");

    assertThat(one).hasSize(64).isEqualTo(CellarReading.assembler().fixity(" A3C4  b1a2 "));
    assertThat(CellarReading.assembler().fixity("b1a2 a3c5")).isNotEqualTo(one);
    assertThat(CellarReading.assembler().fixity("b1a2")).isNotEqualTo(one);
    assertThat(CellarReading.assembler().fixity(" ")).isNull();
  }

  @Test
  void aVersionCellarHasNoFormexOfIsInNoLanguage() {
    var timeline =
        CellarReading.assembler()
            .act(
                AVSEC,
                work(Map.of()),
                result(consolidation("02015R1998-20260322", "2026-03-22")),
                languages(
                    formex("32015R1998", "DEU"),
                    formex("32015R1998", "ENG"),
                    formex("32015R1998", "NOR")),
                noDates(),
                noTitles(),
                noAmendments(),
                noPublications(),
                UNKNOWN)
            .orElseThrow()
            .timeline();

    // Norwegian is an EEA language, but not an official one.
    assertThat(timeline.first().languages()).containsExactly(Language.DEU, Language.ENG);
    assertThat(timeline.latest().languages()).isEmpty();
    assertThat(timeline.latest().formex()).isEmpty();
  }

  @Test
  void readsTheActsOwnDatesWithTheClausesThatSetThem() {
    assertThat(act(AVSEC).dates().own())
        .containsExactly(
            new ActDate(
                LocalDate.of(2015, 11, 15),
                Kind.ENTRY_INTO_FORCE,
                false,
                new Clause(
                    Anchor.PUBLICATION,
                    1,
                    List.of(article("3")),
                    List.of(),
                    List.of(),
                    "DATPUB +1 V ART 3")),
            new ActDate(
                LocalDate.of(2016, 2, 1),
                Kind.APPLICATION,
                false,
                new Clause(null, null, List.of(article("2")), List.of(), List.of(), "V ART 2")));
  }

  @Test
  void readsTheDatesOfEachActItsVersionsIntegrateOrThatAmendsIt() {
    var act = act(AVSEC);
    var dates = act.dates().amending();
    var inNoVersion = new ActIdentifier("32026R2338");

    // The 18 acts that the versions integrate, and 2026/2338, which is in no version.
    assertThat(dates).hasSize(19).doesNotContainKey(AVSEC);
    assertThat(act.timeline().versions())
        .noneMatch(each -> each.integrates().contains(inNoVersion));
    assertThat(DATES.of(act, inNoVersion).appliesFrom().from().map(ActDate::date))
        .hasValue(LocalDate.of(2026, 11, 12));
    assertThat(dates.getOrDefault(new ActIdentifier("32018R0055"), List.of()))
        .extracting(ActDate::date, ActDate::kind)
        .containsExactly(
            tuple(LocalDate.of(2018, 2, 2), Kind.ENTRY_INTO_FORCE),
            tuple(LocalDate.of(2018, 2, 6), Kind.APPLICATION));
    // It applies before it enters into force, as its Article 2 says.
    assertThat(dates.getOrDefault(new ActIdentifier("32017R0815"), List.of()))
        .extracting(ActDate::date, ActDate::kind)
        .containsExactly(
            tuple(LocalDate.of(2017, 6, 1), Kind.APPLICATION),
            tuple(LocalDate.of(2017, 6, 2), Kind.ENTRY_INTO_FORCE));
  }

  @Test
  void marksContradictedPublicationDateNotConfirmedWhenEnactedTextIsUnavailable() {
    var act =
        CellarReading.assembler()
            .act(
                AVSEC,
                recorded("act-" + AVSEC.celex() + ".json"),
                recorded("versions-" + AVSEC.celex() + ".json"),
                recorded("languages-" + AVSEC.celex() + ".json"),
                recorded("dates-" + AVSEC.celex() + ".json"),
                recorded("titles-" + AVSEC.celex() + ".json"),
                recorded("amendments-" + AVSEC.celex() + ".json"),
                recorded("publications-" + AVSEC.celex() + ".json"),
                new SparqlResult(List.of(), List.of()),
                UNKNOWN)
            .orElseThrow();
    var date = act.dates().datesOf(new ActIdentifier("32020R0910")).getFirst();

    // Without the enacted text to settle 2020-07-06 vs DATPUB +1 (2020-07-02), it does not guess.
    assertThat(date.date()).isEqualTo(LocalDate.of(2020, 7, 6));
    assertThat(date.kind()).isEqualTo(Kind.ENTRY_INTO_FORCE);
    assertThat(date.source()).isEqualTo(Source.NOT_CONFIRMED);
    assertThat(date.clause().text()).contains("DATPUB +1");
  }

  @Test
  void correctsADateCountedFromPublicationWhenEnactedTextConfirmsTheClause() {
    var act = act(AVSEC);
    var date = act.dates().datesOf(new ActIdentifier("32020R0910")).getFirst();

    // Published 1 July 2020, DATPUB +1 confirmed by Article 5 Formex: 6 July -> 2 July 2020.
    assertThat(date.date()).isEqualTo(LocalDate.of(2020, 7, 2));
    assertThat(date.kind()).isEqualTo(Kind.ENTRY_INTO_FORCE);
    assertThat(date.source()).isEqualTo(Source.CLAUSE_AND_JOURNAL);
    assertThat(date.clause().text()).contains("DATPUB +1");
  }

  @Test
  void aDateALaterActAmendedNamesThatAct() {
    var application = act(AVSEC).dates().datesOf(new ActIdentifier("32019R0103")).getLast();

    assertThat(application.date()).isEqualTo(LocalDate.of(2021, 12, 31));
    assertThat(application.forPart()).isTrue();
    assertThat(application.clause().provisions()).containsExactly(article("2"));
    assertThat(application.clause().amendedBy()).containsExactly(new ActIdentifier("32020R0910"));
    assertThat(application.clause().setBy()).isEmpty();
  }

  @Test
  void citesAnActThatSetADayWithItsPublication() {
    var sis = RecordedActs.act(new ActIdentifier("32018R1862"));
    var decision = new ActIdentifier("32023D0201");

    assertThat(sis.dates().own())
        .anySatisfy(date -> assertThat(date.clause().setBy()).containsExactly(decision));
    assertThat(sis.citation(decision, each -> CITATIONS.cited(sis, each), Language.ENG))
        .startsWith("2023/201: Commission Implementing Decision (EU) 2023/201 of 30")
        .contains("setting the date on which operations of the Schengen Information System")
        .endsWith(" · OJ L 27, 31.1.2023");
  }

  @Test
  void aPlaceholderDateIsNoDateButKeepsItsClause() {
    var application = act(AVSEC).dates().datesOf(new ActIdentifier("32019R0413")).getFirst();

    assertThat(application.kind()).isEqualTo(Kind.APPLICATION);
    assertThat(application.date()).isNull();
    assertThat(application.clause().provisions()).containsExactly(article("3"));
  }

  @Test
  void theTextHasAPendingAmendmentWhileItLacksAnActThatApplies() {
    assertThat(LAW.of(act(AVSEC), Language.ENG, Map.of()).divergences())
        .extracting(
            Divergence::kind,
            each -> each.act().celex(),
            Divergence::appliesFrom,
            each -> Objects.requireNonNull(each.included()).celex())
        .containsExactly(
            tuple(
                Divergence.Kind.PENDING,
                "32017R0815",
                LocalDate.of(2017, 6, 1),
                "02015R1998-20170607"),
            // Only four points of 2021/255 apply later than its entry into force.
            tuple(
                Divergence.Kind.PENDING,
                "32021R0255",
                LocalDate.of(2021, 3, 11),
                "02015R1998-20210315"));
  }

  @Test
  void theTextDiffersFromTheLawOnlyOnTheDaysOfADivergence() {
    var act = act(AVSEC);

    assertThat(LAW.on(LAW.of(act, Language.ENG, Map.of()), LocalDate.of(2017, 5, 31)).divergences())
        .isEmpty();
    assertThat(LAW.on(LAW.of(act, Language.ENG, Map.of()), LocalDate.of(2017, 6, 1)).divergences())
        .extracting(each -> each.act().celex())
        .containsExactly("32017R0815");
    assertThat(LAW.on(LAW.of(act, Language.ENG, Map.of()), LocalDate.of(2017, 6, 6)).divergences())
        .hasSize(1);
    assertThat(LAW.on(LAW.of(act, Language.ENG, Map.of()), LocalDate.of(2017, 6, 7)).divergences())
        .isEmpty();
    // Before 2015/1998 applies, its application is deferred: a state of the act, not a divergence.
    assertThat(LAW.on(LAW.of(act, Language.ENG, Map.of()), LocalDate.of(2016, 1, 31)).divergences())
        .isEmpty();
    Optional<DeferredApplication> deferred =
        Optional.ofNullable(
            LAW.on(LAW.of(act, Language.ENG, Map.of()), LocalDate.of(2016, 1, 31))
                .deferredApplication());
    assertThat(deferred).map(DeferredApplication::day).hasValue(LocalDate.of(2016, 2, 1));
    assertThat(
            Optional.ofNullable(
                LAW.on(LAW.of(act, Language.ENG, Map.of()), LocalDate.of(2016, 2, 1))
                    .deferredApplication()))
        .isEmpty();
  }

  @Test
  void keepsTheDateOfTranspositionFromWhichTheMemberStatesApplyADirective() {
    var directive = new ActIdentifier("32019L2034");
    var dates =
        CellarReading.dates()
            .byAct(
                AVSEC,
                dates(
                    dateRow("32019L2034", "2019-12-25", "EV", "{DATPUB|x} +20 {V|x} {ART|x} 68"),
                    transpositionRow("32019L2034", "2020-03-26", "{ADOPTION|x} {V|x} {ART|x} 67.1"),
                    transpositionRow(
                        "32019L2034", "2021-06-26", "{APPLICATION|x} {V|x} {ART|x} 67.1")));

    var read = dates.getOrDefault(directive, List.of());
    assertThat(read)
        .extracting(ActDate::date, ActDate::kind, ActDate::forPart)
        .containsExactly(
            tuple(LocalDate.of(2019, 12, 25), Kind.ENTRY_INTO_FORCE, false),
            tuple(LocalDate.of(2021, 6, 26), Kind.TRANSPOSITION, false));
    assertThat(read.getLast().clause().provisions()).containsExactly(article("67.1"));
  }

  @Test
  void readsDatesOfEveryKindAndClauseCellarWrites() {
    var dates =
        CellarReading.dates()
            .byAct(
                AVSEC,
                dates(
                    dateRow("32018D1269", "2018-09-20", "PE", "{DATNOT|x} {V|x} {ART|x} 2"),
                    dateRow("32021R0255", "2021-03-15", "MA/PART", "V ART 2.2(f) ET 2.2(g)"),
                    dateRow("32012R1064", "2012-11-17", "EV", "DATPUB + 3 VOIR ANN"),
                    dateRow("32014R0687", "2014-07-01", "MA/PART", "V ANN III ET V V ART 2"),
                    dateRow("32015R2426", "2015-02-29", "MA", "V ART 2"),
                    dateRow("32015R2426", "2016-01-11", "ECHLET", "")));

    assertThat(dates.getOrDefault(new ActIdentifier("32018D1269"), List.of()))
        .containsExactly(
            new ActDate(
                LocalDate.of(2018, 9, 20),
                Kind.TAKING_EFFECT,
                false,
                new Clause(
                    Anchor.NOTIFICATION,
                    null,
                    List.of(article("2")),
                    List.of(),
                    List.of(),
                    "DATNOT V ART 2")));
    assertThat(
            dates
                .getOrDefault(new ActIdentifier("32021R0255"), List.of())
                .getFirst()
                .clause()
                .provisions())
        .containsExactly(article("2.2(f)"), article("2.2(g)"));
    assertThat(dates.getOrDefault(new ActIdentifier("32021R0255"), List.of()).getFirst().forPart())
        .isTrue();
    assertThat(dates.getOrDefault(new ActIdentifier("32012R1064"), List.of()).getFirst().clause())
        .extracting(Clause::from, Clause::days, Clause::provisions)
        .containsExactly(Anchor.PUBLICATION, 3, List.of(new Provision(Provision.Type.ANNEX, null)));
    // An annex keeps its Roman number. V alone means "see", also after ET.
    assertThat(
            dates
                .getOrDefault(new ActIdentifier("32014R0687"), List.of())
                .getFirst()
                .clause()
                .provisions())
        .containsExactly(new Provision(Provision.Type.ANNEX, "III"), article("2"));
    // A day that does not exist gives no date. A date of an unknown type is left out.
    assertThat(dates.getOrDefault(new ActIdentifier("32015R2426"), List.of()))
        .singleElement()
        .extracting(ActDate::date, ActDate::kind)
        .containsExactly(null, Kind.APPLICATION);
    assertThat(dates).hasSize(5);
  }

  @Test
  void checkAgainstPublicationLeavesDateUnchangedWhenMatchingPublication() {
    var actId = new ActIdentifier("32015R1998");
    var clause =
        new Clause(
            Anchor.PUBLICATION,
            1,
            List.of(new Provision(Provision.Type.ARTICLE, "4")),
            List.of(),
            List.of(),
            "DATPUB +1 V ART 4");
    var date = new ActDate(LocalDate.of(2015, 11, 15), Kind.ENTRY_INTO_FORCE, false, clause);
    var publication =
        new Publication(
            null, Map.of(), new Publication.Journal("L", null, 299, LocalDate.of(2015, 11, 14)));

    var checked =
        CellarReading.dates()
            .checkAgainstPublication(
                Map.of(actId, List.of(date)), Map.of(actId, publication), UNKNOWN);

    assertThat(checked.dates().get(actId))
        .singleElement()
        .satisfies(d -> {
          assertThat(d.date()).isEqualTo(LocalDate.of(2015, 11, 15));
          assertThat(d.source()).isEqualTo(Source.CELLAR);
        });
  }

  @Test
  void checkAgainstPublicationAdoptsDateFromClauseOnMismatch() {
    var actId = new ActIdentifier("32020R0910");
    var clause =
        new Clause(
            Anchor.PUBLICATION,
            1,
            List.of(new Provision(Provision.Type.ARTICLE, "5")),
            List.of(),
            List.of(),
            "DATPUB +1 V ART 5");
    var wrongDate = new ActDate(LocalDate.of(2020, 7, 6), Kind.ENTRY_INTO_FORCE, false, clause);
    var publication =
        new Publication(
            null, Map.of(), new Publication.Journal("L", null, 208, LocalDate.of(2020, 7, 1)));

    var checked =
        CellarReading.dates()
            .checkAgainstPublication(
                Map.of(actId, List.of(wrongDate)),
                Map.of(actId, publication),
                act ->
                    enactedArticle(
                        act,
                        "5",
                        "This Regulation shall enter into force on the day following that of its"
                            + " publication."));

    assertThat(checked.dates().get(actId))
        .singleElement()
        .satisfies(d -> {
          assertThat(d.date()).isEqualTo(LocalDate.of(2020, 7, 2));
          assertThat(d.clause()).isEqualTo(clause);
          assertThat(d.source()).isEqualTo(Source.CLAUSE_AND_JOURNAL);
        });
  }

  @Test
  void readsAProvisionalApplicationAsProvisionalNotAsForAPart() {
    var date =
        CellarReading.dates()
            .date(
                "2026-05-01",
                "MA/PROV",
                "{V|http://publications.europa.eu/resource/authority/fd_335/V}"
                    + " {ART|http://publications.europa.eu/resource/authority/fd_335/ART} 23.3.2",
                Set.of())
            .orElseThrow();

    assertThat(date.kind()).isEqualTo(Kind.APPLICATION);
    assertThat(date.provisional()).isTrue();
    assertThat(date.forPart()).isFalse();
  }

  @Test
  void readsTheCodeOfProvisionalApplicationInTheComment() {
    // 22015A0508(01): Article 7(2) applies Articles 3 and 4 from 1 July 2013.
    var date =
        CellarReading.dates()
            .date(
                "2013-07-01",
                "MA/PART",
                "{MA/PROV|http://publications.europa.eu/resource/authority/fd_335/MA%2FPROV}"
                    + " {V|http://publications.europa.eu/resource/authority/fd_335/V}"
                    + " {ART|http://publications.europa.eu/resource/authority/fd_335/ART} 7.2",
                Set.of())
            .orElseThrow();

    assertThat(date.kind()).isEqualTo(Kind.APPLICATION);
    assertThat(date.forPart()).isTrue();
    assertThat(date.provisional()).isTrue();
  }

  @Test
  void readsAPartialApplicationAsForAPart() {
    var date = CellarReading.dates().date("2021-07-01", "MA/PART", "", Set.of()).orElseThrow();

    assertThat(date.forPart()).isTrue();
    assertThat(date.provisional()).isFalse();
  }

  @Test
  void leavesOutATypeWithACodeAfterItThatItDoesNotKnow() {
    assertThat(CellarReading.dates().date("2021-07-01", "MA/XYZ", "", Set.of())).isEmpty();
  }

  @Test
  void readsADayInTheTwoFormsThatCellarWrites() {
    assertThat(CellarReading.dates().day("2009-01-01")).isEqualTo(LocalDate.of(2009, 1, 1));
    assertThat(CellarReading.dates().day("2009/01/01")).isEqualTo(LocalDate.of(2009, 1, 1));
  }

  @Test
  void aPlaceholderIsADayThatItReadsAsNoDay() {
    assertThat(CellarDates.isADay("1001-01-01")).isTrue();
    assertThat(CellarReading.dates().day("1001-01-01")).isNull();
    assertThat(CellarDates.isADay("1001/01/01")).isTrue();
    assertThat(CellarReading.dates().day("1001/01/01")).isNull();
  }

  @Test
  void aValueThatIsNotADayInOneOfTheTwoFormsIsNoDay() {
    assertThat(List.of("2015-02-29", "2015/02/29", "01.01.2009", "2009-01/01", "2009", ""))
        .allSatisfy(value -> {
          assertThat(CellarDates.isADay(value)).as(value).isFalse();
          assertThat(CellarReading.dates().day(value)).as(value).isNull();
        });
  }

  @Test
  void readsTheDayOfEachPlaceThatCellarWritesWithSlashes() {
    // Cellar writes 2009/01/01 at each of the 25 places that 1335/2008 changed in 881/2004.
    var amendments =
        CellarReading.amendments()
            .of(new ActIdentifier("32004R0881"), recorded("amendments-32004R0881.json"));

    assertThat(amendments)
        .filteredOn(amendment -> amendment.act().celex().equals("32008R1335"))
        .hasSize(25)
        .extracting(Amendment::from)
        .containsOnly(LocalDate.of(2009, 1, 1));
  }

  @Test
  void readsDaysAfterPublicationWithoutPlusSign() {
    var date =
        CellarReading.dates()
            .date(
                "2019-03-11",
                "EV",
                "{DATPUB|http://publications.europa.eu/resource/authority/fd_335/DATPUB} 20"
                    + " {V|http://publications.europa.eu/resource/authority/fd_335/V}"
                    + " {ART|http://publications.europa.eu/resource/authority/fd_335/ART} 2",
                Set.of())
            .orElseThrow();

    assertThat(date.clause().from()).isEqualTo(Anchor.PUBLICATION);
    assertThat(date.clause().days()).isEqualTo(20);
  }

  @Test
  void ignoresNonOffsetTokensAfterDatpubAndRequiresAtMostThreeDigitsWithoutPlus() {
    var fourDigits =
        CellarReading.dates()
            .date(
                "2020-07-02",
                "EV",
                "{DATPUB|http://publications.europa.eu/resource/authority/fd_335/DATPUB} 2020"
                    + " {V|http://publications.europa.eu/resource/authority/fd_335/V}"
                    + " {ART|http://publications.europa.eu/resource/authority/fd_335/ART} 2",
                Set.of())
            .orElseThrow();
    var nonNumeric =
        CellarReading.dates()
            .date(
                "2020-07-02",
                "EV",
                "{DATPUB|http://publications.europa.eu/resource/authority/fd_335/DATPUB}"
                    + " {V|http://publications.europa.eu/resource/authority/fd_335/V}"
                    + " {ART|http://publications.europa.eu/resource/authority/fd_335/ART} 2",
                Set.of())
            .orElseThrow();

    assertThat(fourDigits.clause().from()).isEqualTo(Anchor.PUBLICATION);
    assertThat(fourDigits.clause().days()).isNull();
    assertThat(fourDigits.clause().provisions()).containsExactly(article("2"));
    assertThat(nonNumeric.clause().from()).isEqualTo(Anchor.PUBLICATION);
    assertThat(nonNumeric.clause().days()).isNull();
    assertThat(nonNumeric.clause().provisions()).containsExactly(article("2"));
  }

  @Test
  void readsActAndMarksDateNotConfirmedWhenEnactedLookupFails() {
    var act =
        CellarReading.assembler()
            .act(
                AVSEC,
                recorded("act-" + AVSEC.celex() + ".json"),
                recorded("versions-" + AVSEC.celex() + ".json"),
                recorded("languages-" + AVSEC.celex() + ".json"),
                recorded("dates-" + AVSEC.celex() + ".json"),
                recorded("titles-" + AVSEC.celex() + ".json"),
                recorded("amendments-" + AVSEC.celex() + ".json"),
                recorded("publications-" + AVSEC.celex() + ".json"),
                new SparqlResult(List.of(), List.of()),
                actId ->
                    EnactedDates.lookup(
                        actId,
                        () -> {
                          throw new CellarException("Cellar unavailable");
                        },
                        new EnactedDates.XmlReader() {
                          @Override
                          public <T> T read(URI uri, Function<InputStream, T> reader) {
                            throw new AssertionError("should not read stream");
                          }
                        }))
            .orElseThrow();
    var date = act.dates().datesOf(new ActIdentifier("32020R0910")).getFirst();

    assertThat(date.date()).isEqualTo(LocalDate.of(2020, 7, 6));
    assertThat(date.source()).isEqualTo(Source.NOT_CONFIRMED);
  }

  @Test
  void readsEnactedTextOncePerActAcrossTwoContradictedKinds() {
    var actId = new ActIdentifier("32020R0910");
    var entryClause =
        new Clause(
            Anchor.PUBLICATION,
            1,
            List.of(article("5")),
            List.of(),
            List.of(),
            "DATPUB +1 V ART 5");
    var applyClause =
        new Clause(
            Anchor.PUBLICATION,
            1,
            List.of(article("6")),
            List.of(),
            List.of(),
            "DATPUB +1 V ART 6");
    var entry = new ActDate(LocalDate.of(2020, 7, 6), Kind.ENTRY_INTO_FORCE, false, entryClause);
    var apply = new ActDate(LocalDate.of(2020, 7, 6), Kind.APPLICATION, false, applyClause);
    var publication =
        new Publication(
            null, Map.of(), new Publication.Journal("L", null, 208, LocalDate.of(2020, 7, 1)));
    var xml =
        """
        <?xml version="1.0" encoding="utf-8"?>
        <ACT>
          <ENACTING.TERMS>
            <ARTICLE IDENTIFIER="005">
              <TI.ART>Article 5</TI.ART>
              <ALINEA>This Regulation shall enter into force on the day following that of its publication.</ALINEA>
            </ARTICLE>
            <ARTICLE IDENTIFIER="006">
              <TI.ART>Article 6</TI.ART>
              <ALINEA>It shall apply from <DATE ISO="20200801">1 August 2020</DATE>.</ALINEA>
            </ARTICLE>
          </ENACTING.TERMS>
        </ACT>
        """;
    var calls = new int[1];

    var checked =
        CellarReading.dates()
            .checkAgainstPublication(
                Map.of(actId, List.of(entry, apply)),
                Map.of(actId, publication),
                act -> {
                  calls[0]++;
                  return EnactedDates.parseArticles(
                      act, new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
                });

    assertThat(calls[0]).isEqualTo(1);
    assertThat(checked.dates().get(actId))
        .extracting(ActDate::kind, ActDate::date, ActDate::source)
        .containsExactly(
            tuple(Kind.ENTRY_INTO_FORCE, LocalDate.of(2020, 7, 2), Source.CLAUSE_AND_JOURNAL),
            tuple(Kind.APPLICATION, LocalDate.of(2020, 8, 1), Source.TEXT));
  }

  @Test
  void keepsCellarsRightDateWhenPublicationCommentHasWrongOffset() {
    var actId = new ActIdentifier("32018R0863");
    var clause =
        new Clause(
            Anchor.PUBLICATION,
            20,
            List.of(article("3")),
            List.of(),
            List.of(),
            "DATPUB +20 V ART 3");
    var cellarDate = new ActDate(LocalDate.of(2018, 6, 14), Kind.ENTRY_INTO_FORCE, false, clause);
    var publication =
        new Publication(
            null, Map.of(), new Publication.Journal("L", null, 148, LocalDate.of(2018, 6, 13)));

    var checked =
        CellarReading.dates()
            .checkAgainstPublication(
                Map.of(actId, List.of(cellarDate)),
                Map.of(actId, publication),
                act ->
                    enactedArticle(
                        act,
                        "3",
                        "This Regulation shall enter into force on the day following that of its"
                            + " publication."));

    assertThat(checked.dates().get(actId))
        .singleElement()
        .satisfies(d -> {
          assertThat(d.date()).isEqualTo(LocalDate.of(2018, 6, 14));
          assertThat(d.source()).isEqualTo(Source.CELLAR);
        });
  }

  @Test
  void confirmsRetroactiveDateAndMarksUnclassifiedConflictAsNotConfirmed() {
    var retroactiveAct = new ActIdentifier("32017R2213");
    var retroactive =
        new ActDate(
            LocalDate.of(2017, 2, 18),
            Kind.ENTRY_INTO_FORCE,
            false,
            new Clause(
                Anchor.PUBLICATION,
                null,
                List.of(article("2")),
                List.of(),
                List.of(),
                "DATPUB V ART 2"));
    var retroactivePub =
        new Publication(
            null, Map.of(), new Publication.Journal("L", null, 316, LocalDate.of(2017, 12, 1)));

    var unknownAct = new ActIdentifier("32017D0713(01)");
    var unknownDate =
        new ActDate(
            LocalDate.of(2017, 7, 28),
            Kind.ENTRY_INTO_FORCE,
            false,
            new Clause(Anchor.PUBLICATION, 20, List.of(), List.of(), List.of(), "DATPUB +20"));
    var unknownPub =
        new Publication(
            null, Map.of(), new Publication.Journal("C", null, 224, LocalDate.of(2017, 7, 13)));

    var checked =
        CellarReading.dates()
            .checkAgainstPublication(
                Map.of(retroactiveAct, List.of(retroactive), unknownAct, List.of(unknownDate)),
                Map.of(retroactiveAct, retroactivePub, unknownAct, unknownPub),
                act ->
                    act.equals(retroactiveAct)
                        ? enactedArticle(
                            act,
                            "2",
                            "This Regulation shall enter into force with retroactive effect as from"
                                + " <DATE ISO=\"20170218\">18 February 2017</DATE>.")
                        : List.of());

    assertThat(checked.dates().get(retroactiveAct))
        .singleElement()
        .satisfies(d -> {
          assertThat(d.date()).isEqualTo(LocalDate.of(2017, 2, 18));
          assertThat(d.source()).isEqualTo(Source.CELLAR);
        });
    assertThat(checked.dates().get(unknownAct))
        .singleElement()
        .satisfies(d -> {
          assertThat(d.date()).isEqualTo(LocalDate.of(2017, 7, 28));
          assertThat(d.source()).isEqualTo(Source.NOT_CONFIRMED);
        });
  }

  @Test
  void usesCheckedEntryIntoForceDateForOriginalVersion() {
    var id = new ActIdentifier("32020R0910");
    var work =
        new SparqlResult(
            List.of("eli", "type", "dateOfDocument", "entryIntoForce"),
            List.of(
                new SparqlResult.Row(
                    Map.of(
                        "eli",
                        "http://data.europa.eu/eli/reg_impl/2020/910/oj",
                        "type",
                        "http://publications.europa.eu/resource/authority/resource-type/REG_IMPL",
                        "dateOfDocument",
                        "2020-06-30",
                        "entryIntoForce",
                        "2020-07-06"))));
    var dates = datesResult("32020R0910", "2020-07-06");
    var publications = publication2020_910();

    var act =
        CellarReading.assembler()
            .act(
                id,
                work,
                result(),
                noLanguages(),
                dates,
                noTitles(),
                noAmendments(),
                publications,
                new SparqlResult(List.of(), List.of()),
                a ->
                    enactedArticle(
                        a,
                        "5",
                        "This Regulation shall enter into force on the day following that of its"
                            + " publication."))
            .orElseThrow();

    assertThat(act.timeline().versions().getFirst().date()).isEqualTo(LocalDate.of(2020, 7, 2));
  }

  @Test
  void readsAnUnconsolidatedActWithItsOwnPublicationAndCheckedOriginalFrom() {
    var amendingAct = new ActIdentifier("32020R0910");
    var act = RecordedActs.act(amendingAct);

    assertThat(reference(act, amendingAct.celex())).hasValue("OJ L 208, 1.7.2020");
    assertThat(act.timeline().versions())
        .singleElement()
        .satisfies(original -> {
          assertThat(original.kind()).isEqualTo(Version.Kind.ORIGINAL);
          assertThat(original.date()).isEqualTo(LocalDate.of(2020, 7, 2));
        });
  }

  @Test
  void fallsBackFromCheckedDateToActQueryThenDocumentDateForOriginalVersion() {
    var id = new ActIdentifier("32020R0910");
    var workWithRaw =
        new SparqlResult(
            List.of("eli", "type", "dateOfDocument", "entryIntoForce"),
            List.of(
                new SparqlResult.Row(
                    Map.of(
                        "eli",
                        "http://data.europa.eu/eli/reg_impl/2020/910/oj",
                        "type",
                        "http://publications.europa.eu/resource/authority/resource-type/REG_IMPL",
                        "dateOfDocument",
                        "2020-06-30",
                        "entryIntoForce",
                        "2020-07-06"))));
    var workOnlyDoc =
        new SparqlResult(
            List.of("eli", "type", "dateOfDocument", "entryIntoForce"),
            List.of(
                new SparqlResult.Row(
                    Map.of(
                        "eli",
                        "http://data.europa.eu/eli/reg_impl/2020/910/oj",
                        "type",
                        "http://publications.europa.eu/resource/authority/resource-type/REG_IMPL",
                        "dateOfDocument",
                        "2020-06-30",
                        "entryIntoForce",
                        "1001-01-01"))));

    var fromRaw =
        CellarReading.assembler()
            .act(
                id,
                workWithRaw,
                result(),
                noLanguages(),
                noDates(),
                noTitles(),
                noAmendments(),
                noPublications(),
                UNKNOWN)
            .orElseThrow();
    var fromDoc =
        CellarReading.assembler()
            .act(
                id,
                workOnlyDoc,
                result(),
                noLanguages(),
                noDates(),
                noTitles(),
                noAmendments(),
                noPublications(),
                UNKNOWN)
            .orElseThrow();

    assertThat(fromRaw.timeline().versions().getFirst().date()).isEqualTo(LocalDate.of(2020, 7, 6));
    assertThat(fromDoc.timeline().versions().getFirst().date())
        .isEqualTo(LocalDate.of(2020, 6, 30));
  }

  @Test
  void correctsAmendmentFromDateWhenAmendingActDateIsCorrectedAndSkipsAmbiguousMapping() {
    var work =
        new SparqlResult(
            List.of("eli", "type", "dateOfDocument", "entryIntoForce"),
            List.of(workRow("http://data.europa.eu/eli/reg_impl/2015/1998/oj")));
    var dates = datesResult("32020R0910", "2020-07-06");
    var amendments =
        new SparqlResult(
            List.of("subject", "location", "role", "from", "until", "languages"),
            List.of(
                new SparqlResult.Row(
                    Map.of(
                        "subject",
                        "32020R0910",
                        "location",
                        "{AN|http://publications.europa.eu/resource/authority/fd_370/AN}"
                            + " {PO|http://publications.europa.eu/resource/authority/fd_370/PO}"
                            + " 11.1.2",
                        "role",
                        "{R|http://publications.europa.eu/resource/authority/fd_375/R}",
                        "from",
                        "2020-07-06",
                        "until",
                        "2020-07-06")),
                new SparqlResult.Row(
                    Map.of(
                        "subject",
                        "32020R0910",
                        "location",
                        "{AN|http://publications.europa.eu/resource/authority/fd_370/AN}"
                            + " {PO|http://publications.europa.eu/resource/authority/fd_370/PO}"
                            + " 11.1.3",
                        "role",
                        "{R|http://publications.europa.eu/resource/authority/fd_375/R}",
                        "from",
                        "2020-07-06"))));
    var publications = publication2020_910();

    var act =
        CellarReading.assembler()
            .act(
                AVSEC,
                work,
                result(),
                noLanguages(),
                dates,
                noTitles(),
                amendments,
                publications,
                new SparqlResult(List.of(), List.of()),
                a ->
                    enactedArticle(
                        a,
                        "5",
                        "This Regulation shall enter into force on the day following that of its"
                            + " publication."))
            .orElseThrow();

    assertThat(act.amendments())
        .hasSize(2)
        .allSatisfy(a -> assertThat(a.from()).isEqualTo(LocalDate.of(2020, 7, 2)));
    assertThat(act.amendments().getFirst().until()).isEqualTo(LocalDate.of(2020, 7, 6));

    // When the same amending act also has a non-publication date on 2020-07-06, mapping is
    // ambiguous.
    var ambiguousDates =
        new SparqlResult(
            List.of("subject", "property", "date", "type", "comment"),
            List.of(
                dates.rows().getFirst(),
                new SparqlResult.Row(
                    Map.of(
                        "subject",
                        "32020R0910",
                        "property",
                        CDM + "resource_legal_date_entry-into-force",
                        "date",
                        "2020-07-06",
                        "type",
                        "{MA/PART|http://publications.europa.eu/resource/authority/fd_335/MA%2FPART}",
                        "comment",
                        "{V|http://publications.europa.eu/resource/authority/fd_335/V}"
                            + " {ART|http://publications.europa.eu/resource/authority/fd_335/ART}"
                            + " 6"))));

    var untouched =
        CellarReading.assembler()
            .act(
                AVSEC,
                work,
                result(),
                noLanguages(),
                ambiguousDates,
                noTitles(),
                amendments,
                publications,
                new SparqlResult(List.of(), List.of()),
                a ->
                    enactedArticle(
                        a,
                        "5",
                        "This Regulation shall enter into force on the day following that of its"
                            + " publication."))
            .orElseThrow();

    assertThat(untouched.amendments())
        .hasSize(2)
        .allSatisfy(a -> assertThat(a.from()).isEqualTo(LocalDate.of(2020, 7, 6)));
  }

  private static List<EnactedDates.Article> enactedArticle(
      ActIdentifier act, String articleNumber, String body) {
    var xml =
        """
        <?xml version="1.0" encoding="utf-8"?>
        <ACT>
          <ENACTING.TERMS>
            <ARTICLE IDENTIFIER="00%s">
              <TI.ART>Article %s</TI.ART>
              <ALINEA>%s</ALINEA>
            </ARTICLE>
          </ENACTING.TERMS>
        </ACT>
        """
            .formatted(articleNumber, articleNumber, body);
    return EnactedDates.parseArticles(
        act, new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
  }

  private static SparqlResult datesResult(String celex, String date) {
    return new SparqlResult(
        List.of("subject", "property", "date", "type", "comment"),
        List.of(
            new SparqlResult.Row(
                Map.of(
                    "subject",
                    celex,
                    "property",
                    CDM + "resource_legal_date_entry-into-force",
                    "date",
                    date,
                    "type",
                    "{EV|http://publications.europa.eu/resource/authority/fd_335/EV}",
                    "comment",
                    "{DATPUB|http://publications.europa.eu/resource/authority/fd_335/DATPUB} +1"
                        + " {V|http://publications.europa.eu/resource/authority/fd_335/V}"
                        + " {ART|http://publications.europa.eu/resource/authority/fd_335/ART}"
                        + " 5"))));
  }

  private static SparqlResult publication2020_910() {
    return new SparqlResult(
        List.of("subject", "eli", "code", "title", "issueCollection", "issue", "issuePublished"),
        List.of(
            new SparqlResult.Row(
                Map.of(
                    "subject",
                    "32020R0910",
                    "eli",
                    "http://data.europa.eu/eli/reg_impl/2020/910/oj",
                    "code",
                    "ENG",
                    "title",
                    "Commission Implementing Regulation (EU) 2020/910",
                    "issueCollection",
                    "http://publications.europa.eu/resource/authority/document-collection/OJ-L",
                    "issue",
                    "208",
                    "issuePublished",
                    "2020-07-01"))));
  }

  @Test
  void readsAnActsTitleInEachLanguage() {
    var act = act(AVSEC);

    assertThat(act.titles()).hasSize(23).doesNotContainKey(Language.GLE);
    assertThat(act.title(Language.ENG))
        .hasValue(
            "Commission Implementing Regulation (EU) 2015/1998 of 5 November 2015 laying down"
                + " detailed measures for the implementation of the common basic standards on"
                + " aviation security (Text with EEA relevance)");
    assertThat(act.title(Language.FRA))
        .hasValueSatisfying(
            t -> assertThat(t).startsWith("Règlement d'exécution (UE) 2015/1998 de la Commission"));
  }

  @Test
  void reportsTwoTitlesInOneLanguageAsCellarsData() {
    var twice =
        new SparqlResult(
            List.of("code", "title"),
            List.of(
                new SparqlResult.Row(Map.of("code", "ENG", "title", "One")),
                new SparqlResult.Row(Map.of("code", "ENG", "title", "Two"))));

    assertThatExceptionOfType(CellarException.class)
        .isThrownBy(() ->
            CellarReading.assembler()
                .act(
                    AVSEC,
                    work(Map.of()),
                    result(),
                    noLanguages(),
                    noDates(),
                    twice,
                    noAmendments(),
                    noPublications(),
                    UNKNOWN))
        .withMessageStartingWith("Cellar's data for 32015R1998: several titles in ENG");
  }

  @Test
  void readsWhatOtherActsDidToItsProvisions() {
    var amendments = act(AVSEC).amendments();

    assertThat(amendments).hasSize(386);
    assertThat(amendments)
        .filteredOn(amendment -> amendment.location().code().equals("AN PO 8.1.2.3 PTA (c)"))
        .extracting(Amendment::act, Amendment::role, Amendment::from)
        .contains(
            tuple(new ActIdentifier("32026R0449"), Role.REPLACEMENT, LocalDate.of(2026, 10, 1)));
    // Cellar has no day for the amendments by 2019/413.
    assertThat(amendments)
        .filteredOn(amendment -> amendment.act().celex().equals("32019R0413"))
        .extracting(Amendment::from)
        .containsOnlyNulls();
    // 2017/837 corrects the Swedish and the Polish texts only.
    assertThat(amendments)
        .filteredOn(amendment -> amendment.act().celex().equals("32017R0837"))
        .flatExtracting(Amendment::languages)
        .containsOnly(Language.SWE, Language.POL);
  }

  @Test
  void findsTheAmendmentsBetweenTwoVersionsAtTheOccurrencesOfTheirTexts() {
    var act = act(AVSEC);
    var from = version(act.timeline().versions(), "02015R1998-20260101");
    var to = version(act.timeline().versions(), "02015R1998-20260322");

    var amended =
        HISTORY.amended(
            act,
            from,
            to,
            untagged("anx", "anx/pnt_6.8.1", "anx/pnt_6.8.1.8", "anx/pnt_8.1.2.3/pnt_c"),
            untagged("anx", "anx/pnt_6.8.1", "anx/pnt_8.1.2.3/pnt_c", "anx/pnt_8.1.4.8"),
            Language.ENG);

    // A deletion is found at the occurrence of the earlier text. An addition is found at the
    // occurrence of the
    // later text.
    assertThat(amended.of("anx/pnt_6.8.1.8", true))
        .extracting(Amendment::act, Amendment::role)
        .containsExactly(tuple(new ActIdentifier("32026R0449"), Role.DELETION));
    assertThat(amended.of("anx/pnt_8.1.4.8", true))
        .extracting(Amendment::role)
        .containsExactly(Role.ADDITION);
    // Point 6.8.1.8 is numbered under 6.8.1, but legal-text keeps it beside 6.8.1. Its deletion
    // counts for 6.8.1 when 6.8.1 is deleted whole. It does not count when only the own words of
    // 6.8.1 changed.
    assertThat(amended.of("anx/pnt_6.8.1", true))
        .extracting(Amendment::role)
        .contains(Role.DELETION);
    assertThat(amended.of("anx/pnt_6.8.1", false)).isEmpty();
    // 2026/449 replaces it from 1 October 2026. That is after the later version.
    assertThat(amended.of("anx/pnt_8.1.2.3/pnt_c", false)).isEmpty();
  }

  /** Returns the occurrences {@code eIds} of a text that tags none of them. */
  private static TextTags untagged(String... eIds) {
    return new TextTags(
        List.of(eIds), Set.of(eIds), Map.of(), Map.of(), Set.of(), Map.of(), Map.of(), Set.of());
  }

  @Test
  void findsNoAmendmentOfALanguageVersionInAnother() {
    var act = act(AVSEC);
    var occurrences = untagged("anx", "anx/pnt_8.3.1");

    var from = version(act.timeline().versions(), "02015R1998-20160229");
    var to = version(act.timeline().versions(), "02015R1998-20170607");

    assertThat(
            HISTORY
                .amended(act, from, to, occurrences, occurrences, Language.ENG)
                .of("anx/pnt_8.3.1", false))
        .isEmpty();
    assertThat(
            HISTORY
                .amended(act, from, to, occurrences, occurrences, Language.SWE)
                .of("anx/pnt_8.3.1", false))
        .extracting(amendment -> amendment.act().celex())
        .containsExactly("32017R0837");
  }

  @Test
  void anActCellarDoesNotKnowIsNone() {
    var none = new SparqlResult(List.of("eli"), List.of());

    assertThat(
            CellarReading.assembler().act(AVSEC, none, none, none, none, none, none, none, UNKNOWN))
        .isEmpty();
  }

  @Test
  void identifiesAnActByItsEli() {
    var eli = new Eli("reg_impl", 2015, "1998");

    assertThat(
            CellarReading.assembler()
                .identity("the ELI " + eli, recorded("act-by-eli-reg_impl-2015-1998.json")))
        .hasValue(AVSEC);
  }

  @Test
  void identifiesAnActByTheCelexNumberOfAConsolidatedVersion() {
    assertThat(
            CellarReading.assembler()
                .identity(
                    "the version 02015R1998-20260322",
                    recorded("act-by-version-02015R1998-20260322.json")))
        .hasValue(AVSEC);
  }

  @Test
  void reportsVersionsTheTimelineRefusesAsCellarsData() {
    var twoOnOneDay =
        result(
            consolidation("02015R1998-20260322", "2026-03-22"),
            consolidation("02015R1998-20260322-BIS", "2026-03-22"));

    assertThatExceptionOfType(CellarException.class)
        .isThrownBy(() ->
            CellarReading.assembler()
                .act(
                    AVSEC,
                    work(Map.of()),
                    twoOnOneDay,
                    noLanguages(),
                    noDates(),
                    noTitles(),
                    noAmendments(),
                    noPublications(),
                    UNKNOWN))
        .withMessageStartingWith("Cellar's data for 32015R1998: Two versions on one day")
        .withCauseInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void keepsOriginalTextForLanguagesWithoutSameDayConsolidation() {
    var sameDayConsolidation = result(consolidation("02015R1998-20151115", "2015-11-15"));
    var languages =
        languages(
            formex("32015R1998", "ENG"),
            formex("32015R1998", "FRA"),
            formex("32015R1998", "DEU"),
            formex("02015R1998-20151115", "DEU"));

    var timeline =
        CellarReading.assembler()
            .act(
                AVSEC,
                work(Map.of()),
                sameDayConsolidation,
                languages,
                noDates(),
                noTitles(),
                noAmendments(),
                noPublications(),
                UNKNOWN)
            .orElseThrow()
            .timeline();

    assertThat(timeline.versions()).hasSize(2);

    var english = VERSIONS.in(timeline, Language.ENG).orElseThrow();
    assertThat(english.versions()).hasSize(1);
    assertThat(english.first().celex()).isEqualTo("32015R1998");
    assertThat(english.first().kind()).isEqualTo(Version.Kind.ORIGINAL);

    var german = VERSIONS.in(timeline, Language.DEU).orElseThrow();
    assertThat(german.versions()).hasSize(1);
    assertThat(german.first().celex()).isEqualTo("02015R1998-20151115");
    assertThat(german.first().kind()).isEqualTo(Version.Kind.CONSOLIDATED);
  }

  @Test
  void reportsAnActWithTwoElisAsCellarsData() {
    var twoElis =
        new SparqlResult(
            List.of("eli", "type", "entryIntoForce"),
            List.of(
                workRow("http://data.europa.eu/eli/reg_impl/2015/1998/oj"),
                workRow("http://data.europa.eu/eli/reg_impl/2015/1999/oj")));

    assertThatExceptionOfType(CellarException.class)
        .isThrownBy(() ->
            CellarReading.assembler()
                .act(
                    AVSEC,
                    twoElis,
                    result(),
                    noLanguages(),
                    noDates(),
                    noTitles(),
                    noAmendments(),
                    noPublications(),
                    UNKNOWN))
        .withMessageStartingWith("Cellar's data for 32015R1998: several ELIs");
  }

  @Test
  void readsAnActsEliOfAnyTemplate() {
    var work =
        new SparqlResult(
            List.of("eli", "type", "entryIntoForce"),
            List.of(workRow("http://data.europa.eu/eli/dec/C/2026/400/oj")));

    assertThat(
            CellarReading.assembler()
                .act(
                    AVSEC,
                    work,
                    result(),
                    noLanguages(),
                    noDates(),
                    noTitles(),
                    noAmendments(),
                    noPublications(),
                    UNKNOWN))
        .hasValueSatisfying(act -> assertThat(act.eli()).isEqualTo(new Eli("dec/C/2026/400")));
  }

  @Test
  void readsAnActWithAnEliThatIsntOneWithoutIt() {
    var work =
        new SparqlResult(
            List.of("eli", "type", "entryIntoForce"), List.of(workRow("ELI:L:2023:2616:OJ")));

    assertThat(
            CellarReading.assembler()
                .act(
                    AVSEC,
                    work,
                    result(),
                    noLanguages(),
                    noDates(),
                    noTitles(),
                    noAmendments(),
                    noPublications(),
                    UNKNOWN))
        .hasValueSatisfying(act -> assertThat(act.eli()).isNull());
  }

  @Test
  void reportsAnEliOfTwoActsAsCellarsData() {
    var eli = new Eli("reg_impl", 2015, "1998");
    var twoActs =
        new SparqlResult(
            List.of("celex"),
            List.of(
                new SparqlResult.Row(Map.of("celex", "32015R1998")),
                new SparqlResult.Row(Map.of("celex", "32015R1999"))));

    assertThatExceptionOfType(CellarException.class)
        .isThrownBy(() -> CellarReading.assembler().identity("the ELI " + eli, twoActs))
        .withMessageStartingWith("Cellar's data for the ELI reg_impl/2015/1998: several acts");
  }

  /** act.rq's answer: one row for 2015/1998, with {@code more} values. */
  private static SparqlResult work(Map<String, String> more) {
    var values = new HashMap<>(more);
    values.putAll(workRow("http://data.europa.eu/eli/reg_impl/2015/1998/oj").values());
    return new SparqlResult(List.copyOf(values.keySet()), List.of(new SparqlResult.Row(values)));
  }

  private static SparqlResult.Row workRow(String eli) {
    return new SparqlResult.Row(
        Map.of(
            "eli",
            eli,
            "type",
            "http://publications.europa.eu/resource/authority/resource-type/REG_IMPL",
            "entryIntoForce",
            "2015-11-15"));
  }

  /** versions.rq's answer: one row per consolidation. */
  private static SparqlResult result(SparqlResult.Row... rows) {
    return new SparqlResult(List.of("version", "date", "pdf", "listed"), List.of(rows));
  }

  /** languages.rq's answer: one row per version and language with Formex. */
  private static SparqlResult languages(SparqlResult.Row... rows) {
    return new SparqlResult(
        List.of("version", "language", "fixities", "formexModified"), List.of(rows));
  }

  /** A row of languages.rq's answer: the version's Formex in the language, without fixities. */
  private static SparqlResult.Row formex(String version, String language) {
    return new SparqlResult.Row(
        Map.of(
            "version",
            version,
            "language",
            language,
            "fixities",
            "",
            "formexModified",
            "2015-11-23T08:58:11.083+01:00"));
  }

  private static SparqlResult noLanguages() {
    return languages();
  }

  /** dates.rq's answer: one row per date. */
  private static SparqlResult dates(SparqlResult.Row... rows) {
    return new SparqlResult(
        List.of("subject", "property", "date", "type", "comment"), List.of(rows));
  }

  /** A date of entry into force, with its type. */
  private static SparqlResult.Row dateRow(
      String subject, String date, String type, String comment) {
    return new SparqlResult.Row(
        Map.of(
            "subject",
            subject,
            "property",
            CDM + "resource_legal_date_entry-into-force",
            "date",
            date,
            "type",
            "{" + type + "|x}",
            "comment",
            comment));
  }

  /** A date of transposition of a directive. It has no type. */
  private static SparqlResult.Row transpositionRow(String subject, String date, String comment) {
    return new SparqlResult.Row(
        Map.of(
            "subject",
            subject,
            "property",
            CDM + "directive_date_transposition",
            "date",
            date,
            "comment",
            comment));
  }

  private static Provision article(String number) {
    return new Provision(Provision.Type.ARTICLE, number);
  }

  /** titles.rq's answer, with no titles. */
  private static SparqlResult noTitles() {
    return new SparqlResult(List.of("code", "title"), List.of());
  }

  /** publications.rq's answer, with no publications. */
  private static SparqlResult noPublications() {
    return new SparqlResult(List.of("subject", "eli", "code", "title"), List.of());
  }

  private static SparqlResult noAmendments() {
    return new SparqlResult(
        List.of("subject", "location", "role", "from", "until", "languages"), List.of());
  }

  /** dates.rq's answer, with no dates. */
  private static SparqlResult noDates() {
    return new SparqlResult(List.of("subject", "date", "type", "comment"), List.of());
  }

  private static SparqlResult.Row consolidation(String celex, String date) {
    return new SparqlResult.Row(Map.of("version", celex, "date", date, "pdf", "1"));
  }

  private static Act act(ActIdentifier id) {
    return RecordedActs.act(id);
  }

  private static Version version(List<Version> versions, String celex) {
    return versions.stream().filter(v -> v.celex().equals(celex)).findFirst().orElseThrow();
  }

  private static SparqlResult recorded(String name) {
    return RecordedActs.answer(name);
  }
}
