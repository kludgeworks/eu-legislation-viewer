// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.site.Release;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.Kind;
import java.io.UnsupportedEncodingException;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** Tests the About page, which the home page's footer links to by its sections. */
@Kind.ControllerIT(AboutController.class)
@Import({ControllerTesting.class, ApiDocsTesting.class})
class AboutControllerIT {
  @Autowired MockMvcTester mvc;

  /** The contents link the sections of the API's documentation on its page. */
  @Test
  void hasTheContentsOfTheApisDocumentation() throws UnsupportedEncodingException {
    var contents = page().select("nav[aria-label=Contents]");

    assertThat(contents.select("a[href=/api/docs#act]").text()).isEqualTo("Act");
    assertThat(contents.select("a[href=/api/docs#text-failed]").text()).isEqualTo("text-failed");
  }

  private Document page() throws UnsupportedEncodingException {
    var result = mvc.get().uri("/about").exchange();
    assertThat(result).hasStatusOk();
    return Jsoup.parse(result.getResponse().getContentAsString());
  }

  /** The release, as a release build stamps it. */
  @TestConfiguration(proxyBeanMethods = false)
  static class Released {
    @Bean
    Release release() {
      return new Release("2026.11.7");
    }
  }
}
