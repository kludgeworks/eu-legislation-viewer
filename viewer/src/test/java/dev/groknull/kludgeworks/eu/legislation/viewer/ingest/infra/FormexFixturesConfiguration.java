// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.ingest.infra;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Gives Formex from the converter's fixtures in place of Cellar's, for the app's tests. The source
 * is {@link FormexFixtures}.
 */
@TestConfiguration(proxyBeanMethods = false)
public class FormexFixturesConfiguration {

  @Bean
  @Primary
  FormexFixtures formexFixtures() {
    return new FormexFixtures();
  }
}
