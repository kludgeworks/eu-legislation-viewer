// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.formex.converter;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Objects;
import net.sf.saxon.s9api.Processor;
import net.sf.saxon.s9api.SaxonApiException;
import net.sf.saxon.s9api.XdmNode;

/**
 * Writes the converter's expected output for every fixture in scope into
 * libs/formex-converter/src/test/resources/expected, and removes the files of fixtures that are
 * gone. Run it after a deliberate change to the converter, then review the diff: {@code mise run
 * gen:converter-expected}.
 */
public final class UpdateExpected {

  private UpdateExpected() {}

  public static void main(String[] args) throws IOException, SaxonApiException {
    var workspace = System.getenv("BUILD_WORKSPACE_DIRECTORY");
    if (workspace == null) {
      throw new IllegalStateException("run with bazel run (mise run gen:converter-expected)");
    }
    var out =
        Path.of(workspace, "libs", "formex-converter", "src", "test", "resources", "expected");
    var saxon = new Processor(false);
    var stylesheet = new Stylesheet(saxon);
    var written = new HashSet<Path>();
    for (var fixture : Manifestations.fixtures().toList()) {
      var file = out.resolve(fixture.name() + ".xml");
      Files.createDirectories(Objects.requireNonNull(file.getParent()));
      XdmNode legalText;
      try {
        legalText = fixture.legalText(stylesheet);
      } catch (Stylesheet.Failure e) {
        throw new IllegalStateException(fixture.name() + ": " + e.getMessage(), e);
      }
      Files.writeString(file, ExpectedOutput.serialize(saxon, legalText), StandardCharsets.UTF_8);
      written.add(file);
    }
    try (var files = Files.walk(out)) {
      files
          .filter(f -> f.toString().endsWith(".xml") && !written.contains(f))
          .forEach(UpdateExpected::delete);
    }
    System.out.println(written.size() + " expected outputs in " + out);
  }

  private static void delete(Path file) {
    try {
      Files.delete(file);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
