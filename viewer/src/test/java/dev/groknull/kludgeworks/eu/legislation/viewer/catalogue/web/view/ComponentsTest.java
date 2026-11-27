// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Publication;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.lang.reflect.InvocationTargetException;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Tests the components of the History page and of the Read page with their fixtures: each fixture
 * is written in English, and each word that a component shows comes from the bundle.
 *
 * <p>The second test writes a fixture in the pseudo-language, which puts a mark on each letter of a
 * word of the bundle. Then it removes the data of the fixture from the text: the number of an act,
 * its title, a reference of the Official Journal. A letter without a mark in the rest is a word
 * that a template or a view wrote, not the bundle.
 */
class ComponentsTest {
  /** A letter with no mark of the pseudo-language after it. */
  private static final Pattern NOT_MARKED = Pattern.compile("\\p{L}(?!\u0301)");

  /** Spaces, with the no-break space that a title of Cellar can have: the text has one space. */
  private static final Pattern SPACE = Pattern.compile("[\\s\\p{Z}]+");

  /**
   * The shortest string of data that the test removes from the text. A shorter one, for example the
   * code of a language, is also a part of words.
   */
  private static final int SHORTEST = 4;

  static Stream<Fixture> fixtures() {
    return Stream.concat(HistoryFixtures.all().stream(), ReadFixtures.all().stream());
  }

  @Test
  void eachComponentHasAFixture() {
    assertThat(fixtures().map(Fixture::component).distinct())
        .containsExactly(
            "actStatus",
            "amendingActs",
            "daysBetween",
            "corrigenda",
            "journalLink",
            "readingCard",
            "failurePanel");
  }

  @ParameterizedTest
  @MethodSource("fixtures")
  void writesTheFixtureInEnglish(Fixture fixture) {
    assertThat(Jsoup.parse(fixture.written(Words.in(Locale.UK))).text()).isNotBlank();
  }

  @ParameterizedTest
  @MethodSource("fixtures")
  void eachWordOfTheFixtureIsFromTheBundle(Fixture fixture) {
    var text = Jsoup.parse(fixture.written(Words.pseudo())).text();
    var data = new HashSet<String>();
    data(fixture.input(), data);
    for (var each :
        data.stream().sorted(Comparator.comparingInt(String::length).reversed()).toList()) {
      text = text.replace(each, " ");
    }

    assertThat(NOT_MARKED.matcher(text).results().map(found -> found.group()).toList())
        .as("the letters without a mark in: %s", text)
        .isEmpty();
  }

  /**
   * Adds each string of data in {@code value}, a part of the input of a fixture, to {@code data}.
   */
  private static void data(Object value, Set<String> data) {
    switch (value) {
      case String text -> {
        var shown = SPACE.matcher(text).replaceAll(" ").strip();
        if (shown.length() >= SHORTEST) {
          data.add(shown);
        }
      }
      case Message message -> data(message.arguments(), data);
      case Map<?, ?> map ->
          map.values().stream().filter(each -> each != null).forEach(each -> data(each, data));
      case Collection<?> each -> each.forEach(one -> data(one, data));
      case Publication.Journal journal -> data.add(journal.reference());
      case Record part -> {
        for (var component : part.getClass().getRecordComponents()) {
          try {
            var held = component.getAccessor().invoke(part);
            if (held != null) {
              data(held, data);
            }
          } catch (IllegalAccessException | InvocationTargetException e) {
            throw new IllegalStateException(e);
          }
        }
      }
      default -> {}
    }
  }
}
