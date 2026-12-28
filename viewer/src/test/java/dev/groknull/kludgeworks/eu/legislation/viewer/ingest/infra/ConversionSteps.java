// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.ingest.infra;

import static net.sf.saxon.s9api.streams.Predicates.isElement;
import static net.sf.saxon.s9api.streams.Steps.child;
import static net.sf.saxon.s9api.streams.Steps.descendant;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.model.MisfiledFormexException;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiFunction;
import net.sf.saxon.s9api.Processor;
import net.sf.saxon.s9api.XdmNode;
import org.jspecify.annotations.Nullable;

/**
 * The steps of the rules of the text of a version: the English Formex that Cellar files under a
 * CELEX number ({@link FormexExtracts}, else the converter's fixtures), and its conversion, as
 * {@link FormexConversion} does it for an ingest job. A step that tells what the Formex is checks
 * it against the extract or the fixture.
 */
public class ConversionSteps {
  private static final Processor SAXON = new Processor(false);

  private final FormexSource cellar = new ExtractsElseFixtures();
  private final FormexConverter converter = new FormexConverter(SAXON);
  private @Nullable String celex;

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
    assertThat(roots(celex)).as("the documents under %s", celex).contains("CORR");
  }

  @Given(
      "Cellar files the English Formex of an act from the Official Journal with the number {word}")
  public void act(String celex) {
    this.celex = celex;
    assertThat(roots(celex)).as("the documents under %s", celex).contains("ACT");
  }

  @Then("the viewer accepts it")
  public void accepted() {
    var conversion = new FormexConversion(cellar, converter);
    assertThat(conversion.convert(celex(), Language.ENG)).isPresent();
  }

  @Then("the viewer refuses it as the Formex of a different document")
  public void refused() {
    var conversion = new FormexConversion(cellar, converter);
    var filedUnder = celex();
    assertThatExceptionOfType(MisfiledFormexException.class)
        .isThrownBy(() -> conversion.convert(filedUnder, Language.ENG));
  }

  private String celex() {
    return Objects.requireNonNull(celex, "No Formex: the example starts with Cellar");
  }

  /** The names of the root elements of the English Formex under {@code celex}. */
  private List<String> roots(String celex) {
    return trees(celex).stream()
        .map(tree -> tree.select(child(isElement())).asNode().getNodeName().getLocalName())
        .toList();
  }

  /** The parsed XML files of the English Formex under {@code celex}. */
  private List<XdmNode> trees(String celex) {
    return cellar.fetch(celex, Language.ENG, converter::parse).orElseThrow().documents().stream()
        .map(FormexConverter.Document::tree)
        .filter(Objects::nonNull)
        .toList();
  }

  /** The extract of a CELEX number, else the converter's fixture of it. */
  private static final class ExtractsElseFixtures implements FormexSource {
    private final FormexExtracts extracts = new FormexExtracts();
    private final FormexFixtures fixtures = new FormexFixtures();

    @Override
    public <T> Optional<Fetched<T>> fetch(
        String celex, Language language, BiFunction<String, InputStream, T> read) {
      return extracts.fetch(celex, language, read).or(() -> fixtures.fetch(celex, language, read));
    }
  }
}
