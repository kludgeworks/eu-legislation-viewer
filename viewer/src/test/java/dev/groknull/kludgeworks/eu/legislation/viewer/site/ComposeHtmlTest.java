// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.http.HttpServletResponse;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/** Proves Java can call a Kotlin factory and render the returned Spring MVC view. */
class ComposeHtmlTest {
  @Test
  void rendersRequestSpecificUtf8HtmlAndEscapesText() throws Exception {
    var first = render("Café <one> & \"two\"");
    var second = render("Different");

    assertThat(first.getContentType()).isEqualTo("text/html;charset=UTF-8");
    assertThat(first.getCharacterEncoding()).isEqualTo("UTF-8");
    assertThat(first.getContentAsString())
        .startsWith("<!doctype html>")
        .contains("Café &lt;one&gt; &amp; \"two\"");
    assertThat(second.getContentAsString()).contains("Different").doesNotContain("Café");
  }

  @Test
  void rendersAComponentAloneWithTheWordsOfTheViewer() {
    var words = Words.in(Locale.UK);

    assertThat(ComposeHtmlFixture.heading(words))
        .isEqualTo("<b>%s</b>!", words.text("about.heading"));
    assertThat(ComposeHtmlFixture.heading(Words.pseudo()))
        .isEqualTo("<b>%s</b>!", Words.pseudo().text("about.heading"));
  }

  private static MockHttpServletResponse render(String message) throws Exception {
    var response = new MockHttpServletResponse();
    ComposeHtmlFixture.document(message).render(null, new MockHttpServletRequest(), response);
    assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_OK);
    return response;
  }
}
