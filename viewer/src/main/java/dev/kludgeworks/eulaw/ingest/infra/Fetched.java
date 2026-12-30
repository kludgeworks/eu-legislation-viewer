// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.ingest.infra;

import dev.kludgeworks.eulaw.image.Images;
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
