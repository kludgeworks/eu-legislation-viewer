// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.legaltext;

import static dev.groknull.kludgeworks.eu.legislation.viewer.site.HtmlParity.assertSameLegalText;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.testing.LegalTextDiagnosticsKt;
import gg.jte.ContentType;
import gg.jte.TemplateEngine;
import gg.jte.html.OwaspHtmlTemplateOutput;
import gg.jte.output.StringOutput;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

/**
 * Tests the legal text in Compose HTML ({@code LegalText}) against {@link LegalRenderer}, its jte
 * twin, on rows and on elements with their own composables. Text is compared as it is: in legal
 * text, whitespace is content.
 */
class LegalTextTest {
  private static final TemplateEngine TEMPLATES =
      TemplateEngine.createPrecompiled(ContentType.Html);
  private static final LegalRenderer HTML = new LegalRenderer(TEMPLATES);

  /** The elements of running text and blocks that a test renders with both renderers. */
  static Stream<Arguments> rowElements() {
    return Stream.of(
        Arguments.of("running text with text between elements", running()),
        Arguments.of("the structure of a text", structure()),
        Arguments.of("what the page does not show", hidden()),
        Arguments.of("a line break", lineBreak()),
        Arguments.of("attributes copied, made from a prefix, or missing", attributes()),
        Arguments.of("references", references()),
        Arguments.of("MathML", mathMl()),
        Arguments.of("rows in rows", nested()),
        Arguments.of("whitespace as the text has it", whitespace()),
        Arguments.of("a row of a table, with its tag", e("table", Map.of(), tableRow())));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("rowElements")
  void writesARowElementAsJteDoes(String name, Element element) {
    assertSameLegalText(LegalTextFixtures.legalText(element), jte(element));
  }

  @Test
  void preservesBothAttributesOnATableRow() {
    var table = e("table", Map.of(), tableRow());
    var compose = LegalTextFixtures.legalText(table);
    assertSameLegalText(compose, jte(table));
    assertThat(
            Jsoup.parseBodyFragment(compose).select("tbody > tr[data-header=true][data-cell=c1]"))
        .hasSize(1);
  }

  /** Tables and cells in their HTML context, including empty and attributed cells. */
  static Stream<Arguments> tables() {
    var note = e("footnote", Map.of("eId", "note_1", "marker", "1"), e("p", Map.of(), t("Note")));
    var spans = Map.of("colspan", "2", "rowspan", "3", "cell", "c1");
    return Stream.of(
        Arguments.of("empty table", e("table", Map.of())),
        Arguments.of(
            "empty row groups",
            e("table", Map.of(), e("rowGroup", Map.of(), e("rowGroup", Map.of())))),
        Arguments.of(
            "ordinary table with a hidden tag",
            e("table", Map.of(), e("tag", Map.of("amendingAct", "32024R0001")), tableRow())),
        Arguments.of(
            "direct rows and nested row groups share a section",
            e(
                "table",
                Map.of(),
                tableRow(),
                e(
                    "rowGroup",
                    Map.of(),
                    e("heading", Map.of(), t("Rates")),
                    e("rowGroup", Map.of(), tableRow())),
                tableRow())),
        Arguments.of(
            "caption between rows opens a new section",
            e("table", Map.of(), tableRow(), e("caption", Map.of(), t("Rates")), tableRow())),
        Arguments.of(
            "caption, rows and external footnotes",
            e(
                "table",
                Map.of(),
                e("footnotes", Map.of(), note),
                e("caption", Map.of(), t("Rates")),
                e(
                    "tr",
                    Map.of(),
                    e(
                        "td",
                        Map.of("header", "true", "colspan", "2", "rowspan", "3", "cell", "h1"),
                        e("p", Map.of(), t("Rate"))),
                    e("td", spans, t(" 1 ")),
                    e("td", Map.of("header", "false")),
                    e("td", Map.of()),
                    e("td", Map.of("header", "true"))))));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("tables")
  void writesTablesAndCellsAsJteDoes(String name, Element table) {
    var compose = LegalTextFixtures.legalText(table);
    var jte = jte(table);
    assertSameLegalText(compose, jte);
    assertThat(jte).doesNotContain("<tbody");
    assertThat(compose.contains("<tbody>")).isEqualTo(jte.contains("<tr"));
  }

  /** Row groups with and without heading rows, and with a nested group. */
  static Stream<Arguments> rowGroups() {
    var row = e("tr", Map.of(), e("td", Map.of(), t("1")));
    return Stream.of(
        Arguments.of("empty group", e("rowGroup", Map.of())),
        Arguments.of("rows without a heading", e("rowGroup", Map.of(), row)),
        Arguments.of(
            "heading children and nested rows in order",
            e(
                "rowGroup",
                Map.of("columns", "2"),
                e("num", Map.of(), t("I.")),
                e("heading", Map.of(), t("Rates")),
                row,
                e("rowGroup", Map.of(), e("subheading", Map.of(), t("Local")), row),
                e("subheading", Map.of(), t("2026")))),
        Arguments.of(
            "empty number and omitted columns", e("rowGroup", Map.of(), e("num", Map.of()))));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("rowGroups")
  void writesRowGroupsAsJteDoes(String name, Element group) {
    var compose = LegalTextFixtures.legalText(group);
    var jte = jte(group);
    assertThat(compose).isEqualTo(jte);
    assertSameLegalText("<table>" + compose + "</table>", "<table>" + jte + "</table>");
  }

  @Test
  void aFoldedRowInARowGroupStillReportsItsPortingUnit() {
    var rows = e("diff:rows", Map.of("columns", "2", "rows", "4"));
    var group = e("rowGroup", Map.of(), rows);
    assertThat(jte(group)).contains("<tr class=\"rows-fold\">");
    assertThatThrownBy(() -> LegalTextFixtures.legalText(group))
        .hasStackTraceContaining("Not ported yet: diff/rows (unit L2b)");
  }

  @Test
  void writesTheRowGroupNumberWithItsTrailingSpace() {
    var group = e("rowGroup", Map.of(), e("num", Map.of(), t("1.")));
    assertThat(LegalTextFixtures.legalChildren(group))
        .isEqualTo(jteChildren(group))
        .isEqualTo("<span class=\"num\">1.</span> ");
  }

  /** Footnotes and inline references with ordinary, comparison and missing attributes. */
  static Stream<Arguments> notes() {
    return Stream.of(
        Arguments.of(
            "plain footnote",
            e(
                "footnote",
                Map.of("eId", "note_1", "marker", "1"),
                e("p", Map.of(), t(" A note. ")))),
        Arguments.of(
            "inserted footnote",
            e("footnote", Map.of("diff", "ins", "eId", "note_2", "marker", "<&>"))),
        Arguments.of("multiple footnote diff classes", e("footnote", Map.of("diff", "ins extra"))),
        Arguments.of(
            "multiple reference diff classes", e("footnoteRef", Map.of("diff", "del extra"))),
        Arguments.of("empty footnote", e("footnote", Map.of())),
        Arguments.of(
            "plain reference in running text",
            e(
                "p",
                Map.of(),
                t("See "),
                e("footnoteRef", Map.of("href", "#note_1", "marker", "1")),
                t("."))),
        Arguments.of(
            "deleted reference",
            e("footnoteRef", Map.of("diff", "del", "href", "#note_2", "marker", "<&>"))),
        Arguments.of("empty reference", e("footnoteRef", Map.of())));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("notes")
  void writesNotesAndReferencesAsJteDoes(String name, Element note) {
    // A body's first space can be dropped by the parser. Keep it inside an element.
    assertSameLegalText(
        "<div>" + LegalTextFixtures.legalText(note) + "</div>", "<div>" + jte(note) + "</div>");
  }

  @Test
  void writesAnUnsafeFootnoteAddressEmpty() {
    var reference = e("footnoteRef", Map.of("href", "javascript:alert(1)", "marker", "1"));
    var compose = LegalTextFixtures.legalText(reference);
    assertSameLegalText(compose, jte(reference));
    assertThat(compose).isEqualTo(" <a href=\"\" class=\"footnote-ref\">(<sup>1</sup>)</a>");
    assertThat(jte(reference)).isEqualTo(" <a class=\"footnote-ref\" href=\"\">(<sup>1</sup>)</a>");
  }

  /** Plain, numbered and titled occurrences, with each heading level and the div fallback. */
  static Stream<Arguments> occurrences() {
    var num = e("num", Map.of(), t("1."));
    var heading = e("heading", Map.of(), t("Scope"));
    var subheading = e("subheading", Map.of(), t("General"));
    var paragraph = e("p", Map.of(), t(" Text  "));
    var tag = e("tag", Map.of("amendingAct", "32024R0001", "modification", "M1"));
    var ranked =
        Stream.of("0", "1", "2", "3", "4", "5", "8")
            .map(rank ->
                Arguments.of(
                    "rank " + rank,
                    e(
                        "occurrence",
                        Map.of(
                            "rank",
                            rank,
                            "kind",
                            "division",
                            "eId",
                            "div_1",
                            "depth",
                            "2",
                            "box",
                            "true"),
                        e("content", Map.of(), paragraph),
                        num,
                        heading,
                        subheading)));
    return Stream.concat(
        ranked,
        Stream.of(
            Arguments.of("empty occurrence", e("occurrence", Map.of())),
            Arguments.of(
                "untitled with attributes and tag",
                e(
                    "occurrence",
                    Map.of("kind", "division extra", "eId", "div_2", "depth", "2", "box", "true"),
                    paragraph,
                    tag)),
            Arguments.of(
                "titled with tag", e("occurrence", Map.of("rank", "1"), paragraph, tag, heading)),
            Arguments.of(
                "run-in with tag",
                e("occurrence", Map.of("numbered", "true"), heading, paragraph, tag, num)),
            Arguments.of(
                "unnumbered without a title",
                e("occurrence", Map.of("numbered", "false"), paragraph, heading)),
            Arguments.of(
                "numbered without a heading",
                e("occurrence", Map.of("numbered", "true"), num, paragraph)),
            Arguments.of(
                "unranked run-in title",
                e("occurrence", Map.of("numbered", "true"), heading, paragraph, num, subheading)),
            Arguments.of(
                "ranked run-in title without a number",
                e("occurrence", Map.of("rank", "3", "numbered", "true"), heading, paragraph)),
            Arguments.of(
                "ranked title with no title children",
                e("occurrence", Map.of("rank", "1", "numbered", "true"), paragraph))));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("occurrences")
  void writesOccurrencesAndTitlesAsJteDoes(String name, Element occurrence) {
    assertSameLegalText(LegalTextFixtures.legalText(occurrence), jte(occurrence));
  }

  @Test
  void preservesTheNewlineAfterAnOccurrenceTitle() {
    var occurrence = e("occurrence", Map.of("kind", "article", "rank", "1"));
    assertThat(LegalTextFixtures.legalText(occurrence))
        .isEqualTo(jte(occurrence))
        .isEqualTo(
            "<div class=\"occurrence occurrence-article\"><h2 class=\"title\"></h2>\n</div>");
  }

  @Test
  void writesTheRowOfAnElementInItsParent() {
    var table =
        e(
            "table",
            Map.of(),
            e("caption", Map.of(), t("Table 1")),
            e("tag", Map.of("kind", "x")),
            e("footnotes", Map.of(), e("p", Map.of(), t("Note"))));
    var figure = e("figure", Map.of(), e("caption", Map.of(), t("Figure 1")));
    var title = e("longTitle", Map.of(), e("p", Map.of(), t("Regulation (EU) 2024/1")));

    // A parser moves a caption out of a table it is not in: compare the strings
    assertThat(LegalTextFixtures.legalChildren(table))
        .isEqualTo(jteChildren(table))
        .isEqualTo(
            "<caption>Table 1</caption><aside class=\"footnotes table-footnotes\">"
                + "<p class=\"norm\">Note</p></aside>");
    assertThat(LegalTextFixtures.legalChildren(figure))
        .isEqualTo(jteChildren(figure))
        .isEqualTo("<figcaption>Figure 1</figcaption>");
    assertThat(LegalTextFixtures.legalText(title))
        .isEqualTo(jte(title))
        .isEqualTo(
            "<h1 class=\"long-title\"><span class=\"norm\">Regulation (EU) 2024/1</span></h1>");
  }

  /** Each kind of row and of attribute, on one element, whatever the table of rows has. */
  static Stream<Arguments> rowKinds() {
    var element =
        new Element(
            "any",
            Map.of("kind", "italic", "lang", "fr", "empty", ""),
            List.of(t("one "), t("two")),
            "");
    var token = new Element("any", Map.of("kind", "x"), List.of(), "x + 1");
    return Stream.of(
        Arguments.of(tag("div", Rows.Body.CHILDREN, new Rows.Fixed("class", "a b")), element),
        Arguments.of(tag("mi", Rows.Body.TEXT, new Rows.Copied("mathvariant", "kind")), token),
        Arguments.of(tag("mi", Rows.Body.TEXT), new Element("any", Map.of(), List.of(), "")),
        Arguments.of(tag("span", Rows.Body.NOTHING, new Rows.Fixed("role", "note")), element),
        Arguments.of(tag("span", Rows.Body.CHILDREN, new Rows.Copied("lang", "lang")), element),
        Arguments.of(tag("span", Rows.Body.CHILDREN, new Rows.Copied("lang", "none")), element),
        Arguments.of(tag("span", Rows.Body.CHILDREN, new Rows.Copied("title", "empty")), element),
        Arguments.of(
            tag("span", Rows.Body.CHILDREN, new Rows.Ending("class", "e-", "kind")), element),
        Arguments.of(
            tag("span", Rows.Body.CHILDREN, new Rows.Ending("class", "e-", "none")), element),
        Arguments.of(
            tag("span", Rows.Body.CHILDREN, new Rows.Ending("data-x", "e-", "kind")), element),
        Arguments.of(new Rows.Void("br"), element),
        Arguments.of(new Rows.Value("kind"), element),
        Arguments.of(new Rows.Value("none"), element),
        Arguments.of(new Rows.Hidden(), element));
  }

  @ParameterizedTest
  @MethodSource("rowKinds")
  void writesEachKindOfRowAsJteDoes(Rows.Row row, Element element) {
    var compose = LegalTextFixtures.row(row, element);
    var jte = jteRow(row, element);

    assertSameLegalText(compose, jte);
    assertThat(compose).isEqualTo(jte);
  }

  @Test
  void rejectsANonVoidTagAsAVoidRow() {
    assertThatThrownBy(() -> new Rows.Void("custom")).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void writesAVoidTagWithNoEnd() {
    assertThat(LegalTextFixtures.legalText(lineBreak()))
        .isEqualTo("<p class=\"norm\">line one<br>line two</p>");
  }

  @Test
  void escapesTextAndAttributes() {
    var text = e("p", Map.of(), t("a < b & c > d \"e\" 'f'"));
    var attribute = e("span", Map.of("xml:lang", "fr\" onclick=\"x()\" <&>"), t("g"));
    var token = new Element("m:mo", Map.of(), List.of(), "<");

    assertThat(LegalTextFixtures.legalText(text))
        .isEqualTo("<p class=\"norm\">a &lt; b &amp; c &gt; d \"e\" 'f'</p>");
    assertThat(jte(text)).isEqualTo(LegalTextFixtures.legalText(text));
    assertThat(LegalTextFixtures.legalText(attribute))
        .isEqualTo("<span lang=\"fr&quot; onclick=&quot;x()&quot; &lt;&amp;&gt;\">g</span>");
    assertThat(jte(attribute))
        .isEqualTo("<span lang=\"fr&#34; onclick=&#34;x()&#34; &lt;&amp;>\">g</span>");
    assertThat(LegalTextFixtures.legalText(token)).isEqualTo("<mo>&lt;</mo>").isEqualTo(jte(token));
    assertSameLegalText(LegalTextFixtures.legalText(text), jte(text));
    assertSameLegalText(LegalTextFixtures.legalText(attribute), jte(attribute));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "mailto:info@example.org",
        "https://example.org/a b",
        "https://eur-lex.europa.eu/search?q=a|b",
        " JavaScript:alert(1)",
        "data:text/html,x"
      })
  void preservesTheSameReferenceAddressesAsJte(String address) {
    var ref = e("ref", Map.of("kind", "uri", "href", address), t("here"));
    var footnoteRef = e("footnoteRef", Map.of("marker", "1", "href", address));
    var paragraph = e("p", Map.of(), ref, footnoteRef);
    var compose = LegalTextFixtures.legalText(paragraph);
    assertSameLegalText(compose, jte(paragraph));
    var expected = address.startsWith(" ") || address.startsWith("data:") ? "" : address;
    assertThat(Jsoup.parseBodyFragment(compose).select("a[href]").eachAttr("href"))
        .containsExactly(expected, expected);
  }

  @Test
  void anUnknownElementFailsWithItsNameAndItsParent() {
    assertThatThrownBy(() -> LegalTextFixtures.legalText(e("bogus", Map.of())))
        .hasStackTraceContaining(
            "No row and no composable for the legal-text element bogus in no parent");
    assertThatThrownBy(
            () -> LegalTextFixtures.legalText(e("p", Map.of(), t("a"), e("bogus", Map.of()))))
        .hasStackTraceContaining("No row and no composable for the legal-text element bogus in p");
  }

  @Test
  void unknownNamesDoNotGrowTheDispatchCache() {
    var before = LegalTextDiagnosticsKt.cachedDispatches();
    for (var index = 0; index < 100; index++) {
      var name = "unknown-element-" + index;
      assertThatThrownBy(() -> LegalTextFixtures.legalText(e(name, Map.of())))
          .hasStackTraceContaining("legal-text element %s in no parent", name);
    }
    assertThat(LegalTextDiagnosticsKt.cachedDispatches()).isEqualTo(before);
  }

  @Test
  void anElementThatIsNotPortedYetFailsWithItsUnit() {
    assertThatThrownBy(() -> LegalTextFixtures.legalText(e("diff:del", Map.of())))
        .hasStackTraceContaining("Not ported yet: diff/del (unit L2b)");
    // Out of a row group, a num is a row
    assertThat(LegalTextFixtures.legalText(e("num", Map.of(), t("1."))))
        .isEqualTo("<span class=\"num\">1.</span>");
  }

  @Test
  void anOverrideIsForAnOccurrenceOnly() {
    var text =
        e(
            "body",
            Map.of(),
            e("occurrence", Map.of("eId", "art_1"), e("p", Map.of(), t("kept"))),
            e("preamble", Map.of("eId", "art_1"), e("p", Map.of(), t("same"))),
            e("occurrence", Map.of("eId", "art_2"), t("different id")),
            e("occurrence", Map.of(), t("no id")));

    assertThat(LegalTextDiagnosticsKt.overridden(text, "art_1"))
        .isEqualTo(
            "<div class=\"body\">instead <p class=\"norm\">kept</p>"
                + "<section id=\"art_1\" class=\"preamble\"><p class=\"norm\">same</p></section>"
                + "<div id=\"art_2\" class=\"occurrence occurrence-\">different id</div>"
                + "<div class=\"occurrence occurrence-\">no id</div></div>");
    // The override writes the default occurrence once.
    var asIs = LegalTextDiagnosticsKt.asIs(text, "art_1");
    assertThat(asIs).isEqualTo(LegalTextFixtures.legalText(text));
    var jteOverride = HTML.instead(Map.of("art_1", (occurrence, html) -> html.asIs(occurrence)));
    var out = new StringOutput();
    jteOverride.element(text).writeTo(out);
    assertSameLegalText(asIs, out.toString());
  }

  @Test
  void asIsStillAppliesTheOverrideOfANestedOccurrence() {
    var text =
        e(
            "occurrence",
            Map.of("eId", "art_1"),
            e("occurrence", Map.of("eId", "art_1__para_1"), t("original")));
    var compose = LegalTextDiagnosticsKt.nestedOverride(text, "art_1", "art_1__para_1");
    var jteOverride =
        HTML.instead(
            Map.of(
                "art_1", (occurrence, html) -> html.asIs(occurrence),
                "art_1__para_1",
                    (occurrence, html) -> out -> out.writeContent("nested replacement")));
    var out = new StringOutput();
    jteOverride.element(text).writeTo(out);
    assertSameLegalText(compose, out.toString());
    assertThat(compose)
        .isEqualTo("<div id=\"art_1\" class=\"occurrence occurrence-\">nested replacement</div>");
  }

  @Test
  void theAmbientValuesHaveTheirDefaultsAndReachTheSubtree() {
    assertThat(LegalTextDiagnosticsKt.ambientDefaults()).isEqualTo(" deleted=false images=null");
    assertThat(LegalTextDiagnosticsKt.inDeletedSubtree(e("p", Map.of(), t("kept")), new TextId(7)))
        .isEqualTo("<p class=\"norm\">kept</p> deleted=true images=7");
  }

  @Test
  void eachElementOfTheSchemaHasADispatchEntry() throws Exception {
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
    assertThat(neither(names)).as("elements with no dispatch entry").isEmpty();
    assertThat(neither(List.of("p", "table", "list", "noSuchElement")))
        .containsExactly("noSuchElement");
  }

  @Test
  void eachTemplateOfTheLegalTextIsAnElementWithItsOwnComposable() throws IOException {
    var templates = new TreeSet<String>();
    var root = "gg/jte/generated/precompiled/legaltext/";
    for (var resource :
        new PathMatchingResourcePatternResolver()
            .getResources("classpath*:" + root + "**/Jte*Generated.class")) {
      var path = resource.getURL().toExternalForm();
      var name = path.substring(path.indexOf(root) + root.length());
      var folder = name.contains("/") ? name.substring(0, name.lastIndexOf('/') + 1) : "";
      var file = name.substring(folder.length());
      if (!folder.equals("shared/")) {
        templates.add(
            folder + file.substring("Jte".length(), file.length() - "Generated.class".length()));
      }
    }

    assertThat(templates).hasSizeGreaterThan(15);
    assertThat(new TreeSet<>(LegalTextDiagnosticsKt.ownPaths())).isEqualTo(templates);
    assertThat(LegalTextDiagnosticsKt.ported())
        .contains("legalText", "list", "number", "quote", "figure", "img", "tag");
    assertThat(LegalTextDiagnosticsKt.notPorted())
        .doesNotContainValue("L1b")
        .doesNotContainValue("L1c")
        .doesNotContainValue("L1e")
        .containsEntry("diff/del", "L2b")
        .doesNotContainKeys(
            "table",
            "td",
            "rowGroup",
            "rowGroup/num",
            "footnote",
            "footnoteRef",
            "occurrence",
            "deleted",
            "footnotes/deleted");
    assertThat(LegalTextDiagnosticsKt.dispatch("rowGroup", "num")).isEqualTo("composable");
    assertThat(LegalTextDiagnosticsKt.dispatch(null, "deleted")).isEqualTo("composable");
    assertThat(LegalTextDiagnosticsKt.dispatch("footnotes", "deleted")).isEqualTo("composable");
  }

  /**
   * Renders a large text of rows with each renderer, after a warm-up of 300 rounds, and prints the
   * medians. It measures; it does not pass or fail on time.
   */
  @Test
  void rendersALargeTextInAboutTheTimeOfJte() {
    var text = large();
    var compose = LegalTextFixtures.legalText(text);
    assertSameLegalText(compose, jte(text));

    var composeTimes = new ArrayList<Long>();
    var jteTimes = new ArrayList<Long>();
    for (var round = 0; round < 330; round++) {
      var start = System.nanoTime();
      LegalTextFixtures.legalText(text);
      var middle = System.nanoTime();
      jte(text);
      var end = System.nanoTime();
      if (round >= 300) {
        composeTimes.add(middle - start);
        jteTimes.add(end - middle);
      }
    }
    System.out.printf(
        "Legal text of %d elements: Compose %.3f ms, jte %.3f ms (median of 30); %d and %d chars%n",
        count(text), median(composeTimes), median(jteTimes), compose.length(), jte(text).length());
  }

  /** The names of {@code names} that the Compose dispatch neither writes as a row nor lists. */
  private static List<String> neither(List<String> names) {
    return names.stream()
        .filter(name -> LegalTextDiagnosticsKt.dispatch(null, name).equals("unknown"))
        .toList();
  }

  private static Element running() {
    return e(
        "p",
        Map.of(),
        t("In Article 3 "),
        e("emphasis", Map.of("kind", "italic"), t("shall")),
        t(" apply from "),
        e("date", Map.of("date", "2024-01-01"), t("1 January 2024")),
        t(", in "),
        e("span", Map.of("xml:lang", "fr"), t("français")),
        t("."));
  }

  private static Element structure() {
    return e(
        "body",
        Map.of(),
        e(
            "preface",
            Map.of(),
            e("longTitle", Map.of(), e("p", Map.of(), t("Regulation"))),
            e("docType", Map.of(), t("Regulation")),
            e("docNumber", Map.of(), t("2024/1")),
            e("docDate", Map.of("date", "2024-01-01"), t("of 1 January 2024")),
            e("docPurpose", Map.of(), t("on rail"))),
        e(
            "preamble",
            Map.of("eId", "pbl"),
            e("citations", Map.of(), e("p", Map.of(), t("Having regard"))),
            e("recitals", Map.of(), e("p", Map.of(), t("Whereas")))),
        e(
            "content",
            Map.of(),
            e("num", Map.of(), t("Article 1")),
            e("heading", Map.of(), t("Scope")),
            e("subheading", Map.of(), t("General")),
            e("intro", Map.of(), e("p", Map.of(), t("This applies"))),
            e("annotation", Map.of(), e("p", Map.of(), t("Note"))),
            e("footnotes", Map.of(), e("p", Map.of(), t("Footnote"))),
            e("formula", Map.of("name", "sum"), e("p", Map.of(), t("Sum"))),
            e("new", Map.of(), e("p", Map.of(), t("New words"))),
            e("old", Map.of(), e("p", Map.of(), t("Old words"))),
            e("tableGroup", Map.of(), e("caption", Map.of(), t("Group"))),
            e("description", Map.of(), e("p", Map.of(), t("Shows"))),
            e("diff:ins", Map.of(), e("p", Map.of(), t("Inserted")))),
        e(
            "conclusions",
            Map.of(),
            e(
                "signature",
                Map.of(),
                e("placeAndDate", Map.of(), t("Done at Brussels")),
                e(
                    "signatory",
                    Map.of(),
                    e("organization", Map.of(), t("For the Council")),
                    e("person", Map.of(), t("The President")),
                    e("role", Map.of(), t("President"))))),
        e("annexes", Map.of(), e("file", Map.of(), e("p", Map.of(), t("Annex")))));
  }

  private static Element hidden() {
    return e(
        "body",
        Map.of(),
        e("eventRef", Map.of("date", "2024-01-01")),
        e("lifecycle", Map.of()),
        e("publication", Map.of()),
        e("source", Map.of()),
        e("p", Map.of(), t("Shown")));
  }

  private static Element lineBreak() {
    return e("p", Map.of(), t("line one"), e("eol", Map.of()), t("line two"));
  }

  private static Element attributes() {
    return e(
        "body",
        Map.of(),
        e(
            "blockContainer",
            Map.of("emphasis", "bold", "xml:lang", "fr"),
            e("p", Map.of(), t("Gras"))),
        e("blockContainer", Map.of(), e("p", Map.of(), t("Plain"))),
        e("span", Map.of("xml:lang", ""), t("Empty language")),
        e("emphasis", Map.of(), t("No kind")),
        e("changed", Map.of("amendingAct", "32024R0002", "modification", "M1"), t("Changed words")),
        e("changed", Map.of(), t("Changed, no act")),
        e("quotedStructure", Map.of("eId", "qs_1"), e("p", Map.of(), t("Quoted"))),
        e("date", Map.of(), t("No date")),
        e("docDate", Map.of(), t("No document date")),
        e("preamble", Map.of(), e("p", Map.of(), t("No preamble ID"))),
        e("quotedStructure", Map.of(), t("No quotation ID")),
        e(
            "formula",
            Map.of(),
            e("math", Map.of(), e("m:math", Map.of(), token("m:mi", Map.of(), "")))));
  }

  private static Element references() {
    return e(
        "p",
        Map.of(),
        e(
            "ref",
            Map.of("kind", "uri", "href", "https://eur-lex.europa.eu/eli/reg/2024/1/oj"),
            t("Regulation (EU) 2024/1")),
        t(" and "),
        e("ref", Map.of("kind", "oj", "series", "L"), t("OJ L 1")),
        t(" and "),
        e("ref", Map.of("kind", "uri", "href", "/act/32024R0001?a=1&b=2"), t("this act")));
  }

  private static Element mathMl() {
    return e(
        "math",
        Map.of(),
        e(
            "m:math",
            Map.of("display", "block"),
            e(
                "m:mrow",
                Map.of(),
                token("m:mi", Map.of("mathvariant", "normal"), "xy"),
                token("m:mo", Map.of("fence", "true", "largeop", "false"), "("),
                e(
                    "m:mfrac",
                    Map.of(),
                    token("m:mn", Map.of(), "12"),
                    e("m:msqrt", Map.of(), token("m:mn", Map.of(), "34"))),
                e(
                    "m:msubsup",
                    Map.of(),
                    token("m:mi", Map.of(), "ab"),
                    token("m:mn", Map.of(), "10"),
                    token("m:mn", Map.of(), "20")),
                e(
                    "m:munderover",
                    Map.of("accent", "true"),
                    token("m:mo", Map.of("largeop", "true"), "∑"),
                    token("m:mi", Map.of(), "ij"),
                    token("m:mi", Map.of(), "nm")),
                e(
                    "m:mover",
                    Map.of(),
                    token("m:mi", Map.of(), "xx"),
                    token("m:mo", Map.of("accent", "true"), "^")),
                e("m:mroot", Map.of(), token("m:mn", Map.of(), "27"), token("m:mn", Map.of(), "3")),
                e("m:msub", Map.of(), token("m:mi", Map.of(), "va"), token("m:mn", Map.of(), "0")),
                e("m:msup", Map.of(), token("m:mi", Map.of(), "vb"), token("m:mn", Map.of(), "2")),
                e(
                    "m:munder",
                    Map.of(),
                    token("m:mi", Map.of(), "lim"),
                    token("m:mtext", Map.of(), "n to ∞")),
                token("m:mtext", Map.of(), " text with  spaces "))));
  }

  private static Element nested() {
    return e(
        "blockContainer",
        Map.of("emphasis", "italic"),
        e(
            "quotedStructure",
            Map.of("eId", "qs_2"),
            e(
                "p",
                Map.of(),
                e(
                    "span",
                    Map.of("xml:lang", "de"),
                    e("emphasis", Map.of("kind", "bold"), t("Wort")),
                    t(" "),
                    e("emphasis", Map.of("kind", "italic"), t("Satz"))))));
  }

  private static Element whitespace() {
    return e(
        "p",
        Map.of(),
        t("  two  spaces "),
        e("emphasis", Map.of("kind", "bold"), t(" bold ")),
        t("\n"),
        t(" no-break "),
        e("emphasis", Map.of("kind", "italic"), t("tab\there")),
        t("  "));
  }

  private static Element tableRow() {
    return e(
        "tr",
        Map.of("header", "true", "cell", "c1"),
        e("tag", Map.of("kind", "x")),
        e("td", Map.of(), e("eol", Map.of())));
  }

  /** A text of about 20,000 elements, all rows. */
  private static Element large() {
    var containers = new ArrayList<Element>();
    for (var c = 0; c < 300; c++) {
      var paragraphs = new ArrayList<Element>();
      for (var p = 0; p < 10; p++) {
        paragraphs.add(
            e(
                "p",
                Map.of(),
                t("Paragraph " + p + " of block " + c + " says that "),
                e("emphasis", Map.of("kind", "italic"), t("this")),
                t(" applies, see "),
                e(
                    "ref",
                    Map.of("kind", "uri", "href", "https://eur-lex.europa.eu/eli/reg/2024/" + p),
                    t("Regulation (EU) 2024/" + p)),
                t(".")));
      }
      containers.add(
          new Element("blockContainer", Map.of("emphasis", "bold"), List.copyOf(paragraphs), ""));
    }
    return new Element("body", Map.of(), List.copyOf(containers), "");
  }

  private static int count(Element element) {
    var count = 1;
    for (var child : element.children()) {
      count += count(child);
    }
    return count;
  }

  private static double median(List<Long> nanos) {
    var sorted = nanos.stream().sorted().toList();
    return sorted.get(sorted.size() / 2) / 1_000_000.0;
  }

  private static Rows.Row tag(String name, Rows.Body body, Rows.Attribute... attributes) {
    return new Rows.Tag(name, List.of(attributes), body);
  }

  static Element e(String name, Map<String, String> attributes, Element... children) {
    return new Element(name, new LinkedHashMap<>(attributes), List.of(children), "");
  }

  static Element t(String value) {
    return e("t", Map.of("v", value));
  }

  private static Element token(String name, Map<String, String> attributes, String text) {
    return new Element(name, attributes, List.of(), text);
  }

  private static String jte(Element element) {
    var out = new StringOutput();
    HTML.element(element).writeTo(out);
    return out.toString();
  }

  private static String jteChildren(Element element) {
    var out = new StringOutput();
    HTML.children(element).writeTo(out);
    return out.toString();
  }

  private static String jteRow(Rows.Row row, Element element) {
    var out = new StringOutput();
    JteRows.write(row, element, HTML, new OwaspHtmlTemplateOutput(out));
    return out.toString();
  }
}
