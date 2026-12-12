// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.image.Images;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Gives the images of a stored text as the legal text needs them to write their addresses: the
 * names of the image files of the text, and the version of the renditions.
 */
@Component
public class ImageBindings {
  private final Images images;

  ImageBindings(Images images) {
    this.images = images;
  }

  /** Returns the images of {@code text}. A text with no images gets a binding with no files. */
  public ImageBinding of(TextId text) {
    return new ImageBinding(text, Set.copyOf(images.sourceUris(text).keySet()), images.version());
  }
}
