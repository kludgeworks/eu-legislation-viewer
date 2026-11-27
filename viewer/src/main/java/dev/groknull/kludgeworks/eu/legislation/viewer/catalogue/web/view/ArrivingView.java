// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import java.util.Optional;

/**
 * A notice about new versions of a prepared act. These versions appeared after the act was
 * prepared, and they are being prepared now. The notice shows on the pages of the act. The pages do
 * not change while the reader reads them. The new versions are there the next time the page loads.
 *
 * @param notice the text that says what appeared. For example: "A new version has appeared:
 *     02015R1998-20261201, applies from 1 December 2026. It's being prepared and will be here the
 *     next time you load this page."
 */
public record ArrivingView(Message notice) {

  /** Returns the notice for the new versions of {@code preparation}, or none if it has none. */
  public static Optional<ArrivingView> of(Preparation preparation) {
    var arriving = preparation.arriving();
    if (arriving.isEmpty()) {
      return Optional.empty();
    }
    return Optional.of(
        new ArrivingView(
            Message.of("arriving.notice")
                .with("count", arriving.size())
                .with("texts", arriving.stream().map(ArrivingView::version).toList())));
  }

  private static Message version(Version version) {
    return Message.of("arriving.text").with("celex", version.celex()).with("day", version.date());
  }
}
