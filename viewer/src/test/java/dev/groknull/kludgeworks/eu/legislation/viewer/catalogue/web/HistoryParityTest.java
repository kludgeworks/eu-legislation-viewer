// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import static java.util.function.Predicate.not;
import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.RuleBooks;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.AmendingHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Citations;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CitedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.History;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionId;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionOnADay;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.ApiHistoryController.AmendingHistoryModel;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.ApiHistoryController.HistoryModel;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.ApiHistoryController.ProvisionHistoryModel;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.lang.reflect.InvocationTargetException;
import java.net.URI;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Tests that the API gives each fact of the history of an act, of one amending act in it, and of
 * one provision. The History page reads only {@link History}, the page of an amending act reads
 * only {@link AmendingHistory}, and the history of a provision on the Read page reads only {@link
 * ProvisionOnADay}. Thus a fact that a page shows and the API does not give makes this test fail.
 *
 * <p>The test reads each component of a history and of its parts, and looks for its value in the
 * answer of the API. It does not look for a number of the type {@code int} or for a {@code
 * boolean}: such a value is in each answer by chance.
 */
class HistoryParityTest {
  private static final TheHistory HISTORY = RuleBooks.catalogue(TheHistory.class);
  private static final TheVersions VERSIONS = RuleBooks.catalogue(TheVersions.class);
  private static final Citations CITATIONS = RuleBooks.catalogue(Citations.class);

  /**
   * The components that the answer does not give as they are, each with the reason.
   *
   * <ul>
   *   <li>{@code History.act}: the address of the answer has its CELEX number, and {@code
   *       reference} has how it is cited.
   *   <li>{@code History.language}: the address of the answer has it.
   *   <li>{@code History.today}: it is the day of the request, not a fact of the act.
   *   <li>{@code History.overTime}: it is the history for each day, the resource {@code up}.
   *   <li>{@code AmendingAct.changes}: the page shows how many they are. The page of the amending
   *       act shows each one, and that page is not this resource.
   *   <li>{@code Corrigendum.changes}: the page shows their places in words, which {@link
   *       #givesThePlacesThatEachCorrigendumCorrects} tests.
   *   <li>{@code AmendingHistory.act}, {@code language}, {@code today} and {@code overTime}: as
   *       those of a history. {@code amends} has how the act is cited.
   *   <li>{@code AmendingHistory.latest}: the page reads only whether a text is built, which {@code
   *       inTheOrderOfTheText} gives.
   *   <li>{@code AmendingHistory.texts}: the page reads only the dates of the two versions, which
   *       {@link #givesTheDaysOfTheTwoTextsThatShowTheWording} tests.
   *   <li>{@code ProvisionOnADay.overTime}: as that of a history. The resource {@code up} is the
   *       history of the act on the day.
   *   <li>{@code ProvisionOnADay.provision}, {@code reading} and {@code integrating}: the page
   *       reads the path of the provision and the dates of the versions only, which {@link
   *       #givesThePathAndTheDaysOfTheHistoryOfAProvision} tests.
   *   <li>{@code ProvisionOnADay.history}: it is the acts of {@code changes}, {@code deletions} and
   *       {@code tagging}, which the answer gives.
   *   <li>{@code Amendment.languages}: the history of a provision does not show the languages of a
   *       change. The answer is in the language of its address.
   * </ul>
   */
  private static final Map<Class<?>, Set<String>> NOT_AS_THEY_ARE =
      Map.of(
          History.class, Set.of("act", "language", "today", "overTime"),
          History.AmendingAct.class, Set.of("changes"),
          History.Corrigendum.class, Set.of("changes"),
          AmendingHistory.class, Set.of("act", "language", "today", "latest", "texts", "overTime"),
          ProvisionOnADay.class,
              Set.of("overTime", "provision", "reading", "integrating", "history"),
          Amendment.class, Set.of("languages"));

  static Stream<History> histories() {
    return Stream.of(
            history("32015R1998", LocalDate.of(2021, 6, 1)),
            history("32018R1862", LocalDate.of(2022, 8, 1)),
            history("32008R0767", LocalDate.of(2018, 1, 1)),
            history("32016R0679", LocalDate.of(2017, 1, 1)),
            history("32013L0036", LocalDate.of(2020, 12, 29)),
            history("32010R0185", LocalDate.of(2020, 1, 1)))
        .map(history -> history);
  }

  @ParameterizedTest
  @MethodSource("histories")
  void theApiGivesEachFactOfTheHistory(History history) {
    var given = values(JsonMapper.shared().valueToTree(HistoryModel.of(history)));
    var facts = new TreeSet<String>();
    facts(history, facts);

    assertThat(facts).isNotEmpty();
    assertThat(facts).noneMatch(fact -> !given.contains(fact));
  }

  @ParameterizedTest
  @MethodSource("histories")
  void givesThePlacesThatEachCorrigendumCorrects(History history) {
    var given = values(JsonMapper.shared().valueToTree(HistoryModel.of(history)));
    var places =
        history.corrigenda().stream()
            .flatMap(corrigendum -> corrigendum.changes().stream())
            .map(change -> change.place().words())
            .filter(not(String::isEmpty));

    assertThat(places).noneMatch(place -> !given.contains(place));
  }

  /**
   * Each amending act of the acts of {@link #histories}, on the day of its history. Each text of
   * the act counts as built, so that the answer has the two texts and the occurrences.
   */
  static Stream<AmendingHistory> amendingHistories() {
    return histories()
        .flatMap(history ->
            HISTORY.amendingActsOf(history.act(), Language.ENG).stream()
                .map(amending ->
                    HISTORY.amendingHistory(
                        history.act(),
                        amending,
                        Language.ENG,
                        history.day(),
                        history.day(),
                        history.act().timeline().versions().stream()
                            .collect(
                                Collectors.toMap(
                                    Function.identity(),
                                    version ->
                                        new TextTags(
                                            List.of("art_1"),
                                            Set.of("art_1"),
                                            Map.of(),
                                            Map.of(),
                                            Set.of(),
                                            Map.of(),
                                            Map.of(),
                                            Set.of()))))));
  }

  @ParameterizedTest
  @MethodSource("amendingHistories")
  void theApiGivesEachFactOfAnAmendingActInTheHistory(AmendingHistory history) {
    var given =
        values(JsonMapper.shared().valueToTree(AmendingHistoryModel.of(history, cited(history))));
    var facts = new TreeSet<String>();
    facts(history, facts);

    assertThat(facts).isNotEmpty();
    assertThat(facts).noneMatch(fact -> !given.contains(fact));
  }

  @ParameterizedTest
  @MethodSource("amendingHistories")
  void givesTheDaysOfTheTwoTextsThatShowTheWording(AmendingHistory history) {
    var texts = history.texts();
    var wording = AmendingHistoryModel.of(history, cited(history)).wording();

    if (texts == null) {
      assertThat(wording).isNull();
    } else {
      assertThat(wording).isNotNull();
      assertThat(wording.from()).isEqualTo(texts.earlier().date());
      assertThat(wording.to()).isEqualTo(texts.later().date());
    }
  }

  /**
   * The histories of the provisions of the acceptance criteria of the history of a deleted
   * provision and of the title: Article 2 of 2018/2019, which the text keeps deleted; the deleted
   * and the live point 6.1.3 of 2015/1998; the deleted point (b) of Article 4(1) of 767/2008; and
   * the title of 2013/36. The tags of each text are those of its sample, in short.
   */
  static Stream<ProvisionOnADay> provisionHistories() {
    var repealing = new ActIdentifier("32019R2072");
    var deleting = new ActIdentifier("32019R0103");
    var inserting = new ActIdentifier("32022R1174");
    var visas = new ActIdentifier("32009R0810");
    var replacing = new ActIdentifier("32019L2034");
    var point = "anx/pnt_6.1.3";
    var aviation =
        new TextTags(
            List.of("anx", "anx/pnt_6", "anx/pnt_6.1", point),
            Set.of("anx", "anx/pnt_6", "anx/pnt_6.1", point),
            Map.of(inserting, Set.of(point)),
            Map.of(deleting, Set.of(point)),
            Set.of(deleting, inserting),
            Map.of(),
            Map.of(),
            Set.of());
    return Stream.of(
        provision(
            "32018R2019",
            LocalDate.of(2025, 6, 23),
            new ProvisionId.Deleted("art_2"),
            new TextTags(
                List.of("art_1", "art_2", "art_3"),
                Set.of("art_1", "art_3"),
                Map.of(),
                Map.of(repealing, Set.of("art_2")),
                Set.of(repealing),
                Map.of(),
                Map.of(),
                Set.of())),
        provision(
            "32015R1998", LocalDate.of(2026, 3, 22), new ProvisionId.Deleted(point), aviation),
        provision(
            "32015R1998", LocalDate.of(2026, 3, 22), new ProvisionId.Occurrence(point), aviation),
        provision(
            "32008R0767",
            LocalDate.of(2025, 10, 12),
            new ProvisionId.Deleted("art_4/pnt_1/pnt_b"),
            new TextTags(
                List.of("art_4", "art_4/pnt_1", "art_4/pnt_1/pnt_a", "art_4/pnt_1/pnt_b"),
                Set.of("art_4", "art_4/pnt_1", "art_4/pnt_1/pnt_a"),
                Map.of(),
                Map.of(visas, Set.of("art_4/pnt_1/pnt_b")),
                Set.of(visas),
                Map.of(),
                Map.of(),
                Set.of())),
        provision(
            "32013L0036",
            LocalDate.of(2026, 1, 11),
            new ProvisionId.Title(),
            new TextTags(
                List.of("art_1"),
                Set.of("art_1"),
                Map.of(),
                Map.of(),
                Set.of(replacing),
                Map.of(),
                Map.of(),
                Set.of(replacing))));
  }

  @ParameterizedTest
  @MethodSource("provisionHistories")
  void theApiGivesEachFactOfTheHistoryOfAProvision(ProvisionOnADay history) {
    var given =
        values(JsonMapper.shared().valueToTree(ProvisionHistoryModel.of(history, cited(history))));
    var facts = new TreeSet<String>();
    facts(history, facts);

    assertThat(history.history().acts()).isNotEmpty();
    assertThat(facts).noneMatch(fact -> !given.contains(fact));
  }

  @ParameterizedTest
  @MethodSource("provisionHistories")
  void givesThePathAndTheDaysOfTheHistoryOfAProvision(ProvisionOnADay history) {
    var model = ProvisionHistoryModel.of(history, cited(history));

    assertThat(model.provision()).isEqualTo(history.provision().path());
    assertThat(model.text()).isEqualTo(history.reading().date());
    assertThat(model.integrating())
        .containsExactlyElementsOf(history.integrating().stream().map(Version::date).toList());
  }

  /**
   * Returns the history of {@code provision} on {@code day}, in the text of {@code celex} on that
   * day, whose only built text is {@code text}.
   */
  private static ProvisionOnADay provision(
      String celex, LocalDate day, ProvisionId provision, TextTags text) {
    var act = RecordedActs.act(new ActIdentifier(celex));
    var reading = VERSIONS.applicableOn(act.timeline(), day, Language.ENG).orElseThrow();
    return HISTORY.provisionOn(
        HISTORY.of(act, Language.ENG), reading, provision, Map.of(reading, text), day);
  }

  private static History history(String celex, LocalDate day) {
    var act = RecordedActs.act(new ActIdentifier(celex));
    return HISTORY.of(act, Language.ENG).on(day, day);
  }

  /**
   * Adds each fact of {@code value}, a part of a history, to {@code facts}, as the API writes it.
   */
  private static void facts(Object value, Set<String> facts) {
    switch (value) {
      case ActIdentifier act -> facts.add(act.celex());
      case Language language -> facts.add(ApiActResources.code(language.code()));
      case Enum<?> code -> facts.add(ApiActResources.code(code.name()));
      case String text -> {
        if (!text.isEmpty()) {
          facts.add(text);
        }
      }
      case LocalDate day -> facts.add(day.toString());
      case URI address -> facts.add(address.toString());
      case Integer number -> facts.add(number.toString());
      case Collection<?> each -> each.forEach(one -> facts(one, facts));
      case Record part -> {
        var skipped = NOT_AS_THEY_ARE.getOrDefault(part.getClass(), Set.of());
        for (var component : part.getClass().getRecordComponents()) {
          var type = component.getType();
          if (skipped.contains(component.getName()) || type == int.class || type == boolean.class) {
            continue;
          }
          try {
            var held = component.getAccessor().invoke(part);
            if (held != null) {
              facts(held, facts);
            }
          } catch (IllegalAccessException | InvocationTargetException e) {
            throw new IllegalStateException(e);
          }
        }
      }
      default -> throw new IllegalStateException("A fact of an unknown type: " + value.getClass());
    }
  }

  /** Returns each value in {@code answer}, as text. */
  private static Set<String> values(JsonNode answer) {
    var values = new HashSet<String>();
    if (answer.isContainer()) {
      answer.forEach(each -> values.addAll(values(each)));
    } else if (!answer.isNull()) {
      values.add(answer.asString());
    }
    return values;
  }

  /** Returns how the history of an amending act cites the acts that it names. */
  private static CitedActs cited(AmendingHistory history) {
    return CITATIONS.of(history.act(), history.language(), List.of(history.amending()));
  }

  /** Returns how the history of a provision cites the acts that it names. */
  private static CitedActs cited(ProvisionOnADay history) {
    return CITATIONS.of(history.overTime().act(), history.overTime().language(), history.named());
  }
}
