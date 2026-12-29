// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Eli;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.ActSource;
import java.util.Optional;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * A stand-in for Cellar that gives the act 2015/1998 as {@link RecordedActs} reads it, and no other
 * act. The search stays the real one.
 */
@TestConfiguration(proxyBeanMethods = false)
public class RecordedActSource {
  private static final Act ACT = RecordedActs.act(new ActIdentifier("32015R1998"));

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
