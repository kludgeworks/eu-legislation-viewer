// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.Decoder;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.Encoder;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.testing.LegalTextDiagnosticsKt;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/**
 * Renders each sample of the converter, whole and in occurrences, with and without its images
 * bound. Each renders with the strict check of HTML, and the default mode writes the same string.
 */
class SampleRenderingTest {
  private static final int SAMPLE_COUNT = 265;
  private static final String MISSING = "missing-eId";
  private static final TextId TEXT = new TextId(1);
  private static final String IMAGE_VERSION = "sample";

  @Test
  void wholeTextsRenderWithAndWithoutImages() {
    var samples = samples();
    assertAll(
        samples.stream()
            .map(path ->
                () -> {
                  var text = read(path);
                  var images = images(text);
                  assertAll(
                      path,
                      () -> assertSameInBothModes(List.of(text), null),
                      () -> assertSameInBothModes(List.of(text), images));
                }));
    System.out.printf("Rendered %d whole texts in two image modes%n", samples.size());
  }

  /**
   * Asserts that {@code elements} render in the strict mode, which the other tests check, and that
   * the default mode, which the stored texts use ({@link RenderedTexts}), writes the same string.
   */
  private static void assertSameInBothModes(List<Element> elements, @Nullable ImageBinding images) {
    var strict = LegalTextDiagnosticsKt.renderLegalText(elements, images, true);
    assertThat(LegalTextViews.html(elements, images)).isEqualTo(strict);
  }

  @Test
  void firstNestedAndRangeOfOccurrencesRenderWithAndWithoutImages() {
    var counts = new int[4];
    assertAll(
        samples().stream()
            .map(path ->
                () -> {
                  var text = read(path);
                  var images = images(text);
                  var outer = new ArrayList<String>();
                  var nested = new ArrayList<String>();
                  findIds(text, false, outer, nested);
                  var first = outer.isEmpty() ? MISSING : outer.getFirst();
                  var inside = nested.isEmpty() ? MISSING : nested.getFirst();
                  var last =
                      outer.size() > 1 ? outer.get(1) : nested.isEmpty() ? first : nested.getLast();
                  var firstOccurrence = text.occurrences(first, first);
                  var nestedOccurrence = text.occurrences(inside, inside);
                  var range = text.occurrences(first, last);
                  counts[0] += firstOccurrence.size();
                  counts[1] += nestedOccurrence.size();
                  counts[2] += range.size();
                  counts[3]++;
                  assertAll(
                      path,
                      () -> assertOccurrences("first " + first, firstOccurrence, images),
                      () -> assertOccurrences("nested " + inside, nestedOccurrence, images),
                      () -> assertOccurrences("range " + first + " to " + last, range, images));
                }));
    assertThat(counts).containsExactly(246, 168, 434, SAMPLE_COUNT);
    System.out.printf(
        "Rendered %d first, %d nested and %d range roots across %d samples in two image modes%n",
        counts[0], counts[1], counts[2], counts[3]);
  }

  @Test
  void printsWholeTextTimingsForTheThreeLargestSamples() {
    var largest =
        samples().stream()
            .map(path -> new SizedSample(path, count(read(path))))
            .sorted(Comparator.comparingInt(SizedSample::elements).reversed())
            .limit(3)
            .toList();
    for (var sample : largest) {
      var text = read(sample.path());
      var elements = List.of(text);
      var images = images(text);
      var renderers =
          List.<Supplier<String>>of(
              () -> LegalTextDiagnosticsKt.renderLegalText(elements, images, false),
              () -> LegalTextDiagnosticsKt.renderLegalText(elements, images, true));
      var times = new long[renderers.size()][30];
      for (int round = 0; round < 60; round++) {
        for (int offset = 0; offset < renderers.size(); offset++) {
          var renderer = (round + offset) % renderers.size();
          var start = System.nanoTime();
          var unused = renderers.get(renderer).get();
          if (round >= 30) {
            times[renderer][round - 30] = System.nanoTime() - start;
          }
        }
      }
      System.out.printf(
          Locale.ROOT,
          "%s | %,d elements | Compose fast %.3f ms, strict %.3f ms, %,d bytes%n",
          sample.path(),
          sample.elements(),
          medianMillis(times[0]),
          medianMillis(times[1]),
          utf8Size(renderers.get(1).get()));
    }
  }

  private static List<String> samples() {
    var paths = LegalTexts.samples().toList();
    assertThat(paths).hasSize(SAMPLE_COUNT);
    return paths;
  }

  private static Element read(String path) {
    return Decoder.element(Encoder.encode(LegalTexts.sample(path)));
  }

  private static ImageBinding images(Element text) {
    var files = new HashSet<String>();
    collectImages(text, files);
    return new ImageBinding(TEXT, Set.copyOf(files), IMAGE_VERSION);
  }

  private static void collectImages(Element element, Set<String> files) {
    var src = element.attribute("src");
    if (src != null) {
      files.add(src);
    }
    element.children().forEach(child -> collectImages(child, files));
  }

  private static void findIds(
      Element element, boolean inside, List<String> outer, List<String> nested) {
    if (element.name().equals("deleted")) {
      return;
    }
    var id = element.name().equals("occurrence") ? element.attribute("eId") : null;
    if (id != null) {
      (inside ? nested : outer).add(id);
    }
    element.children().forEach(child -> findIds(child, inside || id != null, outer, nested));
  }

  /** Asserts that the occurrences {@code elements} render, with and without their images. */
  private static void assertOccurrences(String label, List<Element> elements, ImageBinding images) {
    assertAll(
        label,
        () -> assertSameInBothModes(elements, null),
        () -> assertSameInBothModes(elements, images));
  }

  private static int count(Element element) {
    return 1 + element.children().stream().mapToInt(SampleRenderingTest::count).sum();
  }

  private static double medianMillis(long[] nanos) {
    Arrays.sort(nanos);
    return (nanos[14] + nanos[15]) / 2_000_000.0;
  }

  private static int utf8Size(String html) {
    return html.getBytes(StandardCharsets.UTF_8).length;
  }

  private record SizedSample(String path, int elements) {}
}
