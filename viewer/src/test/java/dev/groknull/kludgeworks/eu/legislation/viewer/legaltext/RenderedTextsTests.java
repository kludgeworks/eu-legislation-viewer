// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Content;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.image.Images;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Release;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.RedisStringCommands;
import org.springframework.data.redis.connection.SetCondition;

class RenderedTextsTests {
  private static final TextId TEXT = new TextId(42);
  private static final TextId MISSING = new TextId(43);
  private static final String WHOLE_KEY = "html:test-release:42";
  private static final String RANGE_KEY = "html:test-release:42:art_9:art_1";
  private static final String EMPTY_KEY = "html:test-release:42:missing:art_1";

  private final Content content = mock();
  private final Map<String, String> cached = new HashMap<>();

  @Test
  void aMissingTextReturnsNoneAndIsNotCached() {
    try (var context = context()) {
      var texts = context.getBean(RenderedTexts.class);
      assertThat(texts.whole(MISSING)).isEmpty();
      assertThat(texts.occurrences(MISSING, "art_9", "art_1")).isEmpty();
      assertThat(cached).isEmpty();
    }
  }

  @Test
  void aMissingFirstOccurrenceReturnsAndCachesEmptyHtml() {
    try (var context = context()) {
      var texts = context.getBean(RenderedTexts.class);
      assertThat(texts.occurrences(TEXT, "missing", "art_1")).contains("");
      assertThat(cached).containsExactlyEntriesOf(Map.of(EMPTY_KEY, ""));
      assertThat(texts.occurrences(TEXT, "missing", "art_1")).contains("");
      verify(content).read(TEXT);
    }
  }

  @Test
  void aRangeUsesDocumentOrderAndTheWholeTextAndRangeHaveSeparateCacheKeys() {
    try (var context = context()) {
      var texts = context.getBean(RenderedTexts.class);
      var whole = texts.whole(TEXT).orElseThrow();
      var range = texts.occurrences(TEXT, "art_9", "art_1").orElseThrow();

      var parsed = Jsoup.parseBodyFragment(range);
      assertThat(parsed.select(".occurrence").eachAttr("id")).containsExactly("art_9", "art_1");
      assertThat(Jsoup.parseBodyFragment(whole).select(".occurrence").eachAttr("id"))
          .containsExactly("art_9", "art_1", "art_2");
      var preview = "/images/42/figure%20one.png?v=version";
      assertThat(parsed.select("img[src]").eachAttr("src")).containsExactly(preview);
      assertThat(Jsoup.parseBodyFragment(whole).select("img[src]").eachAttr("src"))
          .containsExactly(preview);

      assertThat(cached)
          .containsExactlyInAnyOrderEntriesOf(Map.of(WHOLE_KEY, whole, RANGE_KEY, range));
      assertThat(texts.whole(TEXT)).contains(whole);
      assertThat(texts.occurrences(TEXT, "art_9", "art_1")).contains(range);
      verify(content, times(2)).read(TEXT);
    }
  }

  private AnnotationConfigApplicationContext context() {
    var image = new Element("img", Map.of("src", "figure one.png"), List.of(), "");
    var body =
        new Element(
            "body",
            Map.of(),
            List.of(occurrence("art_9", image), occurrence("art_1"), occurrence("art_2")),
            "");
    when(content.read(TEXT))
        .thenReturn(Optional.of(new Element("legalText", Map.of(), List.of(body), "")));
    Images images = mock();
    when(images.sourceUris(TEXT))
        .thenReturn(Map.of("figure one.png", URI.create("https://example.test/one")));
    when(images.version()).thenReturn("version");

    var context = new AnnotationConfigApplicationContext();
    context.register(Caching.class, ImageBindings.class, RenderedTexts.class);
    context.registerBean(Content.class, () -> content);
    context.registerBean(Images.class, () -> images);
    context.registerBean(RedisCacheManager.class, this::cacheManager);
    context.refresh();
    return context;
  }

  private RedisCacheManager cacheManager() {
    RedisStringCommands commands = mock();
    when(commands.get(any()))
        .thenAnswer(call -> {
          var value = cached.get(utf8(call.getArgument(0)));
          return value == null ? null : value.getBytes(StandardCharsets.UTF_8);
        });
    when(commands.set(any(), any(), any(SetCondition.class), any()))
        .thenAnswer(call -> {
          cached.put(utf8(call.getArgument(0)), utf8(call.getArgument(1)));
          return true;
        });
    RedisConnection connection = mock();
    when(connection.stringCommands()).thenReturn(commands);
    RedisConnectionFactory factory = mock();
    when(factory.getConnection()).thenReturn(connection);
    return new HtmlCacheConfiguration()
        .htmlCacheManager(
            factory,
            new Release("test-release"),
            new HtmlCacheConfiguration.HtmlCacheProperties(Duration.ofMinutes(1)));
  }

  private static Element occurrence(String id, Element... children) {
    return new Element("occurrence", Map.of("eId", id, "kind", "article"), List.of(children), "");
  }

  private static String utf8(byte[] bytes) {
    return new String(bytes, StandardCharsets.UTF_8);
  }

  @EnableCaching
  static class Caching {}
}
