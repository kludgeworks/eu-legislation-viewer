// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Content;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.image.Images;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

/**
 * Renders stored texts or occurrence ranges with Compose HTML and keeps the HTML in Valkey ({@link
 * HtmlCacheConfiguration}). A cache miss reads and decodes the whole text for either kind of
 * render, which takes tenths of a second for the largest texts. Rendering the largest whole text
 * takes as long again, so later requests reuse the HTML. The decoded text is discarded after
 * rendering.
 */
@Component
class RenderedTexts {
  private static final Logger LOG = LoggerFactory.getLogger(RenderedTexts.class);

  private final Content content;
  private final Images images;

  RenderedTexts(Content content, Images images) {
    this.content = content;
    this.images = images;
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
    var binding = imageBinding(text);
    return content
        .read(text)
        .map(read -> {
          var rendered = LegalTextViews.html(List.of(read), binding);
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
    var binding = imageBinding(text);
    var occurrences = read.get().occurrences(first, last);
    var rendered = LegalTextViews.html(occurrences, binding);
    LOG.debug(
        "Rendered occurrences of text {} from one eId to another, not cached: {} occurrences, {} KB"
            + " of HTML, in {} ms",
        text.value(),
        occurrences.size(),
        rendered.length() / 1024,
        (System.nanoTime() - start) / 1_000_000);
    return Optional.of(rendered);
  }

  private ImageBinding imageBinding(TextId text) {
    return new ImageBinding(text, Set.copyOf(images.sourceUris(text).keySet()), images.version());
  }
}
