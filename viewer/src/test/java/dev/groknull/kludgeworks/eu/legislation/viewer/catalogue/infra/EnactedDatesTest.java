// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate.Provision;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.WhenAnActApplies.EnactedDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.cellar.CellarException;
import dev.groknull.kludgeworks.eu.legislation.viewer.cellar.FormexManifestation;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.web.client.ResourceAccessException;

/**
 * Tests how {@link EnactedDates} parses English Formex articles and classifies EU date formulas.
 */
class EnactedDatesTest {
  private static final ActIdentifier ACT = new ActIdentifier("32020R0910");
  private static final URI DOC_URI = URI.create("http://example.org/doc.xml");
  private static final URI MAIN_URI = URI.create("http://example.org/main.xml");

  @Test
  void findsMainXmlFileFromDocDescriptor() {
    var docXml =
        """
        <?xml version="1.0" encoding="utf-8"?>
        <DOC><FMX><DOC.MAIN.PUB><REF.PHYS FILE="L_2020208EN.01004301.xml" TYPE="DOC.XML"/></DOC.MAIN.PUB></FMX></DOC>
        """;
    assertThat(
            EnactedDates.parseMainXmlRef(
                ACT, new ByteArrayInputStream(docXml.getBytes(StandardCharsets.UTF_8))))
        .hasValue("L_2020208EN.01004301.xml");
  }

  /** Each case: the article, its text, the kind of the date, the provision cited and the answer. */
  static Stream<Arguments> formulas() {
    return Stream.of(
        arguments(
            "day of publication",
            "4",
            "This Regulation shall enter into force on the day of its publication in the"
                + " <HT TYPE=\"ITALIC\">Official Journal of the European Union</HT>.",
            Kind.ENTRY_INTO_FORCE,
            "4",
            new EnactedDate.OnPublication(0)),
        arguments(
            "day following publication",
            "5",
            "This Regulation shall enter into force the day following that of its publication in"
                + " the Official Journal of the European Union.",
            Kind.ENTRY_INTO_FORCE,
            "5",
            new EnactedDate.OnPublication(1)),
        arguments(
            "nth day following publication",
            "6",
            "This Regulation shall enter into force on the twentieth day following that of its"
                + " publication in the Official Journal of the European Union.",
            Kind.ENTRY_INTO_FORCE,
            "6",
            new EnactedDate.OnPublication(20)),
        arguments(
            "fixed date in a paragraph",
            "6",
            "<PARAG IDENTIFIER=\"006.002\"><NO.PARAG>2.</NO.PARAG><ALINEA>It shall apply from"
                + " <DATE ISO=\"20210401\">1 April 2021</DATE>.</ALINEA></PARAG>",
            Kind.APPLICATION,
            "6(2)",
            new EnactedDate.Fixed(LocalDate.of(2021, 4, 1))),
        arguments(
            "retroactive date",
            "2",
            "This Regulation shall enter into force with retroactive effect as from"
                + " <DATE ISO=\"20170218\">18 February 2017</DATE>.",
            Kind.ENTRY_INTO_FORCE,
            "2",
            new EnactedDate.Fixed(LocalDate.of(2017, 2, 18))),
        arguments(
            "publication and a date in one sentence",
            "2",
            "This Regulation shall enter into force on <DATE ISO=\"20210401\">1 April 2021</DATE>"
                + " following publication.",
            Kind.ENTRY_INTO_FORCE,
            "2",
            new EnactedDate.Unknown()),
        arguments(
            "a date of another event",
            "2",
            "This Regulation shall enter into force on the date of entry into force of the"
                + " Agreement signed on <DATE ISO=\"20190505\">5 May 2019</DATE>.",
            Kind.ENTRY_INTO_FORCE,
            "2",
            new EnactedDate.Unknown()),
        arguments(
            "present tense of applies",
            "6",
            "This Regulation applies from the day following that of its publication in the Official"
                + " Journal of the European Union.",
            Kind.APPLICATION,
            "6",
            new EnactedDate.OnPublication(1)));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("formulas")
  void classifiesTheFormulaOfADate(
      String formula, String number, String body, Kind kind, String cited, EnactedDate expected) {
    assertThat(classify(enactingArticle(number, body), kind, List.of(article(cited))))
        .isEqualTo(expected);
  }

  @Test
  void ignoresQuotedArticlesInsideAmendingActQuotations() {
    var xml =
        """
        <?xml version="1.0" encoding="utf-8"?>
        <ACT>
          <ENACTING.TERMS>
            <ARTICLE IDENTIFIER="001">
              <TI.ART>Article 1</TI.ART>
              <ALINEA>Article 5 of Regulation (EU) 2015/1998 is replaced by the following:
                <QUOT.S>
                  <ARTICLE IDENTIFIER="005">
                    <TI.ART>Article 5</TI.ART>
                    <ALINEA>It shall enter into force on <DATE ISO="20250101">1 January 2025</DATE>.</ALINEA>
                  </ARTICLE>
                </QUOT.S>
              </ALINEA>
            </ARTICLE>
            <ARTICLE IDENTIFIER="002">
              <TI.ART>Article 2</TI.ART>
              <ALINEA>This Regulation shall enter into force on the day following that of its publication in the Official Journal of the European Union.</ALINEA>
            </ARTICLE>
          </ENACTING.TERMS>
        </ACT>
        """;
    var articles =
        EnactedDates.parseArticles(
            ACT, new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));

    assertThat(
            EnactedDates.classifyArticles(
                articles, Kind.ENTRY_INTO_FORCE, List.of(article("1")), false))
        .isEqualTo(new EnactedDate.Unknown());
    assertThat(EnactedDates.classifyArticles(articles, Kind.ENTRY_INTO_FORCE, List.of(), false))
        .isEqualTo(new EnactedDate.OnPublication(1));
  }

  @Test
  void rejectsProvisionSubjectForWholeActAndRequiresProvisionSubjectForPart() {
    var partClause =
        enactingArticle(
            "6", "Article 3 shall apply from <DATE ISO=\"20210401\">1 April 2021</DATE>.");
    var wholeActClause =
        enactingArticle(
            "6", "This Regulation shall apply from <DATE ISO=\"20210601\">1 June 2021</DATE>.");
    var nonActSubject =
        enactingArticle(
            "6",
            "Member States shall apply those rules from <DATE ISO=\"20210601\">1 June"
                + " 2021</DATE>.");

    // A sentence naming a provision before the verb does not settle a whole-act date.
    assertThat(classify(partClause, Kind.APPLICATION, List.of(article("6")), false))
        .isEqualTo(new EnactedDate.Unknown());
    // A sentence whose subject is not the act (nor a provision) does not settle a whole-act date.
    assertThat(classify(nonActSubject, Kind.APPLICATION, List.of(article("6")), false))
        .isEqualTo(new EnactedDate.Unknown());
    // Conversely, a forPart date accepts only a sentence that names a provision before the verb.
    assertThat(classify(partClause, Kind.APPLICATION, List.of(article("6")), true))
        .isEqualTo(new EnactedDate.Fixed(LocalDate.of(2021, 4, 1)));
    assertThat(classify(wholeActClause, Kind.APPLICATION, List.of(article("6")), true))
        .isEqualTo(new EnactedDate.Unknown());
  }

  @Test
  void returnsUnknownWhenCitedNumberedParagraphDoesNotExist() {
    var numberedParagraphs =
        enactingArticle(
            "6",
            "<PARAG IDENTIFIER=\"006.001\"><NO.PARAG>1.</NO.PARAG><ALINEA>This Regulation shall"
                + " enter into force on the day of its publication.</ALINEA></PARAG>"
                + "<PARAG IDENTIFIER=\"006.002\"><NO.PARAG>2.</NO.PARAG><ALINEA>Article 3 shall"
                + " apply from <DATE ISO=\"20210401\">1 April 2021</DATE>.</ALINEA></PARAG>");
    var unnumberedAlinea =
        enactingArticle(
            "6",
            "This Regulation shall enter into force on the day following that of its"
                + " publication.");

    assertThat(classify(numberedParagraphs, Kind.APPLICATION, List.of(article("6(3)")), true))
        .isEqualTo(new EnactedDate.Unknown());
    assertThat(classify(unnumberedAlinea, Kind.ENTRY_INTO_FORCE, List.of(article("6(1)")), false))
        .isEqualTo(new EnactedDate.OnPublication(1));
  }

  @Test
  void partDateRequiresProvisionAsSentenceSubject() {
    var articleSubject =
        enactingArticle(
            "6", "Article 3 shall apply from the day following that of its publication.");
    var afterHowever =
        enactingArticle(
            "6", "However, Article 3 shall apply from the day following that of its publication.");
    var withoutPrejudice =
        enactingArticle(
            "6",
            "Without prejudice to Article 5, this Regulation shall apply from the day following"
                + " that of its publication.");
    var indirectReference =
        enactingArticle(
            "6",
            "The competent authority referred to in Article 3 shall apply this Regulation on the"
                + " day following that of its publication.");

    assertThat(classify(articleSubject, Kind.APPLICATION, List.of(article("6")), true))
        .isEqualTo(new EnactedDate.OnPublication(1));
    assertThat(classify(afterHowever, Kind.APPLICATION, List.of(article("6")), true))
        .isEqualTo(new EnactedDate.OnPublication(1));
    assertThat(classify(withoutPrejudice, Kind.APPLICATION, List.of(article("6")), true))
        .isEqualTo(new EnactedDate.Unknown());
    assertThat(classify(indirectReference, Kind.APPLICATION, List.of(article("6")), true))
        .isEqualTo(new EnactedDate.Unknown());
    assertThat(classify(indirectReference, Kind.APPLICATION, List.of(article("6")), false))
        .isEqualTo(new EnactedDate.Unknown());
  }

  @Test
  void requiresPublicationFormulaDirectlyAfterVerb() {
    var direct =
        enactingArticle(
            "5",
            "This Regulation shall enter into force on the day following that of its"
                + " publication.");
    var embeddedEvent =
        enactingArticle(
            "6",
            "This Regulation shall apply from the date on which Decision (EU) 2020/1 takes effect,"
                + " which is the day of its publication in the Official Journal.");

    assertThat(classify(direct, Kind.ENTRY_INTO_FORCE, List.of(article("5")), false))
        .isEqualTo(new EnactedDate.OnPublication(1));
    assertThat(classify(embeddedEvent, Kind.APPLICATION, List.of(article("6")), false))
        .isEqualTo(new EnactedDate.Unknown());
  }

  @Test
  void returnsEmptyArticlesWhenNoEnglishManifestationExists() {
    var articles =
        EnactedDates.lookup(
            ACT, Optional::empty, failingXml(new AssertionError("should not read stream")));

    assertThat(articles).isEmpty();
  }

  @Test
  void returnsEmptyArticlesWithoutFailingWhenManifestationOrContentStreamFails() {
    var manifest =
        new FormexManifestation(
            URI.create("http://example.org/manif"),
            List.of(
                new FormexManifestation.File("main.doc.xml", DOC_URI, "application/xml", null),
                new FormexManifestation.File("main.xml", MAIN_URI, "application/xml", null)));

    assertThat(
            EnactedDates.lookup(
                ACT,
                () -> {
                  throw new CellarException("SPARQL failed");
                },
                failingXml(new AssertionError("should not read stream"))))
        .isEmpty();

    assertThat(
            EnactedDates.lookup(
                ACT,
                () -> Optional.of(manifest),
                failingXml(new ResourceAccessException("Connection reset"))))
        .isEmpty();

    assertThat(
            EnactedDates.lookup(
                ACT,
                () -> Optional.of(manifest),
                failingXml(new UncheckedIOException(new IOException("corrupt gzip")))))
        .isEmpty();
  }

  private static EnactedDates.XmlReader failingXml(Throwable failure) {
    return new EnactedDates.XmlReader() {
      @Override
      public <T> T read(URI uri, Function<InputStream, T> reader) {
        if (failure instanceof RuntimeException runtime) {
          throw runtime;
        }
        throw (Error) failure;
      }
    };
  }

  private static EnactedDate classify(String xml, Kind kind, List<Provision> provisions) {
    return classify(xml, kind, provisions, false);
  }

  private static EnactedDate classify(
      String xml, Kind kind, List<Provision> provisions, boolean forPart) {
    var articles =
        EnactedDates.parseArticles(
            ACT, new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
    return EnactedDates.classifyArticles(articles, kind, provisions, forPart);
  }

  private static String enactingArticle(String number, String body) {
    var content = body.startsWith("<PARAG") ? body : "<ALINEA>" + body + "</ALINEA>";
    return """
    <?xml version="1.0" encoding="utf-8"?>
    <ACT>
      <ENACTING.TERMS>
        <ARTICLE IDENTIFIER="00{number}">
          <TI.ART>Article {number}</TI.ART>
          {content}
        </ARTICLE>
      </ENACTING.TERMS>
    </ACT>
    """
        .replace("{number}", number)
        .replace("{content}", content);
  }

  private static Provision article(String number) {
    return new Provision(Provision.Type.ARTICLE, number);
  }
}
