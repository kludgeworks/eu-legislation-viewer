// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.image.Images;
import gg.jte.Content;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Bridges the Kotlin legal-text views to the comparison's JTE templates.
 *
 * <p>The Whole text of a comparison can replace individual occurrences with {@link #instead}.
 * Kotlin leaves a hole for each replacement. This bridge writes the HTML and fills the holes after
 * the composition finishes, so a replacement can use this renderer to compose its own legal text. A
 * replacement in deleted words gets the renderer for the earlier text.
 */
@Component
public class LegalRenderer {
  private final Map<String, Otherwise> instead;
  private final @Nullable Images images;
  private final @Nullable TextId text;
  private final Set<String> activeFiles;
  private final @Nullable TextId deleted;
  private final Set<String> deletedFiles;
  private final @Nullable String imageVersion;

  LegalRenderer() {
    this(Map.of(), null, null, Set.of(), null, Set.of(), null);
  }

  @Autowired
  LegalRenderer(Images images) {
    this(Map.of(), images, null, Set.of(), null, Set.of(), null);
  }

  private LegalRenderer(
      Map<String, Otherwise> instead,
      @Nullable Images images,
      @Nullable TextId text,
      Set<String> activeFiles,
      @Nullable TextId deleted,
      Set<String> deletedFiles,
      @Nullable String imageVersion) {
    this.instead = Map.copyOf(instead);
    this.images = images;
    this.text = text;
    this.activeFiles = Set.copyOf(activeFiles);
    this.deleted = deleted;
    this.deletedFiles = Set.copyOf(deletedFiles);
    this.imageVersion = imageVersion;
  }

  /**
   * Returns a copy of this renderer that renders the occurrences whose eIds are in {@code instead}
   * as {@code instead} says. This applies wherever such an occurrence is, in all that the copy
   * renders.
   */
  public LegalRenderer instead(Map<String, Otherwise> instead) {
    return new LegalRenderer(
        instead, images, text, activeFiles, deleted, deletedFiles, imageVersion);
  }

  /** Returns a copy of this renderer bound to {@code text} for registered images. */
  public LegalRenderer forText(TextId text) {
    if (images == null) {
      return this;
    }
    var files = images.sourceUris(text).keySet();
    return forText(text, files, images.version());
  }

  /** Returns a copy of this renderer bound to {@code text} with explicit {@code availableFiles}. */
  LegalRenderer forText(TextId text, Set<String> availableFiles, String imageVersion) {
    return new LegalRenderer(
        instead, images, text, availableFiles, text, availableFiles, imageVersion);
  }

  /**
   * Returns a copy of this renderer bound to a comparison from {@code before} to {@code after}.
   * Deleted images use {@code before}, and other images use {@code after}.
   */
  public LegalRenderer forComparison(TextId before, TextId after) {
    if (images == null) {
      return this;
    }
    var beforeFiles = images.sourceUris(before).keySet();
    var afterFiles = images.sourceUris(after).keySet();
    return forComparison(before, beforeFiles, after, afterFiles, images.version());
  }

  /** Returns a copy bound to explicit file sets for {@code before} and {@code after}. */
  LegalRenderer forComparison(
      TextId before,
      Set<String> beforeFiles,
      TextId after,
      Set<String> afterFiles,
      String imageVersion) {
    return new LegalRenderer(instead, images, after, afterFiles, before, beforeFiles, imageVersion);
  }

  /** Returns a copy of this renderer whose active text is the deleted-side text. */
  public LegalRenderer deleted() {
    if (deleted == null || (deleted.equals(text) && deletedFiles.equals(activeFiles))) {
      return this;
    }
    return new LegalRenderer(
        instead, images, deleted, deletedFiles, deleted, deletedFiles, imageVersion);
  }

  /**
   * A different way to render an occurrence. It gets the occurrence and the renderer that renders
   * it. Within what it renders instead, the renderer can render the occurrence as it is ({@link
   * #asIs}) and what is in the occurrence.
   */
  @FunctionalInterface
  public interface Otherwise {
    Content render(Element occurrence, LegalRenderer html);
  }

  /**
   * Renders {@code element} with its own writer, even if it is to be rendered in a different way.
   */
  public Content asIs(Element element) {
    return withHoles(element, true);
  }

  /**
   * Renders {@code element} with everything in it. The {@code legalText} element of a text renders
   * the whole text.
   */
  public Content element(Element element) {
    var eId = element.name().equals("occurrence") ? element.attribute("eId") : null;
    var otherwise = eId == null ? null : instead.get(eId);
    if (otherwise != null) {
      return out -> otherwise.render(element, this).writeTo(out);
    }
    return withHoles(element, false);
  }

  /**
   * Returns a number, written as in the text, in the form that EUR-Lex prints it.
   *
   * <ul>
   *   <li>A whole number of four digits or more gets a no-break space between its thousands. For
   *       example, "6000" becomes "6 000".
   *   <li>Any other number stays as written. For example, "250" or "1.5".
   * </ul>
   */
  public String thousands(String number) {
    return LegalTextViews.thousands(number);
  }

  private Content withHoles(Element element, boolean asItself) {
    return out -> {
      var bindings =
          new ImageBindings(
              text == null ? null : new ImageBinding(text, activeFiles, imageVersion),
              deleted == null ? null : new ImageBinding(deleted, deletedFiles, imageVersion));
      var html = LegalTextViews.holed(List.of(element), null, asItself, bindings, instead.keySet());
      var parts = html.getParts();
      var holes = html.getHoles();
      for (int i = 0; i < holes.size(); i++) {
        out.writeContent(parts.get(i));
        var hole = holes.get(i);
        var occurrence = hole.getOccurrence();
        var eId = Objects.requireNonNull(occurrence.attribute("eId"));
        Objects.requireNonNull(instead.get(eId))
            .render(occurrence, hole.getDeletedSide() ? deleted() : this)
            .writeTo(out);
      }
      out.writeContent(parts.getLast());
    };
  }

  /** Returns whether an element named {@code name} has a writer outside a specific parent. */
  boolean renders(String name) {
    return LegalTextViews.renders(name);
  }
}
