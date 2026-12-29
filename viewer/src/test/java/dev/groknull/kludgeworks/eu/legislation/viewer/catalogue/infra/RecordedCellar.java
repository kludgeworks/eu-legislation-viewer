// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Searches;
import java.util.List;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

/**
 * A stand-in for Cellar that gives its recorded answers: the act 2015/1998 as {@link RecordedActs}
 * reads it ({@link RecordedActSource}), and the first page of the search for the words "aviation
 * security". It finds nothing for other searches.
 */
@TestConfiguration(proxyBeanMethods = false)
@Import(RecordedActSource.class)
public class RecordedCellar {
  @Bean
  @Primary
  Searches recordedSearch() {
    return query ->
        query.words().equals(List.of("aviation", "security")) && query.offset() == 0
            ? CellarSearch.found(RecordedActs.answer("search-aviation-security.json"), 20)
            : new Searches.Found(List.of(), false);
  }
}
