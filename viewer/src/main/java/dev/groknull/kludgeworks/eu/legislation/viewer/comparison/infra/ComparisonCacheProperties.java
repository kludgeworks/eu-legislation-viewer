// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.infra;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * The settings of the kept comparisons, the {@code viewer.comparison.cache.*} properties.
 *
 * @param ttl how long an entry lives after it is written
 */
@ConfigurationProperties("viewer.comparison.cache")
@Validated
record ComparisonCacheProperties(@NotNull Duration ttl) {}
