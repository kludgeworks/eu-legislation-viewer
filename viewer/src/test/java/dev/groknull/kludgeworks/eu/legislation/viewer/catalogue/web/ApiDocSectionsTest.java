// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiDocSection;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiDocSectionsParity;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExampleFixtures;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiSections;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Compares each section of the catalogue's documentation of the API that Compose writes with its
 * jte template ({@link ApiDocSections}), on the recorded examples.
 */
class ApiDocSectionsTest extends ApiDocSectionsParity {
  @Override
  protected List<ApiDocSection> sections() {
    return CatalogueApiDocSections.getApiDocSections();
  }

  @Override
  protected ApiSections templates() {
    return new ApiDocSections().catalogueApiSections();
  }

  @Override
  protected String html(ApiDocSection section) {
    return ApiDocSectionFixtures.section(WORDS, EXAMPLES, section.getId());
  }

  @Test
  void writesTheRootWithTheExampleOfALookup() {
    var root = ApiDocSectionFixtures.rootSection(WORDS, EXAMPLES);

    assertThat(root)
        .startsWith("<p>The start of the API, <span class=\"mono\">/api</span>.")
        .contains("For example, <span class=\"mono\">32015R1998</span>")
        .endsWith(ApiExampleFixtures.apiExample(WORDS, EXAMPLES.of("act/lookup")));
  }
}
