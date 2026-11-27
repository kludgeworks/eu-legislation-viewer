// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ApiResourceView;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ApiTermView;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExample;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiSection;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiSections;
import gg.jte.Content;
import gg.jte.TemplateEngine;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * The sections of the API's documentation, as each module gives them. The documentation page shows
 * them ({@link ApiDocsController}), and the contents beside it and beside the About page list them.
 *
 * <ul>
 *   <li>A module gives its sections as an {@link ApiSections} bean: each one is a resource or a
 *       problem type, with its template. For example, the catalogue's {@code api/resources/act.jte}
 *       and the comparison's {@code api/resources/comparison.jte}.
 *   <li>{@code api/snippets/<name>/example.json}: an example, one real exchange, as the module's
 *       documenting tests record it. A template shows an example by its name, with {@code
 *       layout/apiExample.jte}.
 * </ul>
 *
 * Thus a module documents its section without the catalogue knowing it. The examples are read one
 * time, when the application starts.
 */
@Component
final class ApiDocs {
  private static final String SNIPPETS = "api/snippets/";
  private static final String EXAMPLE = "/example.json";
  private static final JsonMapper JSON = JsonMapper.builder().build();

  private final TemplateEngine templates;
  private final List<ApiSection> sections;
  private final ApiExamples examples;

  ApiDocs(
      TemplateEngine templates,
      List<ApiSections> modules,
      @Value("classpath*:api/snippets/*/*/example.json") Resource[] examples) {
    this.templates = templates;
    this.sections =
        modules.stream()
            .flatMap(module -> module.sections().stream())
            .sorted(Comparator.comparing(ApiSection::kind).thenComparingInt(ApiSection::order))
            .toList();
    this.examples = examples(examples);
  }

  /** Returns the sections of the documentation. */
  Sections read() {
    return new Sections(
        sections.stream()
            .filter(section -> section.kind() == ApiSection.Kind.RESOURCE)
            .map(section ->
                new ApiResourceView(section.id(), section.title(), written(section.template())))
            .toList(),
        examples,
        sections.stream()
            .filter(section -> section.kind() == ApiSection.Kind.PROBLEM)
            .map(section -> new ApiTermView(section.id(), written(section.template())))
            .toList());
  }

  /**
   * The sections of the documentation.
   *
   * @param resources the resources, in order
   * @param examples the examples
   * @param problems the problem types, in order
   */
  record Sections(
      List<ApiResourceView> resources, ApiExamples examples, List<ApiTermView> problems) {}

  /** Returns what the template of a section writes, with the examples. */
  private Content written(String template) {
    return output -> templates.render(template, Map.of("examples", examples), output);
  }

  /** Returns each example by its name, for example {@code act/lookup}. */
  private static ApiExamples examples(Resource[] found) {
    var byName = new TreeMap<String, ApiExample>();
    for (var example : found) {
      try (var in = example.getInputStream()) {
        var path = example.getURL().getPath();
        byName.put(
            path.substring(
                path.lastIndexOf(SNIPPETS) + SNIPPETS.length(), path.lastIndexOf(EXAMPLE)),
            JSON.readValue(in, ApiExample.class));
      } catch (IOException e) {
        throw new UncheckedIOException(e);
      }
    }
    return new ApiExamples(byName);
  }
}
