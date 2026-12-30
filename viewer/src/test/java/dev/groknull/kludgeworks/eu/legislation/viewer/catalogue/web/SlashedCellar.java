// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Eli;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.ActSource;
import java.util.Optional;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Cellar, which knows only the act with the slash. The comparison's test uses it also. */
@TestConfiguration(proxyBeanMethods = false)
public class SlashedCellar {
  @Bean
  @Primary
  ActSource slashedCellar() {
    var act = SlashedAct.act();
    return new ActSource() {
      @Override
      public Optional<Act> find(ActIdentifier id) {
        return Optional.of(act).filter(found -> found.id().equals(id));
      }

      @Override
      public Optional<Act> find(Eli eli) {
        return Optional.empty();
      }

      @Override
      public Optional<Act> findByVersion(String celex) {
        return Optional.of(act)
            .filter(found ->
                found.timeline().versions().stream().anyMatch(v -> v.celex().equals(celex)));
      }
    };
  }
}
