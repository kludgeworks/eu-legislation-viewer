// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import static org.assertj.core.api.Assertions.assertThat;

import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Compares each section of a module's documentation of the API that Compose writes with its jte
 * template, on the recorded examples. A module's test gives its two lists and how a section is
 * rendered alone.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public abstract class ApiDocSectionsParity {
  /** The words of the viewer in English. */
  protected static final Words WORDS = Words.in(Locale.UK);

  /** The recorded examples of the API. */
  protected static final ApiExamples EXAMPLES = RecordedApiExamples.all();

  private static final TemplateEngine TEMPLATES =
      TemplateEngine.createPrecompiled(ContentType.Html);

  /** Returns the module's sections that Compose writes. */
  protected abstract List<ApiDocSection> sections();

  /** Returns the module's sections that jte writes. */
  protected abstract ApiSections templates();

  /** Returns the HTML of {@code section} alone, as the module's list gives it. */
  protected abstract String html(ApiDocSection section);

  @ParameterizedTest
  @MethodSource("eachSection")
  void hasTheKindOrderAndTitleOfItsTemplate(ApiDocSection section) {
    var template = template(section);

    assertThat(section.getKind()).isEqualTo(template.kind());
    assertThat(section.getOrder()).isEqualTo(template.order());
    assertThat(section.getTitle()).isEqualTo(template.title());
  }

  @ParameterizedTest
  @MethodSource("eachSection")
  void writesTheSameHtmlAsItsTemplate(ApiDocSection section) {
    HtmlParity.assertSameHtml(html(section), jte(template(section)));
  }

  @ParameterizedTest
  @MethodSource("eachSection")
  void keepsTheLineBreaksAndSpacesOfEachBlock(ApiDocSection section) {
    assertThat(HtmlParity.rawPreContents(html(section)))
        .isEqualTo(HtmlParity.rawPreContents(jte(template(section))));
  }

  /** A template with no section, or a section with no template, is a section that is lost. */
  @Test
  void hasOneSectionForEachTemplateInTheSameOrder() {
    assertThat(
            sections().stream()
                .map(section ->
                    entry(
                        section.getKind(),
                        section.getOrder(),
                        section.getId(),
                        section.getTitle())))
        .containsExactlyElementsOf(
            templates().sections().stream()
                .map(section ->
                    entry(section.kind(), section.order(), section.id(), section.title()))
                .toList());
  }

  private static String entry(Object kind, int order, String id, String title) {
    return "%s %d %s %s".formatted(kind, order, id, title);
  }

  private Stream<Arguments> eachSection() {
    return sections().stream().map(section -> Arguments.argumentSet(section.getId(), section));
  }

  /** Returns the jte section of the module with the anchor of {@code section}. */
  private ApiSection template(ApiDocSection section) {
    return templates().sections().stream()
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
