// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Tests that a link goes to an address of the viewer or to an http address only. */
class LinkTest {
  @ParameterizedTest
  @ValueSource(
      strings = {
        "/about",
        "#what",
        "",
        "/api/docs#act",
        "/?q=2015/1998&type=act",
        "https://eur-lex.europa.eu/eli/reg/2015/1998/oj",
        "HTTP://example.org/"
      })
  void takesAnAddressOfTheViewerOrOfTheWeb(String href) {
    assertThat(Link.naming(href, "Site").href()).isEqualTo(href);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "javascript:alert(1)",
        "JavaScript:alert(1)",
        "data:text/plain,example",
        " \tDa\nTa:text/plain,example",
        "vbscript:x"
      })
  void refusesAnAddressWithADifferentScheme(String href) {
    assertThatIllegalArgumentException().isThrownBy(() -> Link.naming(href, "Site"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"https://example.org/a b", "/?q=a|b"})
  void refusesAnAddressThatIsNotAUri(String href) {
    assertThatIllegalArgumentException().isThrownBy(() -> Link.naming(href, "Site"));
  }
}
