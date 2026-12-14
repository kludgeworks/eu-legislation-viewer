// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.content.application;

/**
 * The caches that the services of the module use, by name. The infrastructure configures them. They
 * are keyed by text identities, which are never used again, so none is invalidated.
 */
public final class ContentCaches {
  /** The cache of the outlines and the tags of texts ({@link OutlinedTexts}), by text identity. */
  public static final String OUTLINES = "outlines";

  private ContentCaches() {}
}
