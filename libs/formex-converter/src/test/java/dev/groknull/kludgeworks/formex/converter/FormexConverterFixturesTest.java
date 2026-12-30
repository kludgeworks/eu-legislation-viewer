// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.formex.converter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import java.io.IOException;
import java.io.StringReader;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Stream;
import javax.xml.XMLConstants;
import javax.xml.catalog.CatalogFeatures;
import javax.xml.catalog.CatalogManager;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;
import net.sf.saxon.s9api.Processor;
import net.sf.saxon.s9api.SaxonApiException;
import net.sf.saxon.s9api.XdmNode;
import net.sf.saxon.s9api.XdmValue;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.Parameter;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.MethodSource;
import org.xml.sax.SAXException;
import org.xmlunit.assertj3.XmlAssert;

/**
 * Converts every fixture in scope (one document per Formex version and document type, see {@link
 * Manifestations#fixtures()}) once, then checks what every legal text must be. Assertions name the
 * fixture, because Bazel's XML report names a test only by its method. The checks run in parallel,
 * so they share nothing that changes, except the fixture's {@link Converted} text.
 */
@Execution(ExecutionMode.CONCURRENT)
@ParameterizedClass(name = "{0}")
@MethodSource("converted")
class FormexConverterFixturesTest {

  static final Processor SAXON = new Processor(false);
  static final Stylesheet STYLESHEET = new Stylesheet(SAXON);
  static final TextConservation TEXT = new TextConservation(SAXON);
  static final MetadataConservation METADATA = new MetadataConservation(SAXON);
  static final LegalTextRules RULES = new LegalTextRules(SAXON);
  static final Schema MATHML = schema("/mathml3/mathml3.xsd");

  @Parameter Converted fixture;

  static Stream<Converted> converted() {
    return Manifestations.fixtures().map(Converted::new);
  }

  /** A fixture and its legal text, converted when the first check asks for it. */
  static final class Converted {
    private final Manifestation manifestation;
    private final Lock converting = new ReentrantLock();
    private @Nullable XdmNode legalText;

    Converted(Manifestation manifestation) {
      this.manifestation = manifestation;
    }

    XdmNode legalText() throws Stylesheet.Failure {
      converting.lock();
      try {
        if (legalText == null) {
          legalText = manifestation.legalText(STYLESHEET);
        }
        return legalText;
      } finally {
        converting.unlock();
      }
    }

    String xml() throws SaxonApiException, Stylesheet.Failure {
      return SAXON.newSerializer().serializeNodeToString(legalText());
    }

    @Override
    public String toString() {
      return manifestation.toString();
    }
  }

  /**
   * The schema the document names (xsi:schemaLocation) resolves through catalog.xml to the copy on
   * the classpath; strictly, so a URL the catalog doesn't know fails instead of being fetched.
   */
  @Test
  void isValidAgainstTheSchemaItNames()
      throws SAXException, IOException, SaxonApiException, Stylesheet.Failure {
    // Each check has its own resolver, because the JDK's keeps the state of a lookup.
    var catalog =
        CatalogManager.catalogResolver(
            CatalogFeatures.builder().with(CatalogFeatures.Feature.RESOLVE, "strict").build(),
            uri(resource("schema/catalog.xml")));
    var factory = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI);
    factory.setResourceResolver(catalog);
    var validator = factory.newSchema().newValidator();
    validator.setResourceResolver(catalog);
    var document = new StreamSource(new StringReader(fixture.xml()), fixture.toString());
    assertThatCode(() -> validator.validate(document)).doesNotThrowAnyException();
  }

  /** The output is what libs/formex-converter/src/test/resources/expected holds for the fixture. */
  @Test
  void matchesTheExpectedOutput() throws IOException, SaxonApiException, Stylesheet.Failure {
    var expected = ExpectedOutput.of(fixture.manifestation);
    assertThat(expected)
        .as("%s: no expected output; run mise run gen:converter-expected", fixture)
        .exists();
    assertSameXml(ExpectedOutput.serialize(SAXON, fixture.legalText()), Files.readString(expected));
  }

  private void assertSameXml(String actual, String wanted) {
    if (actual.equals(wanted)) {
      return; // the comparison of the XML is slow
    }
    XmlAssert.assertThat(actual).and(wanted).as("%s", fixture).ignoreWhitespace().areIdentical();
  }

  /** Unique live eIds, resolved footnote references, consistent tags (legal-text.sch). */
  @Test
  void followsTheSchematronRules() throws Stylesheet.Failure {
    assertThat(RULES.violations(fixture.legalText()))
        .as("%s: breaks legal-text.sch", fixture)
        .isEmpty();
  }

  /** Formulas are MathML 3, valid against W3C's schema (legal-text.xsd takes them as they are). */
  @Test
  void writesValidMathML() throws SaxonApiException, Stylesheet.Failure {
    var xpath = SAXON.newXPathCompiler();
    xpath.declareNamespace("m", "http://www.w3.org/1998/Math/MathML");
    assertThat(mathMLProblems(xpath.evaluate("//m:math", fixture.legalText())))
        .as("%s: formulas that aren't valid MathML 3", fixture)
        .isEmpty();
  }

  private static List<String> mathMLProblems(XdmValue formulas) {
    var problems = new ArrayList<String>();
    for (var formula : formulas) {
      try {
        MATHML.newValidator().validate(new StreamSource(new StringReader(formula.toString())));
      } catch (SAXException | IOException e) {
        problems.add(e.getMessage() + " in " + formula);
      }
    }
    return problems;
  }

  @Test
  void keepsAllSourceText() throws Stylesheet.Failure {
    assertThat(TEXT.missing(fixture.manifestation.source(), fixture.legalText()))
        .as("%s: source text missing from the output", fixture)
        .isEmpty();
  }

  @Test
  void keepsTheMetadataTheViewerReliesOn() throws Stylesheet.Failure {
    assertThat(METADATA.missing(fixture.manifestation.source(), fixture.legalText()))
        .as("%s: source metadata missing from the output", fixture)
        .isEmpty();
  }

  private static Schema schema(String name) {
    try {
      return SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI)
          .newSchema(resource(name));
    } catch (SAXException e) {
      throw new IllegalStateException(e);
    }
  }

  private static URI uri(URL url) {
    try {
      return url.toURI();
    } catch (URISyntaxException e) {
      throw new IllegalStateException(e);
    }
  }

  private static URL resource(String name) {
    return Objects.requireNonNull(FormexConverterFixturesTest.class.getResource(name), name);
  }
}
