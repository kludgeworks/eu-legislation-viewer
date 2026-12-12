// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.function.BiFunction;
import java.util.stream.Stream;
import org.jsoup.Jsoup;
import org.jsoup.parser.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.mock.web.MockHttpServletRequest;
import tools.jackson.databind.json.JsonMapper;

/** The complete document of a page: its head, the site bar and the content. */
class SiteDocumentTest {

  @ParameterizedTest
  @MethodSource("pages")
  void writesTheDocumentOfAPage(
      Frame frame, boolean extraHead, BiFunction<Frame, String, String> render) {
    var title = frame.words().text("site.name") + " < & >";
    var raw = render.apply(frame, title);
    var page = Jsoup.parse(raw);

    assertThat(raw).startsWith("<!doctype html><html").doesNotContain("<!--");
    assertThat(page.title()).isEqualTo(title);
    assertThat(page.select("html").attr("lang")).isEqualTo(frame.words().language());
    assertThat(page.select("html").attr("data-theme")).isEqualTo(frame.theme().code());
    assertThat(page.select("body > nav.site-bar")).hasSize(1);
    assertThat(page.select("main > p").text()).isEqualTo("A < B & C");
    assertThat(page.select("svg.icon > circle, svg.icon > rect, svg.icon > path"))
        .noneMatch(shape -> shape.tag().is(Tag.SeenSelfClose));

    var importMaps = page.select("head script[type=importmap]");
    assertThat(importMaps).hasSize(1);
    var imports = importMaps.getFirst().data();
    assertThat(imports).isEqualTo(frame.assets().imports());
    assertThat(JsonMapper.shared().readTree(imports).isObject()).isTrue();

    assertThat(page.head().select("link[rel=stylesheet]").eachAttr("href"))
        .containsExactlyElementsOf(frame.assets().css());
    assertThat(page.head().select("script[src]").eachAttr("src"))
        .containsExactly(frame.assets().htmx(), frame.assets().theme(), frame.assets().words());
    assertThat(page.head().select("meta[name=robots]")).hasSize(extraHead ? 1 : 0);
  }

  private static Stream<Arguments> pages() {
    return Stream.of(Words.in(Words.SOURCE), Words.pseudo())
        .flatMap(words -> {
          var assets = Frame.Assets.of(new MockHttpServletRequest());
          var here = "/about";
          var dark = new Frame(Theme.DARK, here, assets, words);
          var system = new Frame(Theme.SYSTEM, here, assets, words);
          BiFunction<Frame, String, String> standard = SiteDocumentFixtures::siteDocument;
          BiFunction<Frame, String, String> withHead = SiteDocumentFixtures::withHead;
          return Stream.of(
              Arguments.argumentSet(words.language() + ", dark", dark, false, standard),
              Arguments.argumentSet(words.language() + ", system", system, false, standard),
              Arguments.argumentSet(words.language() + ", extra head", dark, true, withHead));
        });
  }
}
