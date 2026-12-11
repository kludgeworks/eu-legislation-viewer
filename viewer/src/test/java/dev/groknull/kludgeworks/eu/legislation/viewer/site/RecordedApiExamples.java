// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.TreeMap;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import tools.jackson.databind.json.JsonMapper;

/**
 * The examples of the API that the documenting tests recorded ({@code
 * api/snippets/<name>/example.json}), read from the classpath by their name as the documentation
 * page reads them. For example, {@code act/lookup}.
 */
public final class RecordedApiExamples {
  private static final String SNIPPETS = "api/snippets/";
  private static final String EXAMPLE = "/example.json";
  private static final JsonMapper JSON = JsonMapper.builder().build();

  private RecordedApiExamples() {}

  /** Returns every recorded example, by its name. */
  public static ApiExamples all() {
    var byName = new TreeMap<String, ApiExample>();
    try {
      for (var example :
          new PathMatchingResourcePatternResolver()
              .getResources("classpath*:" + SNIPPETS + "*/*" + EXAMPLE)) {
        var path = example.getURL().getPath();
        try (var in = example.getInputStream()) {
          byName.put(
              path.substring(
                  path.lastIndexOf(SNIPPETS) + SNIPPETS.length(), path.lastIndexOf(EXAMPLE)),
              JSON.readValue(in, ApiExample.class));
        }
      }
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return new ApiExamples(byName);
  }
}
