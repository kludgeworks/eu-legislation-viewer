// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.content.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.networknt.schema.Error;
import com.networknt.schema.Schema;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.PublicText;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.PublicText.Block;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.PublicText.Figure;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.PublicText.KeptDeletion;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.PublicText.Occurrence;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.PublicText.Quotation;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.PublicText.Run;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.PublicText.Run.Op;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.PublicText.Table;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.PublicText.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.ApiSchemas;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.json.JsonMapper;

/**
 * Tests that {@link PublicTexts} gives each text in the public model: valid against its JSON
 * Schema, with every occurrence of the stored text, and with running text in its two forms.
 */
class PublicTextsTest {

  private static final String OCCURRENCE = "occurrence";
  private static final String NS = "xmlns=\"" + LegalText.NAMESPACE + "\"";
  private static final JsonMapper JSON = JsonMapper.builder().build();
  private static final Schema SCHEMA =
      ApiSchemas.schema(ApiSchemas.V1 + "text.schema.json#/$defs/legalText");

  @ParameterizedTest
  @MethodSource("dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts#samples")
  void givesEachSampleValidAgainstTheSchema(String sample) {
    var text = PublicTexts.of(LegalTexts.element(LegalTexts.sample(sample)));

    assertThat(SCHEMA.validate(JSON.valueToTree(text))).extracting(Error::toString).isEmpty();
  }

  @ParameterizedTest
  @MethodSource("dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts#samples")
  void keepsEveryOccurrenceOfEachSample(String sample) {
    var stored = LegalTexts.element(LegalTexts.sample(sample));

    var text = PublicTexts.of(stored);

    var eIds = new ArrayList<String>();
    Stream.of(text.preamble(), text.body(), text.conclusions(), text.annexes())
        .forEach(part -> occurrences(part, eIds));
    text.footnotes().forEach(footnote -> occurrences(footnote.content(), eIds));
    assertThat(eIds).containsExactlyInAnyOrderElementsOf(occurrences(stored, new ArrayList<>()));
  }

  @Test
  void givesRunningTextAsPlainTextAndAsHtml() {
    var text =
        of(
            """
            <body><p>
              <t v="On "/><date date="2026-03-22"><t v="22 March 2026"/></date><t v=", "/>
              <emphasis kind="i"><t v="all"/></emphasis><t v=" "/>
              <emphasis kind="uc"><t v="persons"/></emphasis><footnoteRef href="#note_1" marker="1"/>
              <t v=" &lt;"/><deleted amendingAct="32019R0103" modification="deleted"><t v="old"/></deleted>
              <quote startQuote="‘" endQuote="’"><t v="x"/></quote><eol/><t v="end"/>
            </p></body>
            <footnotes><footnote eId="note_1" marker="1"><p><t v="A footnote."/></p></footnote></footnotes>
            """);

    assertThat(text.body())
        .singleElement()
        .isEqualTo(
            new Text(
                "On 22 March 2026, all persons <‘x’\nend",
                "On <time datetime=\"2026-03-22\">22 March 2026</time>, <i>all</i> <span"
                    + " class=\"uc\">persons</span><sup><a href=\"#note_1\">1</a></sup> &lt;<s"
                    + " data-act=\"32019R0103\" data-modification=\"deleted\">old</s>‘x’<br>end",
                List.of()));
    assertThat(text.footnotes())
        .singleElement()
        .extracting(PublicText.Footnote::eId)
        .isEqualTo("note_1");
  }

  @Test
  void givesTheLinesOfATitleWithLineBreaks() {
    var text =
        of(
            """
            <preface><longTitle>
              <p><docType><emphasis kind="uc"><t v="Regulation"/></emphasis></docType></p>
              <p><t v="of "/><docDate date="2015-11-05"><t v="5 November 2015"/></docDate></p>
            </longTitle></preface>
            """);

    assertThat(text.title())
        .isEqualTo(
            new PublicText.Inline(
                "Regulation\nof 5 November 2015",
                "<span class=\"uc\">Regulation</span><br>of <time"
                    + " datetime=\"2015-11-05\">5 November 2015</time>"));
  }

  @Test
  void givesAGroupOfRowsAsAHeadingRowBeforeItsRows() {
    var text =
        of(
            """
            <body><table>
              <rowGroup columns="2"><num><t v="A."/></num><heading><t v="Fees"/></heading>
                <tr><td><p><t v="1"/></p></td><td colspan="1"><p><t v="2"/></p></td></tr>
              </rowGroup>
            </table></body>
            """);

    var table = (Table) text.body().getFirst();
    assertThat(table.rows()).hasSize(2);
    assertThat(table.rows().getFirst().header()).isTrue();
    assertThat(table.rows().getFirst().cells())
        .singleElement()
        .satisfies(cell -> {
          assertThat(cell.colspan()).isEqualTo(2);
          assertThat(cell.content()).containsExactly(new Text("A. Fees", "A. Fees", List.of()));
        });
    assertThat(table.rows().get(1).cells()).allSatisfy(cell -> assertThat(cell.colspan()).isNull());
  }

  @Test
  void givesAnOccurrenceWithTheFootnotesThatItRefersTo() {
    var stored =
        LegalTexts.element(
            LegalTexts.parse(
                """
                <legalText %s><body>
                  <occurrence eId="art_1" kind="article"><num><t v="Article 1"/></num>
                    <p><t v="See"/><footnoteRef href="#note_2" marker="2"/></p></occurrence>
                  <occurrence eId="art_2" kind="article"><p><t v="Other"/></p></occurrence>
                </body><footnotes>
                  <footnote eId="note_1" marker="1"><p><t v="One."/></p></footnote>
                  <footnote eId="note_2" marker="2"><p><t v="Two."/></p></footnote>
                </footnotes></legalText>
                """
                    .formatted(NS)));

    var extract = PublicTexts.occurrenceWithFootnotes(stored, "art_1").orElseThrow();

    assertThat(extract.occurrence().num()).isEqualTo("Article 1");
    assertThat(extract.footnotes()).extracting(PublicText.Footnote::eId).containsExactly("note_2");
    assertThat(PublicTexts.occurrenceWithFootnotes(stored, "art_9")).isEmpty();
  }

  /**
   * As in 02005R0635-20150227: 2015/183 deleted the text that refers to footnote 1, and the
   * consolidated version keeps it.
   */
  @Test
  void givesTheActsThatDeletedAFootnoteOfDeletedText() {
    var stored =
        LegalTexts.element(
            LegalTexts.parse(
                """
                <legalText %s><body>
                  <occurrence eId="art_1" kind="article"><num><t v="Article 1"/></num>
                    <p><t v="In force"/><footnoteRef href="#note_1" marker="1"/></p>
                    <deleted><tag amendingAct="32015R0183" modification="deleted"/>
                      <p><t v="Deleted"/><footnoteRef href="#note_2" marker="2"/></p></deleted>
                  </occurrence>
                </body><footnotes>
                  <footnote eId="note_1" marker="1"><p><t v="In force."/></p></footnote>
                  <deleted><tag amendingAct="32015R0183" modification="deleted"/>
                    <footnote eId="note_2" marker="2"><p><t v="Deleted."/></p></footnote>
                  </deleted>
                </footnotes></legalText>
                """
                    .formatted(NS)));
    var deletedBy = List.of(new PublicText.Tag("32015R0183", "deleted"));

    assertThat(PublicTexts.of(stored).footnotes())
        .extracting(PublicText.Footnote::eId, PublicText.Footnote::deletedBy)
        .containsExactly(tuple("note_1", List.of()), tuple("note_2", deletedBy));
    assertThat(PublicTexts.occurrenceWithFootnotes(stored, "art_1").orElseThrow().footnotes())
        .extracting(PublicText.Footnote::eId, PublicText.Footnote::deletedBy)
        .containsExactly(tuple("note_1", List.of()), tuple("note_2", deletedBy));
  }

  @Test
  void marksWhatAComparisonChangedAndGivesTheTextAfterIt() {
    var occurrence =
        PublicTexts.occurrence(
            element(
                "occurrence",
                Map.of("eId", "art_1", "kind", "article"),
                element(
                    "p",
                    Map.of(),
                    t("Fees of "),
                    element("diff:del", Map.of(), t("EUR 10")),
                    element("diff:ins", Map.of(), t("EUR 12")))));

    assertThat(occurrence.content())
        .containsExactly(
            new Text("Fees of EUR 12", "Fees of <del>EUR 10</del><ins>EUR 12</ins>", List.of()));
  }

  @Test
  void givesTheWordingOfAComparisonBeforeAndAfterAndItsRuns() {
    var edited =
        PublicTexts.edited(
            element(
                "occurrence",
                Map.of("eId", "art_1", "kind", "article"),
                element("num", Map.of(), t("Article 1")),
                element(
                    "p",
                    Map.of(),
                    t("Fees of "),
                    element("diff:del", Map.of(), t("EUR 10")),
                    element("diff:ins", Map.of(), t("EUR 12")),
                    element("footnoteRef", Map.of("href", "#note_1", "marker", "1"))),
                element(
                    "occurrence",
                    Map.of("eId", "art_1/pnt_a", "kind", "point"),
                    element("num", Map.of(), t("(a)")),
                    element("p", Map.of(), element("diff:ins", Map.of(), t("new point"))))));

    assertThat(edited.before()).isEqualTo("Fees of EUR 10\n(a)");
    assertThat(edited.after()).isEqualTo("Fees of EUR 12\n(a) new point");
    assertThat(edited.runs())
        .containsExactly(
            new Run(Op.EQUAL, "Fees of "),
            new Run(Op.DELETE, "EUR 10"),
            new Run(Op.INSERT, "EUR 12"),
            new Run(Op.EQUAL, "\n(a) "),
            new Run(Op.INSERT, "new point"));
  }

  private static Element element(String name, Map<String, String> attributes, Element... children) {
    return new Element(name, attributes, List.of(children), "");
  }

  private static Element t(String text) {
    return element("t", Map.of("v", text));
  }

  private static PublicText of(String parts) {
    return PublicTexts.of(
        LegalTexts.element(LegalTexts.parse("<legalText %s>%s</legalText>".formatted(NS, parts))));
  }

  /** Adds the eIds of the occurrences in the blocks, wherever they are. */
  private static void occurrences(List<Block> blocks, List<String> eIds) {
    for (var block : blocks) {
      switch (block) {
        case Occurrence occurrence -> {
          eIds.add(occurrence.eId());
          occurrences(occurrence.content(), eIds);
        }
        case Table table -> {
          occurrences(table.caption(), eIds);
          table
              .rows()
              .forEach(row -> row.cells().forEach(cell -> occurrences(cell.content(), eIds)));
          table.footnotes().forEach(footnote -> occurrences(footnote.content(), eIds));
        }
        case Figure figure -> {
          occurrences(figure.caption(), eIds);
          occurrences(figure.description(), eIds);
        }
        case Quotation quotation -> occurrences(quotation.content(), eIds);
        case KeptDeletion deleted -> occurrences(deleted.content(), eIds);
        case Text _ -> {
          // Running text holds no occurrences
        }
      }
    }
  }

  /** Adds the eIds of the occurrences of a stored text, wherever they are. */
  private static List<String> occurrences(Element element, List<String> eIds) {
    if (OCCURRENCE.equals(element.name())) {
      eIds.add(Objects.requireNonNull(element.attribute("eId")));
    }
    element.children().forEach(child -> occurrences(child, eIds));
    return eIds;
  }
}
