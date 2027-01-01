// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.legaltext;

import static org.assertj.core.api.Assertions.assertThat;

import dev.kludgeworks.eulaw.content.AttributeName;
import dev.kludgeworks.eulaw.content.Element;
import dev.kludgeworks.eulaw.content.ElementName;
import dev.kludgeworks.eulaw.content.Name;
import dev.kludgeworks.eulaw.content.model.LegalTexts;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.sf.saxon.s9api.XdmItem;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Tests the rows and the composables of the Kotlin legal text (LegalTextApi.kt) on the converter's
 * samples. Every element of legal-text has a row or a composable. None adds or loses a space in
 * running text. For example, a stray space before a comma can give "Brussels ,".
 */
class LegalTextTest {

  /**
   * The elements that hold running text. A reader reads each of them as one run, and the test
   * checks its text.
   */
  private static final Set<ElementName> RUNNING =
      Set.of(ElementName.P, ElementName.NUM, ElementName.HEADING, ElementName.SUBHEADING);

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
            .map(XdmItem::getStringValue)
            .toList();

    assertThat(names).hasSizeGreaterThan(40);
    assertThat(names)
        .allSatisfy(name ->
            assertThat(LegalTextViews.renders(Name.of(name)))
                .as("a row or a composable for %s", name)
                .isTrue());
  }

  static Stream<String> samples() {
    return LegalTexts.samples();
  }

  @ParameterizedTest
  @MethodSource("samples")
  void rendersRunningTextAsItReads(String sample) {
    var text = LegalTexts.stored(LegalTexts.sample(sample));
    assertThat(Jsoup.parse(render(text)).body().children())
        .first()
        .satisfies(article -> {
          assertThat(article.tagName()).isEqualTo("article");
          assertThat(article.attr("class")).startsWith("legal-text legal-text-");
        });

    assertThat(misread(text)).isEmpty();
  }

  /** The runs of {@code text} that the page does not show as they read. */
  private static List<String> misread(Element text) {
    var wrong = new ArrayList<String>();
    for (var run : runs(text, new ArrayList<>())) {
      var read = normalize(Jsoup.parse(render(run)).body().wholeText());
      var expected = normalize(plain(run));
      if (!read.equals(expected)) {
        wrong.add(run.name() + ": " + read + " | expected: " + expected);
      }
    }
    return wrong;
  }

  @Test
  void aKeptDeletionOfProvisionsHasTheirEIdsAndAKeptDeletionOfWordsHasNone() {
    var regulation =
        Jsoup.parse(
            render(LegalTexts.stored(LegalTexts.sample("06.02.1/02018R2019-20250623.xml"))));
    var visas =
        Jsoup.parse(
            render(LegalTexts.stored(LegalTexts.sample("06.02.1/02008R0767-20251012.xml"))));

    assertThat(regulation.select("div.deleted[data-deleted]").eachAttr("data-deleted"))
        .contains("art_2", "anx_II");
    assertThat(visas.select("div.deleted[data-deleted]").eachAttr("data-deleted"))
        .contains("art_4/pnt_1/pnt_b");
    assertThat(visas.select("div.deleted[data-deleted] div.deleted")).isEmpty();
    assertThat(visas.select("span.deleted[data-deleted]")).isEmpty();
  }

  private static String render(Element element) {
    return LegalTextApi.legalHtml(List.of(element), LegalImages.none(), false);
  }

  /**
   * The outermost runs of running text in {@code element}. There are no runs in what an amendment
   * deleted, because the Read mode shows only its tag.
   */
  private static List<Element> runs(Element element, List<Element> out) {
    if (element.name() == ElementName.DELETED) {
      return out;
    }
    if (RUNNING.contains(element.name())
        && element.children().stream().noneMatch(c -> c.name() == ElementName.CONTENT)) {
      out.add(element);
    } else {
      element.children().forEach(child -> runs(child, out));
    }
    return out;
  }

  /** What a reader reads in {@code element}. That is its text and what the page prints for it. */
  private static String plain(Element element) {
    return switch (element.name()) {
      case ElementName.T -> Objects.requireNonNull(element.attribute(AttributeName.V));
      case ElementName.NUMBER ->
          grouped(Objects.requireNonNull(element.attribute(AttributeName.V)));
      case ElementName.QUOTE ->
          element.attribute(AttributeName.START_QUOTE)
              + children(element)
              + element.attribute(AttributeName.END_QUOTE);
      case ElementName.FOOTNOTE_REF -> " (" + element.attribute(AttributeName.MARKER) + ")";
      case ElementName.EOL -> " ";
      // The page shows only the tag of a deletion, with no text.
      case ElementName.DELETED -> "";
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
