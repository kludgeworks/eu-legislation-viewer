// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.experimental.compose.servlet.ComposeHtml;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Tests that a handler can return a Kotlin view as the body of a {@link ResponseEntity}, with the
 * MVC configuration of the app ({@link ComposeHtmlResponses}): as HTML in UTF-8, as HTML when the
 * request accepts any type, and not rendered when the browser has it already; and as the data of a
 * server-sent event.
 */
@WebMvcTest(ComposeHtmlResponseTests.Fragments.class)
@Import(ComposeHtmlResponseTests.Fragments.class)
class ComposeHtmlResponseTests {
  private static final Words WORDS = Words.in(Locale.UK);
  private static final String ETAG = "W/\"2026.12.1-7\"";
  private static final AtomicInteger RENDERS = new AtomicInteger();

  @Autowired MockMvcTester mvc;

  @Test
  void writesTheFragmentAsHtmlInUtf8WithTheTextEscaped() {
    var result = mvc.get().uri("/fragment").exchange();

    assertThat(result)
        .hasStatusOk()
        .hasContentType("text/html;charset=UTF-8")
        .hasBodyTextEqualTo(
            "<h1>%s</h1><p>Café &lt;one&gt; &amp; two</p>".formatted(WORDS.text("about.heading")));
  }

  @Test
  void writesHtmlNotJsonWhenTheRequestAcceptsAnyType() {
    var result = mvc.get().uri("/any").accept(MediaType.ALL).exchange();

    assertThat(result)
        .hasStatusOk()
        .hasContentType("text/html;charset=UTF-8")
        .hasBodyTextEqualTo("<h1>%s</h1><p>Any</p>".formatted(WORDS.text("about.heading")));
  }

  @Test
  void answersABrowserThatHasTheFragmentWithoutRenderingIt() {
    RENDERS.set(0);

    var first = mvc.get().uri("/counted").exchange();
    assertThat(first).hasStatusOk().hasBodyTextEqualTo("<p>Counted</p>");
    assertThat(first)
        .headers()
        .hasValue(HttpHeaders.ETAG, ETAG)
        .hasValue(HttpHeaders.CACHE_CONTROL, "no-cache");
    assertThat(RENDERS).hasValue(1);

    var second = mvc.get().uri("/counted").header(HttpHeaders.IF_NONE_MATCH, ETAG).exchange();
    assertThat(second).hasStatus(HttpStatus.NOT_MODIFIED).hasBodyTextEqualTo("");
    assertThat(second).headers().hasValue(HttpHeaders.ETAG, ETAG);
    assertThat(RENDERS).hasValue(1);
  }

  /**
   * The HTML is the data of the event as it is, one data line for each line of the HTML: a newline
   * in a text starts a new data line, and the browser joins the lines again with a newline.
   */
  @Test
  void sendsTheFragmentAsTheDataOfAnEvent() throws UnsupportedEncodingException {
    var result = mvc.get().uri("/events").accept(MediaType.TEXT_EVENT_STREAM).exchange();

    assertThat(result).hasStatusOk().hasContentType("text/event-stream");
    // An event stream is UTF-8 and its type has no charset, so the test reads the bytes as UTF-8
    assertThat(result.getResponse().getContentAsString(StandardCharsets.UTF_8))
        .isEqualTo(
            """
            event:fragment
            data: <h1>%s</h1><p>Café &lt;one&gt; &amp; "two"
            data: next</p>

            """
                .formatted(WORDS.text("about.heading")));
  }

  /**
   * Handlers that return fragments, as the controllers of the modules will. A class in a test is
   * not scanned, so the test imports it.
   */
  @RestController
  static class Fragments {
    @GetMapping("/fragment")
    ResponseEntity<ComposeHtml> fragment() {
      return ResponseEntity.ok()
          .contentType(Requests.HTML)
          .body(ComposeHtmlResponseFixtures.headed(WORDS, "Café <one> & two"));
    }

    /**
     * Sends the HTML as a string, as the app sends a template. Not {@code data(html)}: the
     * converter writes the HTML as it is, so a newline in it starts a line with no {@code data:},
     * and the browser loses that line.
     */
    @GetMapping("/events")
    SseEmitter events() throws IOException {
      var emitter = new SseEmitter();
      var html = ComposeHtmlResponseFixtures.headed(WORDS, "Café <one> & \"two\"\nnext");
      emitter.send(SseEmitter.event().name("fragment").data(html.render()));
      emitter.complete();
      return emitter;
    }

    @GetMapping("/any")
    ResponseEntity<ComposeHtml> any() {
      return ResponseEntity.ok(ComposeHtmlResponseFixtures.headed(WORDS, "Any"));
    }

    @GetMapping("/counted")
    @Nullable ResponseEntity<ComposeHtml> counted(
        HttpServletRequest request, HttpServletResponse response) {
      if (Release.notModified(request, response, Release.REVALIDATED, ETAG)) {
        return null;
      }
      return ResponseEntity.ok()
          .contentType(Requests.HTML)
          .body(ComposeHtmlResponseFixtures.counted(WORDS, RENDERS));
    }
  }
}
