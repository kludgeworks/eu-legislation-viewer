// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.legaltext;

import dev.kludgeworks.eulaw.content.TextId;
import dev.kludgeworks.eulaw.image.Images;
import java.util.Set;
import org.springframework.stereotype.Component;

/** Finds the images of the texts that the legal text writes. */
@Component
public class LegalImages {
  private final Images images;

  LegalImages(Images images) {
    this.images = images;
  }

  /** Returns the images of {@code text} on both sides. */
  public ImageBindings of(TextId text) {
    var binding = binding(text);
    return new ImageBindings(binding, binding);
  }

  /** The images of a comparison: deleted parts of {@code before}, others of {@code after}. */
  public ImageBindings of(TextId before, TextId after) {
    return new ImageBindings(binding(after), binding(before));
  }

  /** Returns no image on either side: images are written as spans. */
  public static ImageBindings none() {
    return new ImageBindings(null, null);
  }

  private ImageBinding binding(TextId text) {
    return new ImageBinding(text, Set.copyOf(images.sourceUris(text).keySet()), images.version());
  }
}
