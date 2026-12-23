// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.ingest.infra;

import static net.sf.saxon.s9api.streams.Predicates.isElement;
import static net.sf.saxon.s9api.streams.Steps.child;
import static net.sf.saxon.s9api.streams.Steps.descendant;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.model.MisfiledFormexException;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.model.TheFormexOfADifferentDocument;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import net.sf.saxon.s9api.Processor;
import net.sf.saxon.s9api.XdmNode;
import org.jspecify.annotations.Nullable;

/**
 * The steps of the rules of the text of a version: the English Formex that Cellar files under a
 * CELEX number ({@link FormexExtracts}), and its conversion, as {@link FormexConversion} does it
 * for an ingest job. A step that tells what the Formex is checks it against the extract.
 */
public class ConversionSteps {
  private static final Processor SAXON = new Processor(false);

  private final FormexExtracts cellar = new FormexExtracts();
  private final FormexConverter converter = new FormexConverter(SAXON);
  private final TheFormexOfADifferentDocument differentDocument;
  private @Nullable String celex;

  public ConversionSteps(TheFormexOfADifferentDocument differentDocument) {
    this.differentDocument = differentDocument;
  }

  @Given("Cellar files the English Formex of the consolidated text of {day} with the number {word}")
  public void consolidated(LocalDate day, String celex) {
    this.celex = celex;
    var starts =
        trees(celex).stream()
            .flatMap(tree -> tree.select(descendant("INFO.CONSLEG")).asList().stream())
            .map(info -> info.attribute("START.DATE"))
            .toList();
    assertThat(starts)
        .as("the start of the Formex under %s", celex)
        .containsExactly(day.format(DateTimeFormatter.BASIC_ISO_DATE));
  }

  @Given(
      "Cellar files the English Formex of a corrigendum from the Official Journal with the number"
          + " {word}")
  public void corrigendum(String celex) {
    this.celex = celex;
    var roots =
        trees(celex).stream()
            .map(tree -> tree.select(child(isElement())).asNode().getNodeName().getLocalName())
            .toList();
    assertThat(roots).as("the documents under %s", celex).contains("CORR");
  }

  @Then("the viewer refuses it as the Formex of a different document")
  public void refused() {
    var conversion = new FormexConversion(cellar, converter, differentDocument);
    var filedUnder = Objects.requireNonNull(celex, "No Formex: the example starts with Cellar");
    assertThatExceptionOfType(MisfiledFormexException.class)
        .isThrownBy(() -> conversion.convert(filedUnder, Language.ENG));
  }

  /** The parsed XML files of the English Formex under {@code celex}. */
  private List<XdmNode> trees(String celex) {
    return cellar.fetch(celex, Language.ENG, converter::parse).orElseThrow().documents().stream()
        .map(FormexConverter.Document::tree)
        .filter(Objects::nonNull)
        .toList();
  }
}
