// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.image.Images;
import gg.jte.Content;
import gg.jte.TemplateOutput;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * The legal text as HTML for a page that still is a jte template: the bridge from such a page to
 * the Compose HTML renderer. It is bound to the texts of a comparison, for the addresses of their
 * images.
 *
 * <p>A page can write some occurrences in a different way, with {@link #instead}. For example, the
 * Whole text of a comparison shows the edits of each occurrence that differs and gives it a
 * sidenote. The renderer writes a hole in the place of each such occurrence, and this class writes
 * the page's content in the hole.
 */
@Component
public class LegalHtml {
  private final @Nullable Images images;
  private final @Nullable ImageBinding active;
  private final @Nullable ImageBinding deletedSide;
  private final Map<String, Otherwise> instead;

  /** A renderer with no texts bound: an image is a span. */
  LegalHtml() {
    this(null, null, null, Map.of());
  }

  /** A renderer with no texts bound that finds the images of the texts in {@code images}. */
  @Autowired
  LegalHtml(Images images) {
    this(images, null, null, Map.of());
  }

  private LegalHtml(
      @Nullable Images images,
      @Nullable ImageBinding active,
      @Nullable ImageBinding deletedSide,
      Map<String, Otherwise> instead) {
    this.images = images;
    this.active = active;
    this.deletedSide = deletedSide;
    this.instead = Map.copyOf(instead);
  }

  /**
   * A different way to write an occurrence. It gets the occurrence and the renderer that writes it.
   * In what it writes, the renderer can write the occurrence as it is ({@link #asIs}) and what is
   * in the occurrence.
   */
  @FunctionalInterface
  public interface Otherwise {
    /** Returns what the page writes in the place of {@code occurrence}. */
    Content render(Element occurrence, LegalHtml html);
  }

  /**
   * Returns a copy bound to a comparison from {@code before} to {@code after}. The deleted parts
   * use the images of {@code before}, and the other parts use the images of {@code after}.
   */
  public LegalHtml forComparison(TextId before, TextId after) {
    if (images == null) {
      return this;
    }
    return forComparison(
        before,
        images.sourceUris(before).keySet(),
        after,
        images.sourceUris(after).keySet(),
        images.version());
  }

  /** Returns a copy bound to the image files {@code beforeFiles} and {@code afterFiles}. */
  LegalHtml forComparison(
      TextId before,
      Set<String> beforeFiles,
      TextId after,
      Set<String> afterFiles,
      @Nullable String imageVersion) {
    return new LegalHtml(
        images,
        new ImageBinding(after, Set.copyOf(afterFiles), imageVersion),
        new ImageBinding(before, Set.copyOf(beforeFiles), imageVersion),
        instead);
  }

  /** Returns a copy whose images are those of the deleted side's text. */
  public LegalHtml deleted() {
    if (deletedSide == null) {
      return this;
    }
    return new LegalHtml(images, deletedSide, deletedSide, instead);
  }

  /**
   * Returns a copy that writes the occurrences whose eIds are in {@code instead} as {@code instead}
   * says, wherever such an occurrence is.
   */
  public LegalHtml instead(Map<String, Otherwise> instead) {
    return new LegalHtml(images, active, deletedSide, instead);
  }

  /**
   * Writes {@code element} with everything in it. The {@code legalText} element of a text writes
   * the whole text.
   */
  public Content element(Element element) {
    return out -> write(element, false, out);
  }

  /** Writes {@code element} as it is, even if it is to be written in a different way. */
  public Content asIs(Element element) {
    return out -> write(element, true, out);
  }

  private void write(Element element, boolean asIs, TemplateOutput out) {
    for (var piece : LegalTextViews.pieces(element, active, deletedSide, instead.keySet(), asIs)) {
      switch (piece) {
        case LegalPiece.Html html -> out.writeContent(html.getHtml());
        case LegalPiece.Hole hole -> {
          var occurrence = hole.getOccurrence();
          var otherwise = instead.get(occurrence.attribute("eId"));
          if (otherwise == null) {
            throw new IllegalStateException("A hole with no content: " + occurrence);
          }
          otherwise.render(occurrence, hole.getDeleted() ? deleted() : this).writeTo(out);
        }
      }
    }
  }
}
