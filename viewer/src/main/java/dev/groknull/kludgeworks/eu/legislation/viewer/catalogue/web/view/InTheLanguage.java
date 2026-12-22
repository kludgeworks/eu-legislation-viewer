// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Timeline;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * The versions of an act in the language of a page, as {@link TheVersions} gives them to the
 * controller. A view reads them.
 *
 * @param timeline the versions in the language ({@link TheVersions#in(Timeline,
 *     dev.groknull.kludgeworks.eu.legislation.viewer.language.Language)}), or null if no version is
 *     in it
 * @param today the version of {@code timeline} that applies today ({@link
 *     TheVersions#applicableOn(Timeline, java.time.LocalDate)}), or null if none does
 */
public record InTheLanguage(@Nullable Timeline timeline, @Nullable Version today) {

  /** Returns the versions in the language, or empty if no version is in it. */
  public Optional<Timeline> versions() {
    return Optional.ofNullable(timeline);
  }
}
