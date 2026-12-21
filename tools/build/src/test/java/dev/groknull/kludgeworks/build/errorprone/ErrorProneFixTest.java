// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.build.errorprone;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ErrorProneFixTest {
  private static final Path ROOT = Path.of("").toAbsolutePath().resolve("repo");

  @Test
  void aPathToTheRootIsTheWholeWorkspace() {
    assertThat(ErrorProneFix.relative(ROOT, ".")).isEmpty();
    assertThat(ErrorProneFix.relative(ROOT, ROOT + "/")).isEmpty();
    assertThat(ErrorProneFix.relative(ROOT, "./viewer/src/")).isEqualTo("viewer/src");
    assertThat(ErrorProneFix.relative(ROOT, ROOT.resolve("viewer").toString())).isEqualTo("viewer");
  }

  @Test
  void aPathToTheRootWidensTheScopeToTheWholeWorkspace() {
    assertThat(ErrorProneFix.scope(ROOT, List.of("viewer", "."))).isEmpty();
    assertThat(ErrorProneFix.scope(ROOT, List.of(".", "viewer"))).isEmpty();
    assertThat(ErrorProneFix.scope(ROOT, List.of("viewer", "./libs/")))
        .containsExactly("viewer", "libs");
  }

  @Test
  void onlySarifOutputsAreFindings() {
    Path sarif = Path.of("a.errorprone-fix.sarif");
    Path patch = Path.of("a.errorprone.patch");
    assertThat(ErrorProneFix.sarifs(List.of(patch, sarif))).containsExactly(sarif);
  }

  @Test
  void aPathOutsideTheWorkspaceFails() {
    assertThatThrownBy(() -> ErrorProneFix.relative(ROOT, "../other"))
        .isInstanceOf(ErrorProneFix.Exit.class)
        .hasMessageContaining("../other");
  }

  @Test
  void aMessageWithATabANewlineAndABackslashSurvivesSarif() {
    Sarif.Result result =
        new Sarif.Result(
            "MissingBraces",
            "warning",
            new Sarif.Message("a\tb\nc\\nd\\"),
            List.of(Sarif.location("a/B.java", 3, 7)));
    Sarif.Notification note = new Sarif.Notification("note", new Sarif.Message("x\ty\\n"));
    Sarif.Log log =
        Sarif.log(
            List.of(Sarif.run(null, new Sarif.Invocation(false, List.of(note)), List.of(result))));
    assertThat(Sarif.read(Sarif.write(log))).isEqualTo(log);
  }

  @Test
  void anOutputThatIsNotLocalFails() {
    Path sarif = ROOT.resolve("a.errorprone.sarif");
    assertThat(ErrorProneFix.local(sarif.toUri().toString())).isEqualTo(sarif);
    assertThatThrownBy(() -> ErrorProneFix.local("bytestream://cache/blobs/ab/12"))
        .isInstanceOf(ErrorProneFix.Exit.class)
        .hasMessageContaining("bytestream://cache/blobs/ab/12");
  }

  @Test
  void theNameOfAFileSelectsAnOutput(@TempDir Path dir) throws IOException {
    Path sarif = Files.writeString(dir.resolve("a.errorprone.sarif"), "{}");
    Path empty = Files.createFile(dir.resolve("b.errorprone.sarif"));
    assertThat(
            ErrorProneFix.outputs(
                Stream.of(
                    event("tools/build/a.jar", "bytestream://cache/blobs/cd/34"),
                    event("tools/build/a.errorprone.sarif", sarif.toUri().toString()),
                    event("tools/build/b.errorprone.sarif", empty.toUri().toString()))))
        .containsExactly(sarif);
  }

  @Test
  void aSelectedOutputInARemoteCacheFails() {
    String remote = event("tools/build/a.errorprone.sarif", "bytestream://cache/blobs/ab/12");
    assertThatThrownBy(() -> ErrorProneFix.outputs(Stream.of(remote)))
        .isInstanceOf(ErrorProneFix.Exit.class)
        .hasMessageContaining("bytestream://cache/blobs/ab/12");
  }

  /** A namedSetOfFiles event of a build event file, with one file. */
  private static String event(String name, String uri) {
    return """
    {"id":{"namedSet":{"id":"0"}},"namedSetOfFiles":{"files":[{"name":"%s","uri":"%s"}]}}\
    """
        .formatted(name, uri);
  }
}
