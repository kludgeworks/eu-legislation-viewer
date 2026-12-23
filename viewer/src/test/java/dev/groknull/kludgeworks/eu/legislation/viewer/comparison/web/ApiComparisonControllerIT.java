// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.groknull.kludgeworks.eu.legislation.viewer.ApiConfiguration;
import dev.groknull.kludgeworks.eu.legislation.viewer.RuleBooks;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Acts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Citations;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CitedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.DatesOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Histories;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Laws;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.OneActCellar;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Texts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheLawOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.CatalogueApis;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attributed;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attributions;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparison;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparisons;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Sibling;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Tag;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.DifferenceId;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.MadeBy;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Versions;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.application.ComparedTextService;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.Asking;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.TheChangesOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.WhenItApplies;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.WhoMadeIt;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.NeighboursOfAText;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Content;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outline;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.PublicText;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Tagging;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.io.UnsupportedEncodingException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.hateoas.EntityModel;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Tests the comparisons of an act in the API, with the catalogue, the content and the comparisons
 * mocked. The act is the act of {@link OneActCellar}, compared in English between its
 * consolidations of 15 March 2021 and 31 December 2021. The rules of the domain are not mocked:
 * they tell which text shows the law on a day, which acts are between the two texts, and who made
 * the difference.
 */
@WebMvcTest(ApiComparisonController.class)
@Import({
  ApiConfiguration.class,
  ActComparisonLinks.class,
  FragmentFixtures.ActLinks.class,
  ComparisonLinks.class,
  ComparisonModelAssembler.class,
  ComparisonPreparingModelAssembler.class,
  DifferenceModelAssembler.class,
  ComparedTextService.class,
  ApiComparisonControllerIT.HistoryRules.class
})
class ApiComparisonControllerIT {
  private static final TheHistory HISTORY = RuleBooks.catalogue(TheHistory.class);
  private static final TheVersions VERSIONS = RuleBooks.catalogue(TheVersions.class);
  private static final WhoMadeIt WHO = RuleBooks.comparison(WhoMadeIt.class);
  private static final DatesOfAnAct DATES = RuleBooks.catalogue(DatesOfAnAct.class);
  private static final TheLawOfAnAct LAW = RuleBooks.catalogue(TheLawOfAnAct.class);

  /** The history of an act, from the rule book of the catalogue: the test slice has no rules. */
  @TestConfiguration(proxyBeanMethods = false)
  static class HistoryRules {
    @Bean
    TheHistory theHistory() {
      return HISTORY;
    }

    @Bean
    TheLawOfAnAct theLawOfAnAct() {
      return LAW;
    }

    @Bean
    DatesOfAnAct datesOfAnAct() {
      return DATES;
    }

    @Bean
    WhenItApplies whenItApplies() {
      return RuleBooks.comparison(WhenItApplies.class);
    }

    @Bean
    TheChangesOfAnAct theChangesOfAnAct() {
      return RuleBooks.comparison(TheChangesOfAnAct.class);
    }

    @Bean
    NeighboursOfAText neighboursOfAText() {
      return RuleBooks.comparison(NeighboursOfAText.class);
    }

    @Bean
    WhoMadeIt whoMadeIt() {
      return WHO;
    }

    @Bean
    TheVersions theVersions() {
      return VERSIONS;
    }

    @Bean
    Citations citations() {
      return RuleBooks.catalogue(Citations.class);
    }
  }

  private static final String ACT = "http://localhost/api/acts/32015R1998";
  private static final String COMPARISON =
      "/api/acts/32015R1998/comparisons/2021-03-15..2021-12-31";
  private static final String DELETED_POINT =
      COMPARISON + "/texts/eng/differences/deleted/anx/pnt_6.1.3";
  private static final String INSERTED_POINT = COMPARISON + "/texts/eng/differences/anx/pnt_6.1.3";
  private static final TextId EARLIER = new TextId(1);
  private static final TextId LATER = new TextId(2);
  private static final PublicText.Occurrence SHOWN =
      new PublicText.Occurrence(
          "anx/pnt_1.2",
          "point",
          "1.2.",
          null,
          null,
          List.of(),
          List.of(new PublicText.Text("Screening.", "<ins>Screening.</ins>", List.of())));

  @Autowired MockMvcTester mvc;
  @Autowired ActComparisonLinks actLinks;
  @MockitoBean Acts acts;
  @MockitoBean Texts texts;
  @MockitoBean Comparisons comparisons;
  @MockitoBean Attributions attributions;
  @MockitoBean Content content;
  @MockitoBean Laws laws;
  @MockitoBean Histories histories;

  @BeforeEach
  void act() {
    CatalogueApis.answer(histories, laws);
    when(laws.of(any(), any(), any()))
        .thenAnswer(
            asked -> LAW.of(asked.getArgument(0), asked.getArgument(1), asked.getArgument(2)));
    when(histories.overTime(any(Act.class), any()))
        .thenAnswer(asked -> HISTORY.of(asked.getArgument(0), asked.getArgument(1)));
    when(histories.compared(any(), any(), any(), any(), any(), any()))
        .thenAnswer(asked ->
            HISTORY.comparedDays(
                asked.getArgument(0),
                asked.getArgument(1),
                asked.getArgument(2),
                asked.getArgument(3),
                asked.getArgument(4),
                asked.getArgument(5)));
    when(acts.find(any(ActIdentifier.class))).thenReturn(Optional.empty());
    when(acts.find(OneActCellar.CELEX)).thenReturn(Optional.of(OneActCellar.ACT));
    when(content.outline(any())).thenReturn(Optional.empty());
    when(content.publicOccurrence(any(Element.class))).thenReturn(SHOWN);
    when(content.publicWording(any(Element.class)))
        .thenReturn(
            new PublicText.Edited(
                "",
                "Screening.",
                List.of(new PublicText.Run(PublicText.Run.Op.INSERT, "Screening."))));
    var difference = FragmentFixtures.difference();
    when(comparisons.between(EARLIER, LATER))
        .thenReturn(
            Optional.of(new Comparison(EARLIER, LATER, List.of(difference), List.of(), null)));
    when(comparisons.difference(EARLIER, LATER, new DifferenceId(false, "anx/pnt_1.2")))
        .thenReturn(Optional.of(difference));
    when(attributions.of(any(), any(), any(), any(), any()))
        .thenAnswer(asked -> {
          Act act = asked.getArgument(0);
          Versions versions = asked.getArgument(1);
          Version from = asked.getArgument(2);
          Version to = asked.getArgument(3);
          return Optional.of(
              new Attributions.Compared(
                  new Comparison(EARLIER, LATER, List.of(difference), List.of(), null),
                  LATER,
                  Outline.empty(),
                  Outline.empty(),
                  HISTORY.amended(
                      act,
                      from,
                      to,
                      TextTags.of(Outline.empty(), Tagging.none()),
                      TextTags.of(Outline.empty(), Tagging.none()),
                      versions.language()),
                  List.of(
                      Asking.attributed(
                          WHO,
                          act,
                          versions.included(),
                          from,
                          to,
                          difference,
                          List.of(),
                          List.of()))));
        });
  }

  @Test
  void looksTheComparisonOfTwoDaysUpAtTheTextsThatShowTheLawOnThem() {
    assertThat(
            mvc.get()
                .uri("/api/acts/32015R1998/comparisons?from=2016-03-01&to=2022-01-10&language=eng"))
        .hasStatus(HttpStatus.SEE_OTHER)
        .headers()
        .hasValue(
            HttpHeaders.LOCATION,
            ACT
                + "/comparisons/2015-11-30..2021-12-31/texts/eng"
                + "?fromDay=2016-03-01&toDay=2022-01-10");
    assertThat(
            mvc.get()
                .uri("/api/acts/32015R1998/comparisons?from=2015-11-30&to=2021-12-31&language=eng"))
        .headers()
        .hasValue(HttpHeaders.LOCATION, ACT + "/comparisons/2015-11-30..2021-12-31/texts/eng");
  }

  /**
   * 2019/103 is in force from 1 February 2019, and the text of 31 December 2021 is the first that
   * includes it. Thus that text shows the law on 1 June 2021, not the text of 15 March 2021 that
   * applies on that day.
   */
  @Test
  void looksADayUpAtTheFirstTextThatIncludesAnActThatAppliesOnIt() {
    assertThat(
            mvc.get()
                .uri("/api/acts/32015R1998/comparisons?from=2021-06-01&to=2022-01-10&language=eng"))
        .hasStatus(HttpStatus.SEE_OTHER)
        .headers()
        .hasValue(
            HttpHeaders.LOCATION,
            ACT
                + "/comparisons/2021-12-31..2021-12-31/texts/eng"
                + "?fromDay=2021-06-01&toDay=2022-01-10");
  }

  @Test
  void refusesALookupThatLacksADateOrHasThemReversed() {
    assertThat(mvc.get().uri("/api/acts/32015R1998/comparisons?from=2021-06-01&language=eng"))
        .hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(
            mvc.get()
                .uri("/api/acts/32015R1998/comparisons?from=2022-01-10&to=2021-06-01&language=eng"))
        .hasStatus(HttpStatus.BAD_REQUEST);
  }

  @Test
  void listsTheDifferencesWithTheirTagsAndLinks() throws UnsupportedEncodingException {
    textsAre(new Text.Ready(EARLIER), new Text.Ready(LATER));

    var comparison = json(mvc.get().uri(COMPARISON + "/texts/eng").exchange());

    assertThat(comparison.at("/from").asString()).isEqualTo("2021-03-15");
    assertThat(comparison.at("/to").asString()).isEqualTo("2021-12-31");
    assertThat(comparison.at("/language").asString()).isEqualTo("eng");
    var difference = comparison.at("/_embedded/item/0");
    assertThat(difference.at("/eId").asString()).isEqualTo("anx/pnt_1.2");
    assertThat(difference.at("/kind").asString()).isEqualTo("changed");
    assertThat(difference.at("/inserted").asInt()).isEqualTo(3);
    assertThat(difference.at("/tags/0/act").asString()).isEqualTo("32019R0103");
    assertThat(difference.at("/_links/self/href").asString())
        .isEqualTo(ACT + "/comparisons/2021-03-15..2021-12-31/texts/eng/differences/anx/pnt_1.2");
    assertThat(comparison.at("/_links/up/href").asString()).isEqualTo(ACT);
    assertThat(comparison.at("/_links/av:difference/href").asString())
        .isEqualTo(ACT + "/comparisons/2021-03-15..2021-12-31/texts/eng/differences/{+difference}");
  }

  @Test
  void givesTheDaysOfTheLawAndTheAmendingActsBetweenTheTexts() throws UnsupportedEncodingException {
    textsAre(new Text.Ready(EARLIER), new Text.Ready(LATER));

    var comparison = json(mvc.get().uri(COMPARISON + "/texts/eng?toDay=2022-01-10").exchange());

    assertThat(comparison.at("/fromDay").asString()).isEqualTo("2021-03-15");
    assertThat(comparison.at("/toDay").asString()).isEqualTo("2022-01-10");
    assertThat(comparison.at("/amendingActs").valueStream().map(act -> act.at("/act").asString()))
        .containsExactly("32019R0103", "32019R1583", "32020R0910");
    assertThat(comparison.at("/amendingActs/0/cited").asString()).isEqualTo("2019/103");
    assertThat(comparison.at("/madeBy").asString()).isEqualTo("32019R0103");
    assertThat(comparison.at("/_links/self/href").asString())
        .isEqualTo(ACT + "/comparisons/2021-03-15..2021-12-31/texts/eng?toDay=2022-01-10");
    assertThat(comparison.at("/_embedded/item/0/_links/self/href").asString())
        .isEqualTo(
            ACT
                + "/comparisons/2021-03-15..2021-12-31/texts/eng/differences/anx/pnt_1.2"
                + "?toDay=2022-01-10");
  }

  @Test
  void givesTheDaysOfTheVersionsWhereTheAddressHasNoDays() throws UnsupportedEncodingException {
    textsAre(new Text.Ready(EARLIER), new Text.Ready(LATER));

    var comparison = json(mvc.get().uri(COMPARISON + "/texts/eng").exchange());

    assertThat(comparison.at("/fromDay").asString()).isEqualTo("2021-03-15");
    assertThat(comparison.at("/toDay").asString()).isEqualTo("2021-12-31");
  }

  @Test
  void doesNotFindAComparisonOnADayThatItsVersionDoesNotShow() {
    textsAre(new Text.Ready(EARLIER), new Text.Ready(LATER));

    assertThat(mvc.get().uri(COMPARISON + "/texts/eng?toDay=2026-03-22"))
        .hasStatus(HttpStatus.NOT_FOUND);
    assertThat(mvc.get().uri(COMPARISON + "/texts/eng?fromDay=2021-06-01"))
        .hasStatus(HttpStatus.NOT_FOUND);
    assertThat(mvc.get().uri(COMPARISON + "/texts/eng?toDay=never"))
        .hasStatus(HttpStatus.BAD_REQUEST);
  }

  @Test
  void saysWhoMadeADifferenceAndFromWhenTheChangeApplies() throws UnsupportedEncodingException {
    textsAre(new Text.Ready(EARLIER), new Text.Ready(LATER));

    var difference =
        json(mvc.get().uri(COMPARISON + "/texts/eng").exchange()).at("/_embedded/item/0");

    assertThat(difference.at("/madeBy/acts/0/act").asString()).isEqualTo("32019R0103");
    assertThat(difference.at("/madeBy/acts/0/cited").asString()).isEqualTo("2019/103");
    assertThat(difference.at("/madeBy/candidates").isEmpty()).isTrue();
    assertThat(difference.at("/madeBy/steps/0/text").asString()).isEqualTo("2021-12-31");
    assertThat(difference.at("/madeBy/steps/0/acts/0").asString()).isEqualTo("32019R0103");
    assertThat(difference.at("/madeBy/steps/0/modification").asString()).isEqualTo("replaced");
    assertThat(difference.at("/madeBy/modification").isNull()).isTrue();
    var applies = difference.at("/applies/0");
    assertThat(applies.at("/kind").asString()).isEqualTo("applies");
    assertThat(applies.at("/act").asString()).isEqualTo("32019R0103");
    assertThat(applies.at("/when").asString()).isEqualTo("fromMoreThanOneDay");
    assertThat(applies.at("/day").asString()).isEqualTo("2019-02-01");
    assertThat(applies.at("/starts"))
        .hasToString(
            "[{\"day\":\"2019-02-01\",\"entryIntoForce\":true,\"forPart\":false,"
                + "\"source\":\"cellar\"},"
                + "{\"day\":\"2021-12-31\",\"entryIntoForce\":false,\"forPart\":true,"
                + "\"source\":\"cellar\"}]");
    assertThat(applies.at("/source").asString()).isEqualTo("cellar");
    assertThat(applies.at("/clause/0").asString()).isEqualTo("Article 2");
    assertThat(applies.at("/amendedBy/0").asString()).isEqualTo("32020R0910");
    assertThat(difference.at("/appeared").isNull()).isTrue();
    assertThat(difference.at("/notApplying").isNull()).isTrue();
  }

  @Test
  void answersAComparisonWhoseTextsAreNotReadyWithAccepted() {
    textsAre(new Text.Ready(EARLIER), new Text.Converting(1));

    assertThat(mvc.get().uri(COMPARISON + "/texts/eng"))
        .hasStatus(HttpStatus.ACCEPTED)
        .headers()
        .hasValue(HttpHeaders.RETRY_AFTER, "5");
  }

  @Test
  void limitsAComparisonToOneAmendingAct() throws UnsupportedEncodingException {
    textsAre(new Text.Ready(EARLIER), new Text.Ready(LATER));

    var comparison =
        json(mvc.get().uri(COMPARISON + "/texts/eng?amendingAct=32019R0103").exchange());

    assertThat(comparison.at("/from").asString()).isEqualTo("2021-03-15");
    assertThat(comparison.at("/to").asString()).isEqualTo("2021-12-31");
    assertThat(comparison.at("/amendingAct").asString()).isEqualTo("32019R0103");
    assertThat(comparison.at("/_links/self/href").asString())
        .isEqualTo(ACT + "/comparisons/2021-03-15..2021-12-31/texts/eng?amendingAct=32019R0103");
    assertThat(comparison.at("/_links/up/href").asString()).isEqualTo(ACT);
    assertThat(comparison.at("/_links/av:difference/href").asString())
        .isEqualTo(
            ACT
                + "/comparisons/2021-03-15..2021-12-31/texts/eng/differences/{+difference}?amendingAct=32019R0103");

    var difference =
        json(
            mvc.get()
                .uri(COMPARISON + "/texts/eng/differences/anx/pnt_1.2?amendingAct=32019R0103")
                .exchange());

    assertThat(difference.at("/_links/up/href").asString())
        .isEqualTo(ACT + "/comparisons/2021-03-15..2021-12-31/texts/eng?amendingAct=32019R0103");
  }

  @Test
  void comparesThroughTheLastChangeOfTheSelectedAct() {
    var timeline = OneActCellar.ACT.timeline().versions();
    var earlier = timeline.get(2);
    var first = timeline.get(3);
    var later = timeline.get(4);
    when(texts.prepare(OneActCellar.ACT, Language.ENG))
        .thenReturn(FragmentFixtures.built(Language.ENG));
    doAnswer(asked ->
            FragmentFixtures.changedBy2026_449(asked.getArgument(1), asked.getArgument(2), later))
        .when(attributions)
        .of(eq(OneActCellar.ACT), any(), any(), eq(later), isNull());

    var result =
        mvc.get()
            .uri(
                "/api/acts/32015R1998/comparisons/2021-12-31..2026-10-01/texts/eng?amendingAct=32026R0449")
            .exchange();

    assertThat(result).hasStatusOk();
    verify(attributions).of(eq(OneActCellar.ACT), any(), eq(first), eq(later), isNull());
    verify(attributions).of(eq(OneActCellar.ACT), any(), eq(earlier), eq(later), isNull());
  }

  @Test
  void doesNotFindAComparisonAtDatesThatStartNoVersion() {
    textsAre(new Text.Ready(EARLIER), new Text.Ready(LATER));

    assertThat(mvc.get().uri("/api/acts/32015R1998/comparisons/2021-03-16..2021-12-31/texts/eng"))
        .hasStatus(HttpStatus.NOT_FOUND);
    assertThat(mvc.get().uri("/api/acts/32015R1998/comparisons/2021-12-31..2021-03-15/texts/eng"))
        .hasStatus(HttpStatus.NOT_FOUND);
  }

  @Test
  void showsADifferenceWholeWithItsEdits() throws UnsupportedEncodingException {
    textsAre(new Text.Ready(EARLIER), new Text.Ready(LATER));

    var difference =
        json(mvc.get().uri(COMPARISON + "/texts/eng/differences/anx/pnt_1.2").exchange());

    assertThat(difference.at("/eId").asString()).isEqualTo("anx/pnt_1.2");
    assertThat(difference.at("/after").asString()).isEqualTo("Screening.");
    assertThat(difference.at("/runs/0/op").asString()).isEqualTo("insert");
    assertThat(difference.at("/shown/content/0/html").asString())
        .isEqualTo("<ins>Screening.</ins>");
    assertThat(difference.at("/madeBy/acts/0/act").asString()).isEqualTo("32019R0103");
    assertThat(difference.at("/cells").isArray()).isTrue();
    assertThat(difference.at("/cells")).isEmpty();
    assertThat(difference.at("/_links/up/href").asString())
        .isEqualTo(ACT + "/comparisons/2021-03-15..2021-12-31/texts/eng");
    assertThat(mvc.get().uri(COMPARISON + "/texts/eng/differences/art_99"))
        .hasStatus(HttpStatus.NOT_FOUND);
  }

  @Test
  void linksEachOfTwoDifferencesAtOneEIdToItself() throws UnsupportedEncodingException {
    // As from 15 November 2015 to 1 January 2026: the later text keeps point 6.1.3, which
    // 2019/103 deleted, and has the point 6.1.3 that 2022/1174 inserted.
    textsAre(new Text.Ready(EARLIER), new Text.Ready(LATER));
    var deleted = pointSixOneThree(Kind.DELETED, new Tag("32019R0103", Modification.DELETED, null));
    var inserted =
        pointSixOneThree(Kind.INSERTED, new Tag("32022R1174", Modification.INSERTED, null));
    var both = new Comparison(EARLIER, LATER, List.of(deleted, inserted), List.of(), null);
    when(comparisons.between(EARLIER, LATER)).thenReturn(Optional.of(both));
    when(comparisons.difference(EARLIER, LATER, DifferenceId.of(deleted)))
        .thenReturn(Optional.of(deleted));
    when(comparisons.difference(EARLIER, LATER, DifferenceId.of(inserted)))
        .thenReturn(Optional.of(inserted));
    doAnswer(
            asked -> {
              Act act = asked.getArgument(0);
              Versions versions = asked.getArgument(1);
              Version from = asked.getArgument(2);
              Version to = asked.getArgument(3);
              return Optional.of(
                  new Attributions.Compared(
                      both,
                      LATER,
                      Outline.empty(),
                      Outline.empty(),
                      HISTORY.amended(
                          act,
                          from,
                          to,
                          TextTags.of(Outline.empty(), Tagging.none()),
                          TextTags.of(Outline.empty(), Tagging.none()),
                          versions.language()),
                      both.differences().stream()
                          .map(each ->
                              Asking.attributed(
                                  WHO,
                                  act,
                                  versions.included(),
                                  from,
                                  to,
                                  each,
                                  List.of(),
                                  List.of()))
                          .toList()));
            })
        .when(attributions)
        .of(any(), any(), any(), any(), any());

    var comparison = json(mvc.get().uri(COMPARISON + "/texts/eng").exchange());

    assertThat(comparison.at("/_embedded/item/0/_links/self/href").asString())
        .isEqualTo("http://localhost" + DELETED_POINT);
    assertThat(comparison.at("/_embedded/item/1/_links/self/href").asString())
        .isEqualTo("http://localhost" + INSERTED_POINT);
    var first = json(mvc.get().uri(DELETED_POINT).exchange());
    assertThat(first.at("/kind").asString()).isEqualTo("deleted");
    assertThat(first.at("/tags/0/act").asString()).isEqualTo("32019R0103");
    assertThat(first.at("/_links/self/href").asString())
        .isEqualTo("http://localhost" + DELETED_POINT);
    var second = json(mvc.get().uri(INSERTED_POINT).exchange());
    assertThat(second.at("/kind").asString()).isEqualTo("inserted");
    assertThat(second.at("/tags/0/act").asString()).isEqualTo("32022R1174");
    assertThat(second.at("/_links/self/href").asString())
        .isEqualTo("http://localhost" + INSERTED_POINT);
  }

  @Test
  void saysWhatHappenedToARowThatNoActIsNamedFor() {
    var row =
        new Attributed.CellAttribution(
            "t0-r3",
            "t0-r3",
            null,
            Difference.CellChange.WHOLE_ROW,
            Kind.INSERTED,
            Attributed.Made.by(new MadeBy.NotSaid(Modification.INSERTED)));

    var model =
        ApiComparisonController.CellAttributionModel.of(
            Mockito.mock(Act.class), row, new CitedActs(Map.of(), Map.of()));

    assertThat(model.madeBy().modification()).isEqualTo("inserted");
  }

  @Test
  void includesPerCellAttributionAndCellIdsOnTableDifferences()
      throws UnsupportedEncodingException {
    textsAre(new Text.Ready(EARLIER), new Text.Ready(LATER));
    var tableDiff =
        new Difference(
            "anx_I",
            Kind.CHANGED,
            new Sibling("anx_I", "annex", "ANNEX I"),
            new Element("occurrence", Map.of("eId", "anx_I"), List.of(), ""),
            1,
            1,
            Difference.Where.outermost(),
            Difference.Before.nothing(),
            Difference.Tags.none(),
            null,
            List.of(
                new Difference.Table(
                    new Difference.Index(0, 0, -1),
                    List.of(),
                    List.of(
                        new Difference.TableRow(
                            new Difference.Index(1, 1, -1),
                            Kind.CHANGED,
                            List.of(),
                            List.of(),
                            List.of(
                                new Difference.TableCell(
                                    new Difference.Index(1, 1, -1),
                                    Kind.CHANGED,
                                    Difference.CellChange.CELL,
                                    "Ethephon",
                                    List.of(new Tag("32019R0103", Modification.REPLACED, null)),
                                    List.of())))))));
    when(comparisons.difference(EARLIER, LATER, new DifferenceId(false, "anx_I")))
        .thenReturn(Optional.of(tableDiff));
    when(content.publicOccurrence(tableDiff.shown()))
        .thenReturn(
            new PublicText.Occurrence(
                "anx_I",
                "annex",
                "ANNEX I",
                null,
                null,
                List.of(),
                List.of(
                    new PublicText.Table(
                        List.of(),
                        List.of(
                            new PublicText.Row(
                                false,
                                List.of(
                                    new PublicText.Cell(false, null, null, List.of(), "t0-r1-c1")),
                                null)),
                        List.of(),
                        List.of()))));
    Mockito.doAnswer(
            asked -> {
              Act act = asked.getArgument(0);
              Versions versions = asked.getArgument(1);
              Version from = asked.getArgument(2);
              Version to = asked.getArgument(3);
              return Optional.of(
                  new Attributions.Compared(
                      new Comparison(EARLIER, LATER, List.of(tableDiff), List.of(), null),
                      LATER,
                      Outline.empty(),
                      Outline.empty(),
                      HISTORY.amended(
                          act,
                          from,
                          to,
                          TextTags.of(Outline.empty(), Tagging.none()),
                          TextTags.of(Outline.empty(), Tagging.none()),
                          versions.language()),
                      List.of(
                          Asking.attributed(
                              WHO,
                              act,
                              versions.included(),
                              from,
                              to,
                              tableDiff,
                              List.of(),
                              List.of()))));
            })
        .when(attributions)
        .of(any(), any(), any(), any(), any());

    var json = json(mvc.get().uri(COMPARISON + "/texts/eng/differences/anx_I").exchange());

    assertThat(json.at("/cells/0/cellId").asString()).isEqualTo("t0-r1-c1");
    assertThat(json.at("/cells/0/column").asString()).isEqualTo("Ethephon");
    assertThat(json.at("/cells/0/change").asString()).isEqualTo("cell");
    assertThat(json.at("/cells/0/madeBy/acts/0/act").asString()).isEqualTo("32019R0103");
    assertThat(json.at("/shown/content/0/rows/0/cells/0/cell").asString()).isEqualTo("t0-r1-c1");
  }

  @Test
  void linksAnActToTheLookupOfItsComparisons() {
    var act = actLinks.process(EntityModel.of(OneActCellar.ACT));

    assertThat(act.getRequiredLink(ActComparisonLinks.COMPARISONS).getHref())
        .endsWith("/api/acts/32015R1998/comparisons{?from,to,language,amendingAct}");
    assertThat(act.getRequiredLink(ActComparisonLinks.COMPARISONS).isTemplated()).isTrue();
  }

  /** Has the preparation in English hold these texts for the two consolidations of 2021. */
  private void textsAre(Text earlier, Text later) {
    var versions = OneActCellar.ACT.timeline().versions();
    var held = new LinkedHashMap<Version, Text>();
    held.put(versions.get(1), earlier);
    held.put(versions.get(2), later);
    when(texts.prepare(OneActCellar.ACT, Language.ENG))
        .thenReturn(
            new Preparation(
                OneActCellar.CELEX,
                Language.ENG,
                Instant.parse("2021-06-01T08:00:00Z"),
                null,
                held,
                List.of(),
                0));
  }

  /** Point 6.1.3 of the annex, of {@code kind}, with the tag {@code tag}. */
  private static Difference pointSixOneThree(Kind kind, Tag tag) {
    var eId = "anx/pnt_6.1.3";
    return new Difference(
        eId,
        kind,
        new Sibling(eId, "point", "6.1.3"),
        new Element("occurrence", Map.of("eId", eId), List.of(), ""),
        kind == Kind.INSERTED ? 5 : 0,
        kind == Kind.DELETED ? 5 : 0,
        new Difference.Where("anx/pnt_6.1", null, "anx/pnt_6.1", null),
        Difference.Before.nothing(),
        new Difference.Tags(List.of(tag), List.of()),
        null,
        List.of());
  }

  private static JsonNode json(MvcTestResult result) throws UnsupportedEncodingException {
    return JsonMapper.shared().readTree(result.getResponse().getContentAsString());
  }
}
