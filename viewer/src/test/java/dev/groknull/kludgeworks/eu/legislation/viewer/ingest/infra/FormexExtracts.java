// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.ingest.infra;

import com.google.devtools.build.runfiles.Runfiles;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiFunction;

/**
 * A Formex source on extracts of the English Formex that Cellar files under a CELEX number. The
 * extracts are in {@code viewer/src/test/resources/formex}, one folder for each CELEX number. The
 * {@code SOURCE} file of a folder gives the manifestation in Cellar and the elements that the
 * extract leaves out. There is no Formex in another language, or for a document without a folder.
 */
final class FormexExtracts implements FormexSource {

  @Override
  public <T> Optional<Fetched<T>> fetch(
      String celex, Language language, BiFunction<String, InputStream, T> read) {
    var folder = folder(celex);
    if (language != Language.ENG || !Files.isDirectory(folder)) {
      return Optional.empty();
    }
    var documents = new ArrayList<T>();
    try (var files = Files.list(folder)) {
      for (var file : files.filter(f -> f.toString().endsWith(".xml")).sorted().toList()) {
        try (var in = Files.newInputStream(file)) {
          documents.add(read.apply(Objects.requireNonNull(file.getFileName()).toString(), in));
        }
      }
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    var manifestation = URI.create("urn:extract:" + celex + ":" + language.code());
    return Optional.of(new Fetched<>(manifestation, documents, List.of()));
  }

  private static Path folder(String celex) {
    try {
      return Path.of(
          Runfiles.preload()
              .unmapped()
              .rlocation("_main/viewer/src/test/resources/formex/" + celex));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
