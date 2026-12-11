// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web;

import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiDocSection;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiDocSectionsParity;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiSections;
import java.util.List;

/**
 * Compares each section of the comparison's documentation of the API that Compose writes with its
 * jte template ({@link ComparisonApiDocSections}), on the recorded examples.
 */
class ApiDocSectionsTest extends ApiDocSectionsParity {
  @Override
  protected List<ApiDocSection> sections() {
    return ComparisonApiDocSectionList.getApiDocSections();
  }

  @Override
  protected ApiSections templates() {
    return new ComparisonApiDocSections().comparisonApiSections();
  }

  @Override
  protected String html(ApiDocSection section) {
    return ApiDocSectionFixtures.section(WORDS, EXAMPLES, section.getId());
  }
}
