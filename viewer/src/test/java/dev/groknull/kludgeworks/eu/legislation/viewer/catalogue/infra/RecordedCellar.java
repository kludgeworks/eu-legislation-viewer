// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Eli;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Searches;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.ActSource;
import java.util.List;
import java.util.Optional;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * A stand-in for Cellar that gives its recorded answers: the act 2015/1998 as {@link RecordedActs}
 * reads it, and the first page of the search for the words "aviation security". It finds nothing
 * for other searches.
 */
@TestConfiguration(proxyBeanMethods = false)
public class RecordedCellar {
  private static final Act ACT = RecordedActs.act(new ActIdentifier("32015R1998"));

  @Bean
  @Primary
  Searches recordedSearch() {
    return query ->
        query.words().equals(List.of("aviation", "security")) && query.offset() == 0
            ? CellarSearch.found(RecordedActs.answer("search-aviation-security.json"), 20)
            : new Searches.Found(List.of(), false);
  }

  @Bean
  @Primary
  ActSource recordedActs() {
    return new ActSource() {
      @Override
      public Optional<Act> find(ActIdentifier id) {
        return id.equals(ACT.id()) ? Optional.of(ACT) : Optional.empty();
      }

      @Override
      public Optional<Act> find(Eli eli) {
        return eli.equals(ACT.eli()) ? Optional.of(ACT) : Optional.empty();
      }

      @Override
      public Optional<Act> findByVersion(String celex) {
        return ACT.timeline().versions().stream().anyMatch(each -> each.celex().equals(celex))
            ? Optional.of(ACT)
            : Optional.empty();
      }
    };
  }
}
