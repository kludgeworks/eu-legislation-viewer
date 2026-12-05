// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import dev.groknull.kludgeworks.eu.legislation.viewer.ApiConfiguration;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActOverTime;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Acts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ComparedDays;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Histories;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.LawOverTime;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Laws;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.OneActCellar;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Texts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attributed;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attributions;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparison;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparisons;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Sibling;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Tag;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Versions;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.application.ComparedTextService;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Content;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outline;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.PublicText;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.server.EntityLinks;
import org.springframework.hateoas.server.LinkBuilder;
import org.springframework.hateoas.server.core.AbstractEntityLinks;
import org.springframework.hateoas.server.mvc.BasicLinkBuilder;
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
  ApiComparisonControllerTests.ActLinks.class,
  ComparisonLinks.class,
  ComparisonModelAssembler.class,
  ComparisonPreparingModelAssembler.class,
  DifferenceModelAssembler.class,
  ComparedTextService.class
})
class ApiComparisonControllerTests {
  private static final String ACT = "http://localhost/api/acts/32015R1998";
  private static final String COMPARISON =
      "/api/acts/32015R1998/comparisons/2021-03-15..2021-12-31";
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
    when(laws.of(any(), any(), any()))
        .thenAnswer(asked ->
            LawOverTime.of(asked.getArgument(0), asked.getArgument(1), asked.getArgument(2)));
    when(histories.overTime(any(Act.class), any()))
        .thenAnswer(asked -> ActOverTime.of(asked.getArgument(0), asked.getArgument(1)));
    when(histories.compared(any(), any(), any(), any(), any(), any()))
        .thenAnswer(asked ->
            ComparedDays.of(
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
    var difference = difference();
    when(comparisons.between(EARLIER, LATER))
        .thenReturn(
            Optional.of(new Comparison(EARLIER, LATER, List.of(difference), List.of(), null)));
    when(comparisons.difference(EARLIER, LATER, "anx/pnt_1.2")).thenReturn(Optional.of(difference));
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
                  act.amended(
                      from,
                      to,
                      TextTags.of(Outline.empty()),
                      TextTags.of(Outline.empty()),
                      versions.language()),
                  List.of(
                      Attributed.of(
                          act, versions.included(), from, to, difference, List.of(), List.of()))));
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
        .isEqualTo(ACT + "/comparisons/2021-03-15..2021-12-31/texts/eng/differences/{+eId}");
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
    assertThat(applies.at("/starts").toString())
        .isEqualTo(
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
                + "/comparisons/2021-03-15..2021-12-31/texts/eng/differences/{+eId}?amendingAct=32019R0103");

    var difference =
        json(
            mvc.get()
                .uri(COMPARISON + "/texts/eng/differences/anx/pnt_1.2?amendingAct=32019R0103")
                .exchange());

    assertThat(difference.at("/_links/up/href").asString())
        .isEqualTo(ACT + "/comparisons/2021-03-15..2021-12-31/texts/eng?amendingAct=32019R0103");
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
  void saysWhatHappenedToARowThatNoActIsNamedFor() {
    var row =
        new Attributed.CellAttribution(
            "t0-r3",
            "t0-r3",
            null,
            Difference.CellChange.WHOLE_ROW,
            Kind.INSERTED,
            dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attribution.NONE,
            List.of(),
            null,
            null);

    var model =
        ApiComparisonController.CellAttributionModel.of(org.mockito.Mockito.mock(Act.class), row);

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
            null,
            null,
            null,
            null,
            List.of(),
            List.of(),
            List.of(),
            null,
            null,
            List.of(
                new Difference.Table(
                    0,
                    0,
                    -1,
                    List.of(),
                    List.of(
                        new Difference.TableRow(
                            1,
                            1,
                            Kind.CHANGED,
                            -1,
                            List.of(),
                            List.of(),
                            List.of(
                                new Difference.TableCell(
                                    1,
                                    1,
                                    -1,
                                    Kind.CHANGED,
                                    Difference.CellChange.CELL,
                                    "Ethephon",
                                    List.of(new Tag("32019R0103", Modification.REPLACED, null)),
                                    List.of())))))));
    when(comparisons.difference(EARLIER, LATER, "anx_I")).thenReturn(Optional.of(tableDiff));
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
    org.mockito.Mockito.doAnswer(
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
                      act.amended(
                          from,
                          to,
                          TextTags.of(Outline.empty()),
                          TextTags.of(Outline.empty()),
                          versions.language()),
                      List.of(
                          Attributed.of(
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

  private static Difference difference() {
    var occurrence = new Element("occurrence", Map.of("eId", "anx/pnt_1.2"), List.of(), "");
    return new Difference(
        "anx/pnt_1.2",
        Kind.CHANGED,
        new Sibling("anx/pnt_1.2", "level", "1.2"),
        occurrence,
        3,
        1,
        "anx/pnt_1",
        null,
        "anx/pnt_1.2",
        null,
        List.of(),
        List.of(new Tag("32019R0103", Modification.REPLACED, null)),
        List.of(),
        null,
        null);
  }

  private static JsonNode json(MvcTestResult result) throws UnsupportedEncodingException {
    return JsonMapper.shared().readTree(result.getResponse().getContentAsString());
  }

  /** Links to an act, as the catalogue gives them. */
  @TestConfiguration
  static class ActLinks {
    @Bean
    EntityLinks actLinks() {
      return new AbstractEntityLinks() {
        @Override
        public boolean supports(Class<?> type) {
          return Act.class.equals(type);
        }

        @Override
        public LinkBuilder linkFor(Class<?> type) {
          return BasicLinkBuilder.linkToCurrentMapping().slash("api").slash("acts");
        }

        @Override
        public LinkBuilder linkFor(Class<?> type, Object... parameters) {
          return linkFor(type);
        }

        @Override
        public LinkBuilder linkForItemResource(Class<?> type, Object id) {
          return linkFor(type).slash(ActIdentifier.class.cast(id).celex());
        }

        @Override
        public Link linkToCollectionResource(Class<?> type) {
          return linkFor(type).withSelfRel();
        }

        @Override
        public Link linkToItemResource(Class<?> type, Object id) {
          return linkForItemResource(type, id).withSelfRel();
        }
      };
    }
  }
}
