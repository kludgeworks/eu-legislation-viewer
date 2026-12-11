// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiDocSection;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExampleFixtures;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiSection;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ParsedHtml;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.RecordedApiExamples;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Compares each section of the catalogue's documentation of the API that Compose writes with its
 * jte template ({@link ApiDocSections}), on the recorded examples.
 */
class ApiDocSectionsTest {
  private static final TemplateEngine TEMPLATES =
      TemplateEngine.createPrecompiled(ContentType.Html);
  private static final Words WORDS = Words.in(Locale.UK);
  private static final ApiExamples EXAMPLES = RecordedApiExamples.all();

  @ParameterizedTest
  @MethodSource("sections")
  void hasTheKindOrderAndTitleOfItsTemplate(ApiDocSection section) {
    var template = template(section);

    assertThat(section.getKind()).isEqualTo(template.kind());
    assertThat(section.getOrder()).isEqualTo(template.order());
    assertThat(section.getTitle()).isEqualTo(template.title());
  }

  @ParameterizedTest
  @MethodSource("sections")
  void writesTheSameHtmlAsItsTemplate(ApiDocSection section) {
    assertThat(ParsedHtml.tree(ApiDocSectionFixtures.section(WORDS, EXAMPLES, section.getId())))
        .isEqualTo(ParsedHtml.tree(jte(template(section))));
  }

  @ParameterizedTest
  @MethodSource("sections")
  void keepsTheLineBreaksAndSpacesOfEachBlock(ApiDocSection section) {
    assertThat(
            ParsedHtml.rawPreContents(
                ApiDocSectionFixtures.section(WORDS, EXAMPLES, section.getId())))
        .isEqualTo(ParsedHtml.rawPreContents(jte(template(section))));
  }

  @Test
  void writesTheRootWithTheExampleOfALookup() {
    var root = ApiDocSectionFixtures.rootSection(WORDS, EXAMPLES);

    assertThat(root)
        .startsWith("<p>The start of the API, <span class=\"mono\">/api</span>.")
        .contains("For example, <span class=\"mono\">32015R1998</span>")
        .endsWith(ApiExampleFixtures.apiExample(WORDS, EXAMPLES.of("act/lookup")));
  }

  private static Stream<Arguments> sections() {
    return CatalogueApiDocSections.getApiDocSections().stream()
        .map(section -> Arguments.argumentSet(section.getId(), section));
  }

  /** Returns the jte section of the catalogue with the anchor of {@code section}. */
  private static ApiSection template(ApiDocSection section) {
    return new ApiDocSections()
        .catalogueApiSections().sections().stream()
            .filter(each -> each.id().equals(section.getId()))
            .findFirst()
            .orElseThrow();
  }

  private static String jte(ApiSection section) {
    var output = new StringOutput();
    TEMPLATES.render(section.template(), Map.of("examples", EXAMPLES), output);
    return output.toString();
  }
}
