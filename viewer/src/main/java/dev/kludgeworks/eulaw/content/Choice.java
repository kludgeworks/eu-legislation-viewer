// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.content;

import java.util.Map;
import java.util.function.Function;
import org.jmolecules.ddd.annotation.ValueObject;

/**
 * An attribute whose value is one of a fixed list. {@link Element#attribute(Choice)} gives the
 * value as its type, so code cannot compare it with a string.
 *
 * @param name the name of the attribute
 * @param of gives the value that a word stands for
 */
@ValueObject
public record Choice<T extends Enum<T> & Coded>(AttributeKey name, Function<String, T> of) {

  /** Sets the attribute to {@code value} in {@code attributes}. */
  public void put(Map<AttributeKey, Written> attributes, T value) {
    attributes.put(name, new Written(value.value()));
  }
}
