// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Timeline;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * The versions of an act in the language of a page, as the domain gives them to the controller. A
 * view reads them.
 *
 * @param timeline the versions in the language, or null if no version is in it
 * @param today the version of {@code timeline} that applies today, or null if none does
 */
public record InTheLanguage(@Nullable Timeline timeline, @Nullable Version today) {

  /** Returns the versions in the language, or empty if no version is in it. */
  public Optional<Timeline> versions() {
    return Optional.ofNullable(timeline);
  }
}
