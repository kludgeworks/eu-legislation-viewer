// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Objects;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

/**
 * The site bar: the name links to Find, the field of Find, and the content of a page at its end.
 */
class SiteBarTest {
  private static final Frame FRAME =
      new Frame(
          Theme.SYSTEM,
          "/about",
          Frame.Assets.of(new MockHttpServletRequest()),
          Words.in(Words.SOURCE));

  @Test
  void hasTheNameAsALinkToFindAndTheFieldOfFind() {
    var bar =
        Objects.requireNonNull(
            Jsoup.parse(SiteDocumentFixtures.page(FRAME)).selectFirst("nav.site-bar"));

    assertThat(bar.select("a.name").attr("href")).isEqualTo("/");
    assertThat(bar.select("a.name").text()).isEqualTo("Amendment viewer");
    var form = bar.select("form[role=search]");
    assertThat(form.attr("action")).isEqualTo("/");
    assertThat(form.attr("method")).isEqualTo("get");
    assertThat(form.select("input[type=search]").attr("name")).isEqualTo("q");
    assertThat(form.select("label").attr("for")).isEqualTo(form.select("input").attr("id"));
    assertThat(form.select("label").text()).isEqualTo("Find an act");
    assertThat(bar.select("theme-switch")).hasSize(1);
  }

  @Test
  void hasNoFieldOnFindAndTheContentOfThePageAtItsEnd() {
    var bar =
        Objects.requireNonNull(
            Jsoup.parse(SiteDocumentFixtures.siteBarWithEnd(FRAME)).selectFirst("nav.site-bar"));

    assertThat(bar.select("form[role=search]")).isEmpty();
    assertThat(bar.select("theme-switch")).hasSize(1);
    assertThat(Objects.requireNonNull(bar.children().last()).text())
        .isEqualTo("English · Français");
  }
}
