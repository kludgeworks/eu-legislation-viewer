// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * How the page Find waits ({@link FindController}), {@code viewer.find.*}.
 *
 * @param timeLimit how long Find waits for the lookup of an act that the catalogue does not have
 *     yet. A lookup at the Publications Office takes some seconds. After this time, the page says
 *     that the Publications Office did not answer yet, and the lookup continues in the background:
 *     when the reader tries again, the catalogue can have the act.
 */
@ConfigurationProperties("viewer.find")
@Validated
record FindProperties(@NotNull Duration timeLimit) {}
