// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.formex.converter;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.build.Schematron;
import java.io.StringReader;
import javax.xml.transform.stream.StreamSource;
import net.sf.saxon.s9api.Processor;
import net.sf.saxon.s9api.SaxonApiException;
import net.sf.saxon.s9api.XdmNode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * What legal-text.sch accepts and rejects. A row gives the attributes of the legal text and its
 * content; a rejected row also gives the ids of the findings, in their order.
 */
class LegalTextRulesTest {

  static final Processor SAXON = new Processor(false);
  static final LegalTextRules RULES = new LegalTextRules(SAXON);

  @ParameterizedTest(name = "{0}")
  @CsvSource(
      delimiter = '|',
      textBlock =
          """
          unique eIds and resolved footnote references | '' | <body><occurrence eId="art_1" kind="article"><p><t v="a"/><footnoteRef href="#note_1" marker="1"/></p></occurrence><occurrence eId="art_2" kind="article"/></body><footnotes><footnote eId="note_1" marker="1" kind="footnote"/></footnotes>
          a replacement that reuses the eId of a deleted placeholder | '' | <body><deleted><tag amendingAct="32026R0449" modification="deleted" tagId="O1"/><occurrence eId="art_1" kind="article"/></deleted><occurrence eId="art_1" kind="article"/></body>
          occurrences whose label the source repeats share an eId | '' | <body><occurrence eId="art_1" kind="article" ambiguous="true"/><occurrence eId="art_1" kind="article" ambiguous="true"/></body>
          a consolidated version dated as its CELEX | kind="consolidated" act="32015R1998" version="2026-03-22" | <source celex="02015R1998-20260322"/><lifecycle/><body/>
          """)
  void accepts(String name, String attributes, String content) throws SaxonApiException {
    assertThat(RULES.violations(legalText(attributes, content))).isEmpty();
  }

  @ParameterizedTest(name = "{0}")
  @CsvSource(
      delimiter = '|',
      textBlock =
          """
          unique-live-eid unique-live-eid | '' | <body><occurrence eId="art_1" kind="article"/><occurrence eId="art_1" kind="article"/></body>
          unique-live-eid unique-live-eid | '' | <body><occurrence eId="art_1" kind="article" ambiguous="true"/><occurrence eId="art_1" kind="article"/></body>
          footnote-exists | '' | <body><p><footnoteRef href="#note_9" marker="9"/></p></body>
          tag-consistent tag-consistent | '' | <body><p><changed amendingAct="32026R0449" modification="replaced" tagId="O1"><t v="a"/></changed></p><p><changed amendingAct="32019R0103" modification="replaced" tagId="O1"><t v="b"/></changed></p></body>
          version-in-celex | kind="consolidated" act="32015R1998" version="2026-01-01" | <source celex="02015R1998-20260322"/><lifecycle/><body/>
          version-of-consolidation | kind="original" act="32015R1998" version="2015-11-05" | <source celex="32015R1998"/><body/>
          levels-only | '' | <body><occurrence eId="art_1" kind="article" depth="2"/></body>
          annexes-only | '' | <body><occurrence eId="art_1" kind="article" eurlexAnchor="1"/></body>
          ref-by-kind | '' | <body><p><ref kind="uri" href="http://x" series="L"><t v="x"/></ref></p></body>
          correction-sides | '' | <body><occurrence eId="art_1" kind="article"><old/></occurrence></body>
          deletion-in-deleted | '' | <body><p><tag amendingAct="32026R0449" modification="deleted" tag="O1"/><t v="x"/></p></body>
          footnote-marker | '' | <body><p><footnoteRef href="#note_1" marker="2"/></p></body><footnotes><footnote eId="note_1" marker="1" kind="footnote"/></footnotes>
          """)
  void rejectsWhatItsKindDoesNotHold(String findings, String attributes, String content)
      throws SaxonApiException {
    assertThat(RULES.violations(legalText(attributes, content)))
        .extracting(Schematron.Finding::id)
        .containsExactly(findings.split(" "));
  }

  private static XdmNode legalText(String attributes, String content) throws SaxonApiException {
    var xml =
        "<legalText xmlns=\"https://kludgeworks.groknull.dev/ns/legal-text/1\" "
            + attributes
            + ">"
            + content
            + "</legalText>";
    return SAXON.newDocumentBuilder().build(new StreamSource(new StringReader(xml)));
  }
}
