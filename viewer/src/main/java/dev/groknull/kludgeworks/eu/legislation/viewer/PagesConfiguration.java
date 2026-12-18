// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Configures the clock of the pages. */
@Configuration(proxyBeanMethods = false)
class PagesConfiguration {

  /**
   * Returns the one {@link Clock}, which the pages use to tell which version applies today. The
   * rest of the code takes the time from it, as the {@code TimeZoneUsage} check asks. The clock is
   * in UTC, and each user of it gives its own zone.
   */
  @Bean
  @SuppressWarnings("TimeZoneUsage") // TimeZoneUsage has the other classes inject this bean
  Clock clock() {
    return Clock.systemUTC();
  }
}
