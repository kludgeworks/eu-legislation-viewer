// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.jetbrains.annotations.PropertyKey;
import org.jspecify.annotations.Nullable;

/**
 * What a page says in one place: the key of a message and its arguments. It holds no words. {@link
 * Words} puts it into the words of a language.
 *
 * <p>An argument is one of these:
 *
 * <ul>
 *   <li>a number, which also chooses the plural form
 *   <li>a {@link java.time.LocalDate}, which shows as a day in words, and a {@link ShortDay}, which
 *       shows with the month in short
 *   <li>a {@link java.util.Locale}, which shows as the name of its language: "English"
 *   <li>a constant of an enum, which chooses a form of the message. The message reads its name in
 *       lower case: {@code {tense, select, past {applied} other {applies}}}.
 *   <li>a string of data, for example the number of an act. It shows as it is.
 *   <li>a {@link Code}, a string of data that shows as code
 *   <li>a {@link Link}
 *   <li>another message
 *   <li>a list of these, which shows as a list in words: "a, b and c"
 *   <li>{@link Alternatives}, a list of these that shows with "or": "a, b or c"
 * </ul>
 *
 * @param key the key of the message in the bundles
 * @param arguments the arguments, by the name that the message gives them
 * @param language the language of this message, if it is not that of the page. For example, the
 *     name of a provision in the language that the reader chose for the act. Null for the language
 *     of the page.
 */
public record Message(
    @PropertyKey(resourceBundle = Words.BUNDLE) String key,
    Map<String, Object> arguments,
    @Nullable Locale language) {

  public Message {
    arguments = Map.copyOf(arguments);
  }

  /** Returns the message {@code key}, with no arguments. */
  public static Message of(@PropertyKey(resourceBundle = Words.BUNDLE) String key) {
    return new Message(key, Map.of(), null);
  }

  /** Returns this message with the argument {@code name} also. */
  public Message with(String name, Object value) {
    var more = new LinkedHashMap<>(arguments);
    more.put(name, value);
    return new Message(key, more, language);
  }

  /** Returns this message in {@code other}, whatever the language of the page is. */
  public Message in(Locale other) {
    return new Message(key, arguments, other);
  }
}
