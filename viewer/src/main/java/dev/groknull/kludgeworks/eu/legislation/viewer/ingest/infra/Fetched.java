// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.ingest.infra;

import dev.groknull.kludgeworks.eu.legislation.viewer.image.Images;
import java.net.URI;
import java.util.List;

/**
 * The fetched Formex package: its manifestation URI, read XML documents, and image source entries.
 */
record Fetched<T>(URI manifestation, List<T> documents, List<Images.Source> images) {
  Fetched {
    documents = List.copyOf(documents);
    images = List.copyOf(images);
  }
}
