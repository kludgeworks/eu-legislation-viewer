// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Publication;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import java.lang.reflect.InvocationTargetException;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import org.jsoup.Jsoup;
import org.jspecify.annotations.Nullable;

/**
 * A fixture of a component: a state of the component that a review must see, with a name. The tests
 * of the components write it, in English and in the pseudo-language.
 *
 * @param module the module of the component, which is the folder of its template. For example,
 *     {@code catalogue}.
 * @param component the name of the component, which is the name of its template. For example,
 *     {@code actStatus} for {@code catalogue/components/actStatus.jte}.
 * @param name what the fixture shows. For example, "An act that applies in part".
 * @param input the input of the component, by the names of its parameters, without the words. A
 *     parameter that is not in it is null.
 * @param writer the function that writes the component, or null to use its template.
 */
public record Fixture(
    String module,
    String component,
    String name,
    Map<String, @Nullable Object> input,
    @Nullable Function<Words, String> writer) {
  private static final TemplateEngine TEMPLATES =
      TemplateEngine.createPrecompiled(ContentType.Html);

  /** A letter with no mark of the pseudo-language after it. */
  private static final Pattern NOT_MARKED = Pattern.compile("\\p{L}(?!\u0301)");

  /** Spaces, with the no-break space that a title of Cellar can have: the text has one space. */
  private static final Pattern SPACE = Pattern.compile("[\\s\\p{Z}]+");

  /**
   * The shortest string of data that {@link #notFromTheBundle} removes from the text. A shorter
   * one, for example the code of a language, is also a part of words.
   */
  private static final int SHORTEST = 4;

  public Fixture {
    input = Collections.unmodifiableMap(new LinkedHashMap<>(input));
  }

  /** A fixture of a component with a template. */
  public Fixture(
      String module, String component, String name, Map<String, @Nullable Object> input) {
    this(module, component, name, input, null);
  }

  /** A fixture of a component of the catalogue. */
  Fixture(String component, String name, Map<String, @Nullable Object> input) {
    this("catalogue", component, name, input);
  }

  /** Returns the template of the component. */
  private String template() {
    return module + "/components/" + component + ".jte";
  }

  /** Returns the fixture as its component writes it with {@code words}. */
  public String written(Words words) {
    if (writer != null) {
      return writer.apply(words);
    }
    var all = new HashMap<String, @Nullable Object>(input);
    all.put("words", words);
    var output = new StringOutput();
    TEMPLATES.render(template(), all, output);
    return output.toString();
  }

  /**
   * Returns the text of the fixture in the pseudo-language, and the letters of it that are not from
   * the bundle. The pseudo-language puts a mark on each letter of a word of the bundle. The data of
   * the fixture is removed from the text first: the number of an act, its title, a reference of the
   * Official Journal. A letter without a mark in the rest is a word that a template or a view
   * wrote.
   */
  public NotFromTheBundle notFromTheBundle() {
    var text = Jsoup.parse(written(Words.pseudo())).text();
    var data = new HashSet<String>();
    data(input, data);
    for (var each :
        data.stream().sorted(Comparator.comparingInt(String::length).reversed()).toList()) {
      text = text.replace(each, " ");
    }
    return new NotFromTheBundle(
        text, NOT_MARKED.matcher(text).results().map(MatchResult::group).toList());
  }

  /**
   * What {@link #notFromTheBundle} found.
   *
   * @param text the text of the fixture in the pseudo-language, without its data
   * @param letters the letters of the text that have no mark
   */
  public record NotFromTheBundle(String text, List<String> letters) {}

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
