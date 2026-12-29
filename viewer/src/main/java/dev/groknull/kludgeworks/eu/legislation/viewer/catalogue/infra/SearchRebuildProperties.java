// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * When each viewer checks whether the search index needs a build ({@link SearchRebuild}), {@code
 * viewer.catalogue.search.*}. A build is due once a day after 02:00 UTC, and one viewer builds
 * while the others skip.
 *
 * @param startDelay the time from the start of a viewer to its first check
 * @param checkEvery the time between two checks
 * @param startWhenEmpty whether a viewer whose index has no act checks at once when it starts.
 *     Until the first build, Find cannot read the number of an act. The tests that start the
 *     application turn it off, because the check asks Cellar.
 */
@ConfigurationProperties("viewer.catalogue.search")
@Validated
record SearchRebuildProperties(
    @NotNull Duration startDelay, @NotNull Duration checkEvery, boolean startWhenEmpty) {}
