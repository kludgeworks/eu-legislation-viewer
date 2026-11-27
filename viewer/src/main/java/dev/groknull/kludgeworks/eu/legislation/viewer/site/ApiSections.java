// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import java.util.List;

/**
 * The sections that one module gives to the documentation of the API. A module declares them as a
 * bean, and the documentation page shows the sections of all modules.
 *
 * @param sections the sections of the module
 */
public record ApiSections(List<ApiSection> sections) {

  public ApiSections {
    sections = List.copyOf(sections);
  }

  /** Returns the sections {@code sections} of a module. */
  public static ApiSections of(ApiSection... sections) {
    return new ApiSections(List.of(sections));
  }
}
