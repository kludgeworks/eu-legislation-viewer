// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.Decoder;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.Encoder;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts;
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
 * Tests the running text of the legal text on the converter's samples: no row and no composable
 * adds or loses a space in it. For example, a line break at the end of a title can give "Brussels
 * ,".
 */
class RunningTextTest {
  private static final Pattern WHOLE = Pattern.compile("[1-9][0-9]{3,}");

  /**
   * The elements that hold running text. A reader reads each of them as one run, and the test
   * checks its text.
   */
  private static final Set<String> RUNNING = Set.of("p", "num", "heading", "subheading");

  static Stream<String> samples() {
    return LegalTexts.samples();
  }

  @ParameterizedTest
  @MethodSource("samples")
  void rendersRunningTextAsItReads(String sample) {
    var text = Decoder.element(Encoder.encode(LegalTexts.sample(sample)));
    var article = Jsoup.parseBodyFragment(render(text)).body().child(0);
    assertThat(article.tagName()).isEqualTo("article");
    assertThat(article.classNames()).contains("legal-text");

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
    return LegalTextFixtures.legalText(element);
  }

  /**
   * Returns a number as EUR-Lex prints it: a whole number of four digits or more with a no-break
   * space between its thousands, any other number as written.
   */
  private static String thousands(String number) {
    if (!WHOLE.matcher(number).matches()) {
      return number;
    }
    var out = new StringBuilder(number);
    for (var at = number.length() - 3; at > 0; at -= 3) {
      out.insert(at, '\u00A0');
    }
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
      case "number" -> thousands(Objects.requireNonNull(element.attribute("v")));
      case "quote" ->
          element.attribute("startQuote") + children(element) + element.attribute("endQuote");
      case "footnoteRef" -> " (" + element.attribute("marker") + ")";
      case "eol" -> " ";
      // The page shows only the tag of a deletion, with no text.
      case "deleted" -> "";
      default -> element.text() + children(element);
    };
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
