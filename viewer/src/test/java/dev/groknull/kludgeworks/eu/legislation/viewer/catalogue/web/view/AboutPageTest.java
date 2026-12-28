// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.HandbookComponents;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.util.List;
import java.util.Locale;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;

/** Tests the About page and its contents, in English. The release and API sections are made up. */
class AboutPageTest {
  private static final Words WORDS = Words.in(Locale.UK);
  private static final AboutPage ABOUT =
      AboutPage.of(
          "2026.11.7",
          List.of(new ApiResourceView("act", "Act")),
          List.of(new ApiTermView("text-failed")));

  @Test
  void saysWhatThisIsWhatItKeepsAndWhichBuild() {
    var page = Jsoup.parse(HandbookComponents.aboutPage(WORDS, ABOUT));

    assertThat(page.select("section").eachAttr("id")).containsExactly("what", "privacy", "build");
    assertThat(page.select("#privacy dt").eachText()).containsExactly("theme", "search");
    assertThat(page.select("#build .mono").text()).isEqualTo("2026.11.7");
  }

  @Test
  void hasTheContentsOfTheApisDocumentation() {
    var contents = Jsoup.parse(HandbookComponents.handbookContents(WORDS, ABOUT.contents()));

    assertThat(contents.select("a[href^=#]").eachAttr("href"))
        .containsExactly("#what", "#privacy", "#build");
    assertThat(contents.select("a[href=/api/docs#act]").text()).isEqualTo("Act");
    assertThat(contents.select("a[href=/api/docs#text-failed]").text()).isEqualTo("text-failed");
  }
}
