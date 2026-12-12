// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.testing.LegalTextDiagnosticsKt;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Checks the address policy independently of markup and template escaping. */
class LegalAddressTest {
  @ParameterizedTest
  @ValueSource(
      strings = {
        "https://example.org/a",
        "HTTP://EXAMPLE.ORG",
        "https://example.org/a b",
        "https://eur-lex.europa.eu/search?q=a|b",
        "mailto:info@example.org",
        "ftp://example.org/f",
        "tel:+3222991111",
        "urn:oasis:names:tc:opendocument:xmlns:office:1.0",
        "URN:ISBN:9789279000000",
        "/acts/2015/1998",
        "#note_1",
        "../x",
        "//example.org/x",
        "",
        "1a:b",
        "./a:b"
      })
  void keepsAllowedAddressesExactly(String address) {
    assertThat(LegalTextDiagnosticsKt.address(address)).isEqualTo(address);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "a:b/c d",
        "javascript:alert(1)",
        " JavaScript:alert(1)",
        "java\tscript:alert(1)",
        "\njavascript:alert(1)",
        "\u0001javascript:alert(1)",
        "data:text/html,x",
        "DATA:x",
        "vbscript:x",
        "file:///etc/passwd",
        "blob:x"
      })
  void blanksDisallowedSchemes(String address) {
    assertThat(LegalTextDiagnosticsKt.address(address)).isEmpty();
  }
}
