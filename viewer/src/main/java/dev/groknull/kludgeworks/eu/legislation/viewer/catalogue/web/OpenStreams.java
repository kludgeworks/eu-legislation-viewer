// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import java.time.Duration;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * The streams of server-sent events that are open, so that they end when the viewer stops.
 *
 * <p>The graceful shutdown of the web server waits for each request that is open, and a stream is a
 * request that stays open. Without this class, a stream holds the shutdown until {@code
 * spring.lifecycle.timeout-per-shutdown-phase} and is then cut. When the viewer stops, this class
 * ends each stream, so the page or the client connects again at once, to a viewer that runs.
 */
@Component
class OpenStreams {
  private static final Logger LOG = LoggerFactory.getLogger(OpenStreams.class);

  private final Set<SseEmitter> open = ConcurrentHashMap.newKeySet();
  private final AtomicBoolean stopping = new AtomicBoolean();

  /**
   * Opens a stream that lasts {@code lasts}, and then asks the client to connect again. A stream
   * that opens while the viewer stops ends at once.
   */
  SseEmitter open(Duration lasts) {
    var emitter = new SseEmitter(lasts.toMillis());
    emitter.onCompletion(() -> open.remove(emitter));
    emitter.onTimeout(() -> open.remove(emitter));
    emitter.onError(e -> open.remove(emitter));
    open.add(emitter);
    if (stopping.get()) {
      emitter.complete();
    }
    return emitter;
  }

  /** Ends each open stream. The context publishes the event before the web server stops. */
  @EventListener(ContextClosedEvent.class)
  void stop() {
    stopping.set(true);
    var count = open.size();
    open.forEach(SseEmitter::complete);
    LOG.info("Ended {} open streams, because the viewer stops", count);
  }
}
