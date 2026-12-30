// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ApiResourceView;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ApiTermView;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiDocSection;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiDocSections;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExample;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Comparator;
import java.util.List;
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
 *   <li>A module gives its sections as an {@link ApiDocSections} bean: each one is a resource or a
 *       problem type, with the Kotlin composable that writes it. For example, the catalogue's
 *       {@code ActSection} and the comparison's {@code ComparisonSection}.
 *   <li>{@code api/snippets/<name>/example.json}: an example, one real exchange, as the module's
 *       documenting tests record it. A section shows an example by its name.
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

  private final Sections sections;

  ApiDocs(
      List<ApiDocSections> modules,
      @Value("classpath*:api/snippets/*/*/example.json") Resource... examples) {
    var sorted =
        modules.stream()
            .flatMap(module -> module.getSections().stream())
            .sorted(
                Comparator.comparing(ApiDocSection::getKind)
                    .thenComparingInt(ApiDocSection::getOrder))
            .toList();
    this.sections =
        new Sections(
            ofKind(sorted, ApiDocSection.Kind.RESOURCE),
            ofKind(sorted, ApiDocSection.Kind.PROBLEM),
            examples(examples));
  }

  /** Returns the sections of the documentation. */
  Sections read() {
    return sections;
  }

  /**
   * The sections of the documentation.
   *
   * @param resources the resources, in order
   * @param problems the problem types, in order
   * @param examples the examples
   */
  record Sections(
      List<ApiDocSection> resources, List<ApiDocSection> problems, ApiExamples examples) {
    /** Returns the resources, as the contents list them. */
    List<ApiResourceView> resourceViews() {
      return resources.stream()
          .map(section -> new ApiResourceView(section.getId(), section.getTitle()))
          .toList();
    }

    /** Returns the problem types, as the contents list them. */
    List<ApiTermView> problemViews() {
      return problems.stream().map(section -> new ApiTermView(section.getId())).toList();
    }
  }

  private static List<ApiDocSection> ofKind(List<ApiDocSection> sections, ApiDocSection.Kind kind) {
    return sections.stream().filter(section -> section.getKind() == kind).toList();
  }

  /** Returns each example by its name, for example {@code act/lookup}. */
  private static ApiExamples examples(Resource... found) {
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
