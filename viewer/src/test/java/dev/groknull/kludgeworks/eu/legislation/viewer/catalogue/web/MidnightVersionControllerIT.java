// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Acts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.OneActCellar;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Texts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.BrusselsToday;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.HistoryService;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.LawService;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.ReadService;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Content;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.Kind;
import java.io.UnsupportedEncodingException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * Tests the page of a version when midnight in Brussels passes while the page is made. The act is
 * the act of {@link OneActCellar}, prepared, with its consolidation of 15 March 2021. The page
 * takes today one time, so its words and the labels of its versions agree on the day.
 */
@Kind.ControllerIT(VersionController.class)
@Import({
  ControllerTesting.class,
  HistoryService.class,
  LawService.class,
  ReadService.class,
  MidnightVersionControllerIT.AtMidnight.class
})
class MidnightVersionControllerIT {

  @Autowired MockMvcTester mvc;
  @MockitoBean Acts acts;
  @MockitoBean Texts texts;
  @MockitoBean Content content;

  @BeforeEach
  void act() {
    when(acts.find(OneActCellar.ELI)).thenReturn(Optional.of(OneActCellar.ACT));
    when(texts.prepare(any(), any())).thenAnswer(asked -> settled(asked.getArgument(1)));
    when(texts.tags(any())).thenReturn(Map.of());
  }

  @Test
  void labelsTheVersionsByTheDayThatThePageTook() throws UnsupportedEncodingException {
    var result =
        mvc.get()
            .uri("/eli/reg_impl/2015/1998/2021-03-15/eng")
            .accept(MediaType.TEXT_HTML)
            .exchange();
    assertThat(result).hasStatusOk();
    var card =
        Jsoup.parse(result.getResponse().getContentAsString()).select(".reading-card").text();

    assertThat(card).contains("next text").doesNotContain("current text");
  }

  /** The act of {@link OneActCellar} in {@code language}, settled, with no text built. */
  private static Preparation settled(Language language) {
    var preparing = ControllerTesting.preparing(language);
    return new Preparation(
        preparing.act(),
        language,
        preparing.started(),
        Instant.parse("2026-11-06T09:00:00Z"),
        preparing.texts(),
        preparing.entries(),
        0);
  }

  /**
   * A clock that shows one second before midnight in Brussels on 14 March 2021 the first time, and
   * one second after midnight each later time.
   */
  @TestConfiguration(proxyBeanMethods = false)
  @Import(BrusselsToday.class)
  static class AtMidnight {
    @Bean
    Clock atMidnight() {
      return new Clock() {
        private final AtomicInteger read = new AtomicInteger();

        @Override
        public Instant instant() {
          return read.getAndIncrement() == 0
              ? Instant.parse("2021-03-14T22:59:59Z")
              : Instant.parse("2021-03-14T23:00:01Z");
        }

        @Override
        public ZoneId getZone() {
          return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
          throw new UnsupportedOperationException();
        }
      };
    }
  }
}
