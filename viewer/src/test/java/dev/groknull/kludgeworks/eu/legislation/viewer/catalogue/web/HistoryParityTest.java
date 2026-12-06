// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActOverTime;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.AmendingHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.History;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.ApiHistoryController.AmendingHistoryModel;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.ApiHistoryController.HistoryModel;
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
 * Tests that the API gives each fact of the history of an act, and of one amending act in it. The
 * History page reads only {@link History}, and the page of an amending act reads only {@link
 * AmendingHistory}. Thus a fact that a page shows and the API does not give makes this test fail.
 *
 * <p>The test reads each component of a history and of its parts, and looks for its value in the
 * answer of the API. It does not look for a number of the type {@code int} or for a {@code
 * boolean}: such a value is in each answer by chance.
 */
class HistoryParityTest {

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
   * </ul>
   */
  private static final Map<Class<?>, Set<String>> NOT_AS_THEY_ARE =
      Map.of(
          History.class, Set.of("act", "language", "today", "overTime"),
          History.AmendingAct.class, Set.of("changes"),
          History.Corrigendum.class, Set.of("changes"),
          AmendingHistory.class, Set.of("act", "language", "today", "latest", "texts", "overTime"));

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
    assertThat(facts.stream().filter(fact -> !given.contains(fact))).isEmpty();
  }

  @ParameterizedTest
  @MethodSource("histories")
  void givesThePlacesThatEachCorrigendumCorrects(History history) {
    var given = values(JsonMapper.shared().valueToTree(HistoryModel.of(history)));
    var places =
        history.corrigenda().stream()
            .flatMap(corrigendum -> corrigendum.changes().stream())
            .map(change -> change.place().words())
            .filter(words -> !words.isEmpty());

    assertThat(places.filter(place -> !given.contains(place))).isEmpty();
  }

  /**
   * Each amending act of the acts of {@link #histories}, on the day of its history. Each text of
   * the act counts as built, so that the answer has the two texts and the occurrences.
   */
  static Stream<AmendingHistory> amendingHistories() {
    return histories()
        .flatMap(history ->
            ActOverTime.amendingActsOf(history.act(), Language.ENG).stream()
                .map(amending ->
                    AmendingHistory.of(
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
                                            Map.of(),
                                            Map.of(),
                                            Set.of(),
                                            Map.of(),
                                            Map.of()))))));
  }

  @ParameterizedTest
  @MethodSource("amendingHistories")
  void theApiGivesEachFactOfAnAmendingActInTheHistory(AmendingHistory history) {
    var given = values(JsonMapper.shared().valueToTree(AmendingHistoryModel.of(history)));
    var facts = new TreeSet<String>();
    facts(history, facts);

    assertThat(facts).isNotEmpty();
    assertThat(facts.stream().filter(fact -> !given.contains(fact))).isEmpty();
  }

  @ParameterizedTest
  @MethodSource("amendingHistories")
  void givesTheDaysOfTheTwoTextsThatShowTheWording(AmendingHistory history) {
    var texts = history.texts();
    var wording = AmendingHistoryModel.of(history).wording();

    if (texts == null) {
      assertThat(wording).isNull();
    } else {
      assertThat(wording).isNotNull();
      assertThat(wording.from()).isEqualTo(texts.earlier().date());
      assertThat(wording.to()).isEqualTo(texts.later().date());
    }
  }

  private static History history(String celex, LocalDate day) {
    var act = RecordedActs.act(new ActIdentifier(celex));
    return ActOverTime.of(act, Language.ENG).on(day, day);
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
}
