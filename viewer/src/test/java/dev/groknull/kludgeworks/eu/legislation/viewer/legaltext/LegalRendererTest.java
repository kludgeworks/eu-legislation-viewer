// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.Decoder;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.Encoder;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts;
import gg.jte.output.StringOutput;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Tests the rows and the composables of {@link LegalRenderer} on the converter's samples. Every
 * element of legal-text has a row or a composable. None adds or loses a space in running text. For
 * example, a stray space before a comma can give "Brussels ,".
 */
class LegalRendererTest {
  private static final LegalRenderer HTML = new LegalRenderer();

  /**
   * The elements that hold running text. A reader reads each of them as one run, and the test
   * checks its text.
   */
  private static final Set<String> RUNNING = Set.of("p", "num", "heading", "subheading");

  /** A whole number of four digits or more. */
  private static final Pattern WHOLE = Pattern.compile("[1-9][0-9]{3,}");

  /** The places between groups of three digits, counted from the right. */
  private static final Pattern THOUSANDS = Pattern.compile("\\B(?=(\\d{3})+$)");

  @Test
  void rendersEveryElementOfLegalText() throws Exception {
    var schema =
        LegalTexts.SAXON.newDocumentBuilder().build(new File(System.getProperty("legal-text.xsd")));
    var names =
        LegalTexts.SAXON
            .newXPathCompiler()
            .evaluate("distinct-values(//*[local-name() = 'element']/@name)", schema)
            .stream()
            .map(name -> name.getStringValue())
            .toList();

    assertThat(names).hasSizeGreaterThan(40);
    assertThat(names)
        .allSatisfy(name ->
            assertThat(HTML.renders(name)).as("a row or a composable for %s", name).isTrue());
  }

  static Stream<String> samples() {
    return LegalTexts.samples();
  }

  @ParameterizedTest
  @MethodSource("samples")
  void rendersRunningTextAsItReads(String sample) {
    var text = Decoder.element(Encoder.encode(LegalTexts.sample(sample)));
    assertThat(Jsoup.parse(render(text)).body().children())
        .first()
        .satisfies(article -> {
          assertThat(article.tagName()).isEqualTo("article");
          assertThat(article.attr("class")).startsWith("legal-text legal-text-");
        });

    var wrong = new ArrayList<String>();
    for (var run : runs(text, new ArrayList<>())) {
      var read = normalize(Jsoup.parse(render(run)).body().wholeText());
      var expected = normalize(plain(run));
      if (!read.equals(expected)) {
        wrong.add(run.name() + ": " + read + " | expected: " + expected);
      }
    }
    assertThat(wrong).isEmpty();
  }

  @Test
  void aKeptDeletionOfProvisionsHasTheirEIdsAndAKeptDeletionOfWordsHasNone() {
    var regulation =
        Jsoup.parse(
            render(
                Decoder.element(
                    Encoder.encode(LegalTexts.sample("06.02.1/02018R2019-20250623.xml")))));
    var visas =
        Jsoup.parse(
            render(
                Decoder.element(
                    Encoder.encode(LegalTexts.sample("06.02.1/02008R0767-20251012.xml")))));

    assertThat(regulation.select("div.deleted[data-deleted]").eachAttr("data-deleted"))
        .contains("art_2", "anx_II");
    assertThat(visas.select("div.deleted[data-deleted]").eachAttr("data-deleted"))
        .contains("art_4/pnt_1/pnt_b");
    assertThat(visas.select("div.deleted[data-deleted] div.deleted")).isEmpty();
    assertThat(visas.select("span.deleted[data-deleted]")).isEmpty();
  }

  private static String render(Element element) {
    var out = new StringOutput();
    HTML.element(element).writeTo(out);
    return out.toString();
  }

  /**
   * The outermost runs of running text in {@code element}. There are no runs in what an amendment
   * deleted, because the Read mode shows only its tag.
   */
  private static List<Element> runs(Element element, List<Element> out) {
    if (element.name().equals("deleted")) {
      return out;
    }
    if (RUNNING.contains(element.name())
        && element.children().stream().noneMatch(c -> c.name().equals("content"))) {
      out.add(element);
    } else {
      element.children().forEach(child -> runs(child, out));
    }
    return out;
  }

  /** What a reader reads in {@code element}. That is its text and what the page prints for it. */
  private static String plain(Element element) {
    return switch (element.name()) {
      case "t" -> Objects.requireNonNull(element.attribute("v"));
      case "number" -> grouped(Objects.requireNonNull(element.attribute("v")));
      case "quote" ->
          element.attribute("startQuote") + children(element) + element.attribute("endQuote");
      case "footnoteRef" -> " (" + element.attribute("marker") + ")";
      case "eol" -> " ";
      // The page shows only the tag of a deletion, with no text.
      case "deleted" -> "";
      default -> element.text() + children(element);
    };
  }

  /**
   * A number as EUR-Lex prints it. A whole number of four digits or more gets a no-break space
   * between its thousands, for example "6000" becomes "6\u00A0000". Any other number, for example
   * "250" or "1.5", stays as written.
   */
  private static String grouped(String number) {
    return WHOLE.matcher(number).matches()
        ? THOUSANDS.matcher(number).replaceAll("\u00A0")
        : number;
  }

  /** What a reader reads in the children of {@code element}, in order. */
  private static String children(Element element) {
    var out = new StringBuilder();
    element.children().forEach(child -> out.append(plain(child)));
    return out.toString();
  }

  /**
   * Whitespace as a browser shows it. Each run of HTML whitespace becomes one space, and there is
   * none at the ends.
   */
  private static String normalize(String text) {
    return text.replaceAll("[ \\t\\n\\r\\f]+", " ").strip();
  }
}
