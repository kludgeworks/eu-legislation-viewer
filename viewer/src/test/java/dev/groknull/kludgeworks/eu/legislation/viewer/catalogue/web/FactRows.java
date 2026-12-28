// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.RecordComponent;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Function;
import tools.jackson.databind.JsonNode;

/** Collects the facts of a value and the values of an answer of the API, as text. */
final class FactRows {

  private FactRows() {}

  /**
   * Adds each fact of {@code value} to {@code facts}. A value that {@code written} gives text for
   * is a fact; else a collection gives its members, and a record its components that are not {@code
   * skipped}.
   */
  static void facts(
      Object value,
      Set<String> facts,
      Function<Object, Optional<List<String>>> written,
      BiPredicate<Record, RecordComponent> skipped) {
    var text = written.apply(value);
    if (text.isPresent()) {
      facts.addAll(text.orElseThrow());
      return;
    }
    switch (value) {
      case Collection<?> each -> each.forEach(one -> facts(one, facts, written, skipped));
      case Record part -> {
        for (var component : part.getClass().getRecordComponents()) {
          if (skipped.test(part, component)) {
            continue;
          }
          try {
            var held = component.getAccessor().invoke(part);
            if (held != null) {
              facts(held, facts, written, skipped);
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
  static Set<String> values(JsonNode answer) {
    var values = new HashSet<String>();
    if (answer.isContainer()) {
      answer.forEach(each -> values.addAll(values(each)));
    } else if (!answer.isNull()) {
      values.add(answer.asString());
    }
    return values;
  }
}
