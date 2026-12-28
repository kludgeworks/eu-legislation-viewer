// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.ingest.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.model.ConversionException;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.model.OutOfScopeException;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.model.UnsupportedFormexException;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Stream;
import net.sf.saxon.s9api.Processor;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Tests {@link FormexConverter}, the adapter on the stylesheet. The tests check that:
 *
 * <ul>
 *   <li>the adapter passes the CELEX number to the stylesheet,
 *   <li>it reads large documents,
 *   <li>it gives the files of a package to the stylesheet as the stylesheet reads them,
 *   <li>it reports as exceptions what the stylesheet cannot or will not convert.
 * </ul>
 *
 * <p>{@code StylesheetTest} in {@code //libs/formex-converter} tests the contract of the stylesheet
 * itself.
 */
class FormexConverterTest {

  static final FormexConverter CONVERTER = new FormexConverter(new Processor(false));

  @Test
  void convertsAnOjActWithItsCelex() {
    var legalText = CONVERTER.convert(formex(act("<ENACTING.TERMS/>")), "32026R0449");
    assertThat(legalText.toString()).contains("act=\"32026R0449\"");
  }

  @Test
  void readsADocumentWithMoreEntityReferencesThanTheJdkAllows() {
    // A 104 MB annex has more than 100,000 &amp; references. Since JDK 24, the JDK's parser stops
    // at 100,000.
    var text = "a&amp;b ".repeat(100_500);
    var legalText =
        CONVERTER.convert(
            formex(
                act(
                    "<ENACTING.TERMS><ARTICLE><TI.ART>Article 1</TI.ART><ALINEA>"
                        + text
                        + "</ALINEA></ARTICLE></ENACTING.TERMS>")),
            "32026R0449");
    assertThat(legalText.toString()).contains("a&amp;b");
  }

  @Test
  void convertsAPackageWithAFileThatIsNotXmlButIsNeverRead() {
    var legalText =
        CONVERTER.convert(
            List.of(
                file("CONSLEG_1993D0052_0140010_EN_FMX.request.xml", "not XML"),
                file("act.xml", act("<ENACTING.TERMS/>"))),
            "32026R0449");
    assertThat(legalText.toString()).contains("act=\"32026R0449\"");
  }

  /**
   * Each row is a package that the adapter refuses, with the CELEX number given, the exception and
   * a part of its message. Cellar files all of OJ C 326/2012 under the Treaty on European Union:
   * that package has no descriptor, three acts and the protocols.
   */
  @ParameterizedTest
  @MethodSource("refused")
  void refusesWhatItCannotOrWillNotConvert(
      List<FormexConverter.Document> files,
      @Nullable String celex,
      Class<? extends ConversionException> exception,
      String message) {
    assertThatThrownBy(() -> CONVERTER.convert(files, celex))
        .isExactlyInstanceOf(exception)
        .hasMessageContaining(message);
  }

  static Stream<Arguments> refused() {
    return Stream.of(
        arguments(formex("<JUDGMENT/>"), null, OutOfScopeException.class, "JUDGMENT"),
        arguments(
            List.of(
                file("C_2012326EN.01001301.xml", act("<ENACTING.TERMS/>")),
                file("C_2012326EN.01004701.xml", act("<ENACTING.TERMS/>")),
                file("C_2012326EN.01020101.xml", "<GENERAL/>"),
                file("C_2012326EN.01034001.xml", act("<ENACTING.TERMS/>"))),
            "12012M/TXT",
            OutOfScopeException.class,
            "4 XML files"),
        arguments(
            formex(act("<ENACTING.TERMS><NOT.FORMEX/></ENACTING.TERMS>")),
            "32026R0449",
            UnsupportedFormexException.class,
            "NOT.FORMEX"),
        arguments(formex(act("<ENACTING.TERMS/>")), null, ConversionException.class, "celex"),
        arguments(
            List.of(file("package.doc.xml", descriptor("act.xml"))),
            "32026R0449",
            ConversionException.class,
            "The package has no file act.xml"),
        arguments(
            List.of(file("package.doc.xml", descriptor("act.xml")), file("act.xml", "<ACT>")),
            "32026R0449",
            ConversionException.class,
            "act.xml isn't XML"),
        arguments(
            List.of(file("act.xml", "<ACT>")),
            null,
            ConversionException.class,
            "No file of the package is XML"));
  }

  private static String descriptor(String act) {
    return "<DOC><FMX><DOC.MAIN.PUB><REF.PHYS FILE=\"" + act + "\"/></DOC.MAIN.PUB></FMX></DOC>";
  }

  private static String act(String content) {
    return "<ACT><BIB.INSTANCE><DOCUMENT.REF><COLL>L</COLL></DOCUMENT.REF><LG.DOC>EN</LG.DOC></BIB.INSTANCE>"
        + content
        + "</ACT>";
  }

  private static List<FormexConverter.Document> formex(String xml) {
    return List.of(file("formex.xml", xml));
  }

  private static FormexConverter.Document file(String name, String xml) {
    return CONVERTER.parse(name, new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
  }
}
