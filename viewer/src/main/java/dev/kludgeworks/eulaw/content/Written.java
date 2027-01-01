// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.content;

import com.fasterxml.jackson.annotation.JsonValue;
import org.jmolecules.ddd.annotation.ValueObject;

/**
 * The value of any attribute, as a text writes it. It is not a string, so code cannot compare it
 * with one. To read a value, use {@link Element#attribute} or {@link Element#is}.
 *
 * @param value the text, for code that writes it to a page or a file
 */
@ValueObject
public record Written(@JsonValue String value) {
  @Override
  public String toString() {
    return value;
  }
}
