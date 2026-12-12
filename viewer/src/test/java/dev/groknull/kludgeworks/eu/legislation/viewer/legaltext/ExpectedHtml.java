// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext;

import static dev.groknull.kludgeworks.eu.legislation.viewer.site.HtmlParity.assertSameLegalText;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * The HTML that the legal text must write for a fixture, in a file of {@code
 * viewer/src/test/resources/legaltext/expected/{test}/{fixture}.html}. A file holds the exact
 * string that the renderer returned when the file was written. A test compares its output with the
 * file: each text node exactly, the attributes in any order. A missing file fails the test.
 *
 * <p>To write the files again, for example after an intended change of the HTML, run a test class
 * with the system property {@code legaltext.expected.write=true}, then read the diff of the files:
 *
 * <pre>
 * bazel run //viewer/src/test/java/dev/groknull/kludgeworks/eu/legislation/viewer/legaltext:LegalTextTest \
 *     -- --jvm_flag=-Dlegaltext.expected.write=true
 * </pre>
 */
final class ExpectedHtml {
  /** The folder of the files, from the root of the workspace. */
  private static final Path FOLDER = Path.of("viewer/src/test/resources/legaltext/expected");

  private static final boolean WRITE = Boolean.getBoolean("legaltext.expected.write");
  private static final Pattern NAME = Pattern.compile("[A-Za-z0-9._/-]+");

  /** The HTML of each fixture of this run, to find two fixtures with one name. */
  private static final Map<Path, String> SEEN = new ConcurrentHashMap<>();

  private final String test;

  /** The expected HTML of the fixtures of the test class {@code test}. */
  ExpectedHtml(String test) {
    this.test = test;
  }

  /**
   * Returns {@code name} as the name of a fixture: in lower case, with a hyphen for each run of
   * other characters than letters and digits. For example, "rank 0" becomes "rank-0".
   */
  static String slug(String name) {
    return name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
  }

  /** Asserts that {@code actual} is the same legal text as the file of {@code fixture}. */
  void assertSame(String fixture, String actual) {
    assertSameLegalText(actual, expected(fixture, actual));
  }

  /**
   * Asserts that {@code actual} is the same legal text as the file of {@code fixture}, both in a
   * {@code tag} element. A parser can drop a space at the start of a body, or move an element out
   * of a context that it does not have.
   */
  void assertSameIn(String tag, String fixture, String actual) {
    var expected = expected(fixture, actual);
    assertSameLegalText(
        "<" + tag + ">" + actual + "</" + tag + ">", "<" + tag + ">" + expected + "</" + tag + ">");
  }

  /**
   * Asserts that {@code actual} is the string of the file of {@code fixture}, character for
   * character.
   */
  void assertExactly(String fixture, String actual) {
    assertThat(actual).isEqualTo(expected(fixture, actual));
  }

  /**
   * Returns the HTML in the file of {@code fixture}, after it writes {@code actual} there if asked.
   */
  private String expected(String fixture, String actual) {
    if (!NAME.matcher(fixture).matches() || fixture.startsWith("/") || fixture.contains("..")) {
      throw new IllegalArgumentException("Not a name for a fixture: " + fixture);
    }
    var file = FOLDER.resolve(test).resolve(fixture + ".html");
    var before = SEEN.putIfAbsent(file, actual);
    if (before != null && !before.equals(actual)) {
      throw new AssertionError("Two fixtures with the name " + test + "/" + fixture);
    }
    try {
      if (WRITE) {
        var written = workspace().resolve(file);
        Files.createDirectories(Objects.requireNonNull(written.getParent()));
        Files.writeString(written, actual, StandardCharsets.UTF_8);
        return actual;
      }
      if (!Files.exists(file)) {
        throw new AssertionError(
            "No expected HTML at "
                + file
                + ": write it with -Dlegaltext.expected.write=true (see ExpectedHtml)");
      }
      return Files.readString(file, StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /** Returns the root of the source tree, which {@code bazel run} gives. */
  private static Path workspace() {
    var root = System.getenv("BUILD_WORKSPACE_DIRECTORY");
    if (root == null) {
      throw new IllegalStateException(
          "Write the expected HTML with bazel run: BUILD_WORKSPACE_DIRECTORY is not set");
    }
    return Path.of(root);
  }
}
