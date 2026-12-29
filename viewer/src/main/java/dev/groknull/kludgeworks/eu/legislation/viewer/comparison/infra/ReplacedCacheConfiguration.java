// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.infra;

import com.github.benmanes.caffeine.cache.Caffeine;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.application.ComparisonCaches;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.annotation.Validated;

/**
 * Configures the cache of the replacements that pair two occurrences of two texts, in the process,
 * with Caffeine, up to {@code viewer.comparison.replaced-cache.size} pairs of texts.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ReplacedCacheConfiguration.ReplacedCacheProperties.class)
class ReplacedCacheConfiguration {

  @Bean
  CaffeineCacheManager replacedCacheManager(ReplacedCacheProperties properties) {
    var manager = new CaffeineCacheManager();
    manager.setCaffeine(Caffeine.newBuilder().maximumSize(properties.size()));
    manager.setAllowNullValues(false);
    manager.setCacheNames(List.of(ComparisonCaches.REPLACED));
    return manager;
  }

  /**
   * The settings of the cache of replacements, the {@code viewer.comparison.replaced-cache.*}
   * properties.
   *
   * @param size how many pairs of texts it keeps. An entry is a few eIds.
   */
  @ConfigurationProperties("viewer.comparison.replaced-cache")
  @Validated
  record ReplacedCacheProperties(@Positive long size) {}
}
