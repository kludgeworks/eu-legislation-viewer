// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Content;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

/**
 * Renders texts, whole or their occurrences from one eId to another, for example a fold of a
 * comparison, and keeps the HTML in Valkey ({@link HtmlCacheConfiguration}). The text is read and
 * decoded whole either way, which takes tenths of a second for the largest texts, and rendering the
 * largest whole takes as long again, so the HTML is kept and the text is read once. The decoded
 * text is not kept.
 */
@Component
public class LegalTextHtml {
  private static final Logger LOG = LoggerFactory.getLogger(LegalTextHtml.class);

  private final Content content;
  private final LegalImages legalImages;

  LegalTextHtml(Content content, LegalImages legalImages) {
    this.content = content;
    this.legalImages = legalImages;
  }

  /**
   * Returns the whole text as HTML, or none if no such text is stored. Only what is returned is
   * cached.
   */
  @Cacheable(
      cacheNames = HtmlCacheConfiguration.CACHE,
      key = "#text.value()",
      unless = "#result == null")
  public Optional<String> whole(TextId text) {
    var start = System.nanoTime();
    return content
        .read(text)
        .map(read -> {
          var rendered = LegalTextApi.legalHtml(List.of(read), legalImages.of(text), false);
          LOG.debug(
              "Rendered the whole text {}, not cached: {} KB of HTML, in {} ms",
              text.value(),
              rendered.length() / 1024,
              (System.nanoTime() - start) / 1_000_000);
          return rendered;
        });
  }

  /**
   * Returns the occurrences of the text from the occurrence {@code first} to the occurrence {@code
   * last}, as HTML. Each occurrence is whole, in the order of the text. Returns empty HTML if the
   * text does not have {@code first}, and none if no such text is stored. Only what is returned is
   * cached.
   */
  @Cacheable(
      cacheNames = HtmlCacheConfiguration.CACHE,
      key = "#text.value() + ':' + #first + ':' + #last",
      unless = "#result == null")
  public Optional<String> occurrences(TextId text, String first, String last) {
    var start = System.nanoTime();
    var read = content.read(text);
    if (read.isEmpty()) {
      return Optional.empty();
    }
    var occurrences = read.orElseThrow().occurrences(first, last);
    var rendered = LegalTextApi.legalHtml(occurrences, legalImages.of(text), false);
    LOG.debug(
        "Rendered occurrences of text {} from one eId to another, not cached: {} occurrences, {} KB"
            + " of HTML, in {} ms",
        text.value(),
        occurrences.size(),
        rendered.length() / 1024,
        (System.nanoTime() - start) / 1_000_000);
    return Optional.of(rendered);
  }
}
