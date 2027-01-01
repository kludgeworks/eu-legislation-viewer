// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.image;

import dev.kludgeworks.eulaw.content.TextId;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** Path template and URL builders for converted Formex WebP images. */
public final class ImageUrls {
  private static final String ROOT = "/images/";

  /** Path pattern of the image endpoint. */
  public static final String PATH = ROOT + "{id}/{file}";

  /** The parameter with the {@link Images.Variant} of the image. */
  public static final String VARIANT = "variant";

  /** The parameter with the version of the image, which lets a browser keep it. */
  public static final String VERSION = "v";

  private static final String ORIGINAL = "?" + VARIANT + "=" + Images.Variant.ORIGINAL.word();

  private ImageUrls() {}

  /** Returns the preview image path for {@code file} in {@code text}. */
  public static String preview(TextId text, String file) {
    return ROOT + text.value() + "/" + encodeSegment(file);
  }

  /** Returns the versioned preview image path for {@code file} in {@code text}. */
  public static String preview(TextId text, String file, String version) {
    return preview(text, file) + "?" + VERSION + "=" + encodeSegment(version);
  }

  /** Returns the full-size image path for {@code file} in {@code text}. */
  public static String original(TextId text, String file) {
    return preview(text, file) + ORIGINAL;
  }

  /** Returns the versioned full-size image path for {@code file} in {@code text}. */
  public static String original(TextId text, String file, String version) {
    return preview(text, file) + ORIGINAL + "&" + VERSION + "=" + encodeSegment(version);
  }

  private static String encodeSegment(String segment) {
    // URLEncoder uses '+' for spaces; RFC 3986 path segments use '%20'.
    return URLEncoder.encode(segment, StandardCharsets.UTF_8).replace("+", "%20");
  }
}
