// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import java.io.IOException;
import java.time.Duration;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.function.Predicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * The open streams of server-sent events that follow one thing each, its key. The controller that
 * owns the streams writes the events, with its {@link Sender}.
 *
 * <ul>
 *   <li>A stream sends the state of its key when it opens.
 *   <li>It sends it again each time the key changes ({@link #changed}).
 *   <li>It ends when the sender says that the state is final, when the client goes away, or after
 *       the time that the streams last.
 * </ul>
 *
 * <p>For example, the API and the page of an act each follow the preparation of the act's texts in
 * a language.
 *
 * @param <K> what a stream follows
 */
public final class EventStreams<K> {
  private static final Logger LOG = LoggerFactory.getLogger(EventStreams.class);

  private final Set<Stream<K>> streams = new CopyOnWriteArraySet<>();
  private final OpenStreams open;
  private final Duration lasts;
  private final Sender<K> sender;

  /**
   * Makes the streams of a controller.
   *
   * @param open the streams of the viewer, which end when the viewer stops
   * @param lasts how long a stream lasts at most
   * @param sender writes the state of a key to a stream
   */
  public EventStreams(OpenStreams open, Duration lasts, Sender<K> sender) {
    this.open = open;
    this.lasts = lasts;
    this.sender = sender;
  }

  /** Opens a stream that follows {@code key}, and sends its state. */
  public SseEmitter open(K key) {
    var stream = new Stream<>(open.open(lasts), key);
    stream.emitter().onCompletion(() -> streams.remove(stream));
    stream.emitter().onTimeout(() -> streams.remove(stream));
    stream.emitter().onError(e -> streams.remove(stream));
    streams.add(stream);
    send(stream);
    return stream.emitter();
  }

  /** Sends the state again to each stream whose key {@code changed} accepts. */
  public void changed(Predicate<? super K> changed) {
    for (var stream : streams) {
      if (changed.test(stream.key())) {
        send(stream);
      }
    }
  }

  private void send(Stream<K> stream) {
    try {
      if (sender.send(stream.emitter(), stream.key())) {
        open.end(stream.emitter());
        streams.remove(stream);
      }
    } catch (IOException | IllegalStateException e) {
      // The client went away, so its stream is no longer necessary.
      LOG.debug("A stream closed: {}", e.toString());
      streams.remove(stream);
    }
  }

  /**
   * Writes the current state of a key to a stream.
   *
   * @param <K> what a stream follows
   */
  @FunctionalInterface
  public interface Sender<K> {
    /**
     * Sends the current state of {@code key}. It reads the state again for each event.
     *
     * @return whether the state is final, so the stream ends
     */
    boolean send(SseEmitter emitter, K key) throws IOException;
  }

  private record Stream<K>(SseEmitter emitter, K key) {}
}
