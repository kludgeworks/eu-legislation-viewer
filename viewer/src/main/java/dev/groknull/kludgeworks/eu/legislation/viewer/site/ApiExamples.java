// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import java.util.Map;

/**
 * The examples of the documentation of the API, each by its name. For example, {@code act/lookup}.
 *
 * @param byName each example by its name
 */
public record ApiExamples(Map<String, ApiExample> byName) {

  public ApiExamples {
    byName = Map.copyOf(byName);
  }

  /**
   * Returns the example {@code name}.
   *
   * @throws IllegalArgumentException if no documenting test recorded an example with the name
   */
  public ApiExample of(String name) {
    var example = byName.get(name);
    if (example == null) {
      throw new IllegalArgumentException("The API has no example " + name);
    }
    return example;
  }
}
