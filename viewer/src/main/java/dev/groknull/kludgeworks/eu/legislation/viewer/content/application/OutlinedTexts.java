// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.content.application;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outlined;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.Decoder;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.Outlines;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.OutlinesVersion;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.TheTagsOfAText;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads the outline and the tags of a text, which the store kept when it stored the text. {@link
 * ContentService} gives each of them from this one read.
 *
 * <p>The two are cached in the process together, by the identity of the text ({@link
 * ContentCaches}). A text whose outline other outline rules made ({@link OutlinesVersion}) is
 * outlined again from its JSON, one time, and its new outline and tags are kept.
 *
 * <p>Each read is one transaction and one observation, {@code content.outline}, which gives a span
 * and a timer.
 */
@Component
public class OutlinedTexts {
  private static final Logger LOG = LoggerFactory.getLogger(OutlinedTexts.class);

  private final TextStore store;
  private final ObservationRegistry observations;
  private final TheTagsOfAText tags;

  OutlinedTexts(TextStore store, ObservationRegistry observations, TheTagsOfAText tags) {
    this.store = store;
    this.observations = observations;
    this.tags = tags;
  }

  /** Returns the outline and the tags of the text. Returns none if no such text is stored. */
  @Cacheable(cacheNames = ContentCaches.OUTLINES, unless = "#result == null")
  @Transactional
  public Optional<Outlined> of(TextId text) {
    return Observation.createNotStarted("content.outline", observations)
        .observe(() -> outlined(text));
  }

  private Optional<Outlined> outlined(TextId text) {
    var start = System.nanoTime();
    var outlined = store.outline(text, OutlinesVersion.value()).or(() -> outlineAgain(text, start));
    LOG.debug(
        "Outlined text {}, not cached: {} in {} ms",
        text,
        outlined.isPresent() ? "kept" : "no text",
        millis(start));
    return outlined;
  }

  /**
   * Outlines the text again from its JSON, and keeps the new outline and tags. Returns empty if no
   * such text is kept.
   */
  private Optional<Outlined> outlineAgain(TextId text, long start) {
    return store
        .json(text)
        .map(json -> {
          var outlined = outline(Decoder.element(json));
          store.outline(text, outlined, OutlinesVersion.value());
          LOG.info(
              "Outlined text {} again, by the outline rules {}: {} occurrences tagged, {} deleted"
                  + " occurrences kept, in {} ms",
              text,
              OutlinesVersion.value(),
              outlined.tags().occurrences().size(),
              outlined.tags().deletedOccurrences().size(),
              millis(start));
          return outlined;
        });
  }

  /**
   * Returns the outline and the tags of {@code text} ({@link Outlines#of}, {@link
   * TheTagsOfAText#of}).
   *
   * @param text the element of a text, {@code legalText}
   */
  Outlined outline(Element text) {
    return new Outlined(Outlines.of(text), tags.of(text));
  }

  private static long millis(long since) {
    return (System.nanoTime() - since) / 1_000_000;
  }
}
