// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.content.application;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Content;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outline;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outlined;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.PublicText;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Tagging;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextOfAVersion;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextReplaced;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextStored;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.Decoder;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.Encoder;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.OutlinesVersion;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.PublicTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import net.sf.saxon.s9api.XdmNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Stores, reads and outlines texts, and gives their tags.
 *
 * <ul>
 *   <li>To store a text, the model writes it as JSON. If the SHA-256 of the JSON is the digest of
 *       the text kept for the version and language, nothing more is done. If not, the service
 *       outlines the text, removes the text before it and keeps the new one.
 *   <li>To read a text, the service reads its JSON and decodes it.
 *   <li>To outline a text or to give its tags, the service reads the outline and the tags that it
 *       kept when it stored the text ({@link OutlinedTexts}). It keeps those read last in the
 *       process. The decoded texts are not kept. A text whose outline other outline rules made
 *       ({@link OutlinesVersion}) is outlined again from its JSON, the first time it is outlined.
 * </ul>
 *
 * <p>Storing and reading are each one transaction, one observation and one log line. The
 * observations are {@code content.store}, {@code content.read} and {@code content.outline}. Each
 * gives a span and a timer.
 */
@Service
class ContentService implements Content {
  private static final Logger LOG = LoggerFactory.getLogger(ContentService.class);

  private final TextStore store;
  private final OutlinedTexts outlined;
  private final ApplicationEventPublisher events;
  private final ObservationRegistry observations;

  ContentService(
      TextStore store,
      OutlinedTexts outlined,
      ApplicationEventPublisher events,
      ObservationRegistry observations) {
    this.store = store;
    this.outlined = outlined;
    this.events = events;
    this.observations = observations;
  }

  @Override
  @Transactional
  public TextId store(String celex, Language language, String converter, XdmNode legalText) {
    return Observation.createNotStarted("content.store", observations)
        .observe(() -> doStore(celex, language, converter, legalText));
  }

  private TextId doStore(String celex, Language language, String converter, XdmNode legalText) {
    var start = System.nanoTime();
    var json = Encoder.encode(legalText);
    var digest = sha256(json);
    var kept = store.lock(celex, language);
    if (kept.isPresent() && MessageDigest.isEqual(kept.orElseThrow().digest(), digest)) {
      LOG.info(
          "Text {} of {} in {} is unchanged: {} KB of JSON, in {} ms",
          kept.orElseThrow().id(),
          celex,
          language.code(),
          json.length / 1024,
          millis(start));
      return kept.orElseThrow().id();
    }
    var made = outlined.outline(Decoder.element(json));
    kept.ifPresent(old -> store.remove(old.id()));
    var added = store.add(celex, language, converter, digest, made, OutlinesVersion.value(), json);
    events.publishEvent(
        kept.isPresent()
            ? new TextReplaced(kept.orElseThrow().id(), added.id(), celex, language)
            : new TextStored(added.id()));
    LOG.info(
        "Stored text {} of {} in {}{}: {} KB of JSON, {} KB stored, in {} ms",
        added.id(),
        celex,
        language.code(),
        kept.map(old -> ", replacing " + old.id()).orElse(""),
        json.length / 1024,
        added.bytes() / 1024,
        millis(start));
    return added.id();
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<Element> read(TextId text) {
    return Observation.createNotStarted("content.read", observations).observe(() -> doRead(text));
  }

  private Optional<Element> doRead(TextId text) {
    var start = System.nanoTime();
    var json = store.json(text);
    if (json.isEmpty()) {
      LOG.debug("No text {}", text);
      return Optional.empty();
    }
    var read = millis(start);
    var element = Decoder.element(json.orElseThrow());
    LOG.debug(
        "Read text {}: {} KB of JSON read in {} ms, decoded in {} ms",
        text,
        json.orElseThrow().length / 1024,
        read,
        millis(start) - read);
    return Optional.of(element);
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<PublicText> publicText(TextId text) {
    return read(text)
        .map(element -> {
          var start = System.nanoTime();
          var model = PublicTexts.of(element);
          LOG.debug("Text {} in the public model in {} ms", text, millis(start));
          return model;
        });
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<PublicText.OccurrenceWithFootnotes> publicOccurrence(TextId text, String eId) {
    var start = System.nanoTime();
    var occurrence =
        read(text).flatMap(element -> PublicTexts.occurrenceWithFootnotes(element, eId));
    LOG.debug(
        "Occurrence {} of text {} in the public model: {} in {} ms",
        eId,
        text,
        occurrence.isPresent() ? "found" : "none",
        millis(start));
    return occurrence;
  }

  @Override
  public PublicText.Occurrence publicOccurrence(Element occurrence) {
    return PublicTexts.occurrence(occurrence);
  }

  @Override
  public PublicText.Edited publicWording(Element occurrence) {
    return PublicTexts.edited(occurrence);
  }

  /** The outline and the tags are one read, as {@link OutlinedTexts} reads them, cached there. */
  @Override
  public Optional<Outlined> outlined(TextId text) {
    return outlined.of(text);
  }

  /** The outline is read as {@link OutlinedTexts} reads it, and cached there. */
  @Override
  public Optional<Outline> outline(TextId text) {
    return outlined.of(text).map(Outlined::outline);
  }

  /** The tags are read with the outline, as {@link OutlinedTexts} reads them, and cached there. */
  @Override
  public Optional<Tagging> tags(TextId text) {
    return outlined.of(text).map(Outlined::tags);
  }

  @Override
  @Transactional(readOnly = true)
  public boolean contains(TextId text) {
    return store.contains(text);
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<TextOfAVersion> versionOf(TextId text) {
    return store.versionOf(text);
  }

  @Override
  @Transactional(readOnly = true)
  public Map<String, TextId> texts(Collection<String> celexes, Language language) {
    return celexes.isEmpty() ? Map.of() : store.texts(celexes, language);
  }

  private static byte[] sha256(byte[] json) {
    try {
      return MessageDigest.getInstance("SHA-256").digest(json);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("Every JDK has SHA-256", e);
    }
  }

  private static long millis(long since) {
    return (System.nanoTime() - since) / 1_000_000;
  }
}
