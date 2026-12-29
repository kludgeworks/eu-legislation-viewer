// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.PreparationChanged;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.EventStreams;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.OpenStreams;
import java.io.IOException;
import java.time.Duration;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * The open streams of the preparations of acts, as server-sent events. A page that waits for a text
 * has one ({@link PreparationController}), and so has a client of the API ({@link
 * ApiPreparationController}). Each writes its events in its own way, its {@link Sender}. A stream
 * ends when the preparation is settled.
 */
final class PreparationStreams {
  /** How long a stream lasts before the client is asked to connect again. */
  private static final Duration LASTS = Duration.ofMinutes(10);

  private final EventStreams<Followed> streams;

  PreparationStreams(OpenStreams open, Sender sender) {
    this.streams =
        new EventStreams<>(
            open, LASTS, (emitter, key) -> sender.send(emitter, key.act(), key.language()));
  }

  /** Opens a stream of the preparation of the act in the language, and sends its state. */
  SseEmitter open(ActIdentifier act, Language language) {
    return streams.open(new Followed(act, language));
  }

  /** Sends the preparation that changed to each stream of it. */
  void changed(PreparationChanged changed) {
    streams.changed(new Followed(changed.act(), changed.language())::equals);
  }

  /** Writes the current state of a preparation to a stream. */
  @FunctionalInterface
  interface Sender {
    /**
     * Sends the current state of the preparation of the act in the language. It reads the act
     * again, because the act may have versions that it did not have when the stream began.
     *
     * @return whether the preparation is settled, so the stream ends
     */
    boolean send(SseEmitter emitter, ActIdentifier act, Language language) throws IOException;
  }

  private record Followed(ActIdentifier act, Language language) {}
}
