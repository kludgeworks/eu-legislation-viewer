// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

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
public class OpenStreams {
  private static final Logger LOG = LoggerFactory.getLogger(OpenStreams.class);

  private final Set<SseEmitter> open = ConcurrentHashMap.newKeySet();
  private final AtomicBoolean stopping = new AtomicBoolean();

  /**
   * Opens a stream that lasts {@code lasts}, and then asks the client to connect again. A stream
   * that opens while the viewer stops ends at once.
   */
  public SseEmitter open(Duration lasts) {
    var emitter = new SseEmitter(lasts.toMillis());
    emitter.onCompletion(() -> open.remove(emitter));
    emitter.onTimeout(() -> open.remove(emitter));
    emitter.onError(e -> open.remove(emitter));
    open.add(emitter);
    if (stopping.get()) {
      end(emitter);
    }
    return emitter;
  }

  /**
   * Ends a stream. The code that ends a stream uses this method, not {@link SseEmitter#complete()}.
   * Spring does not call the callbacks of a stream that ends before its response starts, so the
   * callbacks alone do not remove such a stream. For example, the stream of a preparation that is
   * ready ends before the controller returns it.
   */
  public void end(SseEmitter emitter) {
    emitter.complete();
    open.remove(emitter);
  }

  /** Returns the number of streams that are open. */
  public int count() {
    return open.size();
  }

  /** Ends each open stream. The context publishes the event before the web server stops. */
  @EventListener(ContextClosedEvent.class)
  public void stop() {
    stopping.set(true);
    var count = open.size();
    open.forEach(this::end);
    LOG.info("Ended {} open streams, because the viewer stops", count);
  }
}
