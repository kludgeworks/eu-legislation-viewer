// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext;

import static dev.groknull.kludgeworks.eu.legislation.viewer.site.HtmlParity.assertSameLegalText;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.Decoder;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.Encoder;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.testing.LegalTextDiagnosticsKt;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.output.StringOutput;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Supplier;
import org.jsoup.Jsoup;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/** Compares the ordinary rendering paths on the converter corpus. */
class SampleRenderingTest {
  private static final int SAMPLE_COUNT = 265;
  private static final String MISSING = "missing-eId";
  private static final TextId TEXT = new TextId(1);
  private static final String IMAGE_VERSION = "sample";
  private static final LegalRenderer JTE =
      new LegalRenderer(TemplateEngine.createPrecompiled(ContentType.Html));

  @Test
  void wholeTextsMatchWithAndWithoutImages() {
    var samples = samples();
    assertAll(
        samples.stream()
            .map(path ->
                () -> {
                  var text = read(path);
                  var images = images(text);
                  assertAll(
                      path,
                      () -> assertParity(List.of(text), null),
                      () -> assertParity(List.of(text), images),
                      () -> assertSameInBothModes(List.of(text), null),
                      () -> assertSameInBothModes(List.of(text), images));
                }));
    System.out.printf("Compared %d whole texts in two image modes%n", samples.size());
  }

  /**
   * Asserts that the default mode, which the stored texts use ({@link RenderedTexts}), writes the
   * same string as the strict mode, which the other tests check.
   */
  private static void assertSameInBothModes(List<Element> elements, @Nullable ImageBinding images) {
    assertThat(LegalTextViews.html(elements, images))
        .isEqualTo(LegalTextDiagnosticsKt.renderLegalText(elements, images, true));
  }

  @Test
  void firstNestedAndRangeOfOccurrencesMatchWithAndWithoutImages() {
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
                      () -> assertOccurrenceParity("first " + first, firstOccurrence, images),
                      () -> assertOccurrenceParity("nested " + inside, nestedOccurrence, images),
                      () ->
                          assertOccurrenceParity("range " + first + " to " + last, range, images));
                }));
    assertThat(counts).containsExactly(246, 168, 434, SAMPLE_COUNT);
    System.out.printf(
        "Compared %d first, %d nested and %d range roots across %d samples in two image modes%n",
        counts[0], counts[1], counts[2], counts[3]);
  }

  @Test
  void renderedHrefAndSrcValuesMatchAcrossAllSamples() {
    var differences = new LinkedHashMap<AddressDifference, List<String>>();
    for (var path : samples()) {
      var text = read(path);
      var images = images(text);
      var compose =
          Jsoup.parseBodyFragment(LegalTextDiagnosticsKt.renderLegalText(List.of(text), images));
      var jte = Jsoup.parseBodyFragment(renderJte(List.of(text), images));
      for (var attribute : List.of("href", "src")) {
        var actual = compose.select("[" + attribute + "]").eachAttr(attribute);
        var expected = jte.select("[" + attribute + "]").eachAttr(attribute);
        assertThat(actual).as("%s %s count", path, attribute).hasSameSizeAs(expected);
        for (int i = 0; i < actual.size(); i++) {
          if (!actual.get(i).equals(expected.get(i))) {
            var difference = new AddressDifference(attribute, expected.get(i), actual.get(i));
            differences.computeIfAbsent(difference, ignored -> new ArrayList<>()).add(path);
          }
        }
      }
    }
    var summary =
        differences.entrySet().stream()
            .map(entry ->
                "%s (%d; e.g. %s)"
                    .formatted(
                        entry.getKey(), entry.getValue().size(), entry.getValue().getFirst()))
            .toList();
    System.out.printf("Distinct href/src differences: %d%n", summary.size());
    summary.forEach(System.out::println);
    assertThat(summary).as("JTE and Compose address policy differences").isEmpty();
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
      var jte = JTE.forText(TEXT, images.getFiles(), IMAGE_VERSION);
      var renderers =
          List.<Supplier<String>>of(
              () -> LegalTextDiagnosticsKt.renderLegalText(elements, images, false),
              () -> LegalTextDiagnosticsKt.renderLegalText(elements, images, true),
              () -> jte(elements, jte));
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
          "%s | %,d elements | Compose fast %.3f ms, strict %.3f ms, %,d bytes"
              + " | JTE %.3f ms, %,d bytes%n",
          sample.path(),
          sample.elements(),
          medianMillis(times[0]),
          medianMillis(times[1]),
          utf8Size(renderers.get(1).get()),
          medianMillis(times[2]),
          utf8Size(renderers.get(2).get()));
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

  private static void assertOccurrenceParity(
      String label, List<Element> elements, ImageBinding images) {
    assertAll(label, () -> assertParity(elements, null), () -> assertParity(elements, images));
  }

  private static void assertParity(List<Element> elements, @Nullable ImageBinding images) {
    assertSameLegalText(
        LegalTextDiagnosticsKt.renderLegalText(elements, images), renderJte(elements, images));
  }

  private static String renderJte(List<Element> elements, @Nullable ImageBinding images) {
    return jte(
        elements, images == null ? JTE : JTE.forText(TEXT, images.getFiles(), IMAGE_VERSION));
  }

  private static String jte(List<Element> elements, LegalRenderer jte) {
    var out = new StringOutput();
    elements.forEach(element -> jte.element(element).writeTo(out));
    return out.toString();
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

  private record AddressDifference(String attribute, String jte, String compose) {}

  private record SizedSample(String path, int elements) {}
}
