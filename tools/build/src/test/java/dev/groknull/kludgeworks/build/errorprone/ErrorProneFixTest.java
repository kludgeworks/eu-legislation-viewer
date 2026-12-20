// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.build.errorprone;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;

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
  void aPathOutsideTheWorkspaceFails() {
    assertThatThrownBy(() -> ErrorProneFix.relative(ROOT, "../other"))
        .isInstanceOf(ErrorProneFix.Exit.class)
        .hasMessageContaining("../other");
  }

  @Test
  void anEscapedBackslashStaysBeforeNOrT() {
    assertThat(ErrorProneFix.unescape("a\\\\nb\\\\tc")).isEqualTo("a\\nb\\tc");
    assertThat(ErrorProneFix.unescape("a\\nb\\tc\\\\")).isEqualTo("a\nb\tc\\");
  }

  @Test
  void anOutputThatIsNotLocalFails() {
    Path tsv = ROOT.resolve("a.errorprone.tsv");
    assertThat(ErrorProneFix.local(tsv.toUri().toString())).isEqualTo(tsv);
    assertThatThrownBy(() -> ErrorProneFix.local("bytestream://cache/blobs/ab/12"))
        .isInstanceOf(ErrorProneFix.Exit.class)
        .hasMessageContaining("bytestream://cache/blobs/ab/12");
  }
}
