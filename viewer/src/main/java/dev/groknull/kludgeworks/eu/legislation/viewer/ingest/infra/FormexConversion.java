// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.ingest.infra;

import static net.sf.saxon.s9api.streams.Predicates.isElement;
import static net.sf.saxon.s9api.streams.Steps.child;

import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.application.Conversions;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.model.MisfiledFormexException;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.model.TheFormexOfADifferentDocument;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.resilience.annotation.ConcurrencyLimit;
import org.springframework.stereotype.Component;

/**
 * Converts the Formex of a document into its legal text. It parses each XML file of the package in
 * the language while it reads the file from the source. Then it converts the package. It writes
 * nothing anywhere. Every call converts again.
 *
 * <p>A conversion holds the files of its package and its result in memory. For the largest package,
 * the 87 MB file of 2016/2070, this takes about 1 GB of heap. Thus only {@code
 * viewer.ingest.max-conversions} conversions run at once, and the others wait their turn. The
 * versions of such an act cannot then run the viewer out of memory together.
 *
 * <p>The conversion logs each document that it converts, with its size and the time to fetch and to
 * convert it. The caller logs a failure where it handles it.
 */
@Component
class FormexConversion implements Conversions {
  private static final Logger LOG = LoggerFactory.getLogger(FormexConversion.class);

  /** The kind of a consolidated text in the result of the converter: legalText/@kind. */
  private static final String CONSOLIDATED = "consolidated";

  private final FormexSource source;
  private final FormexConverter converter;
  private final TheFormexOfADifferentDocument differentDocument;

  FormexConversion(
      FormexSource source,
      FormexConverter converter,
      TheFormexOfADifferentDocument differentDocument) {
    this.source = source;
    this.converter = converter;
    this.differentDocument = differentDocument;
  }

  /**
   * Returns the legal-text XML and image sources of a document. For example, {@code celex} is
   * 32015R1998 or 02015R1998-20260322. After the conversion, it reads from the result what the
   * document is: its kind, and the date on which a consolidated text starts. It refuses the Formex
   * of a different document ({@link TheFormexOfADifferentDocument}).
   *
   * @throws MisfiledFormexException if the Formex that Cellar files under {@code celex} is that of
   *     a different document. The message gives the number and what the document is.
   */
  @Override
  @ConcurrencyLimit(limitString = "${viewer.ingest.max-conversions}")
  public Optional<Converted> convert(String celex, Language language) {
    var started = System.nanoTime();
    var fetchedPackage = source.fetch(celex, language, converter::parse);
    if (fetchedPackage.isEmpty()) {
      LOG.info("No Formex of {} in {}", celex, language.code());
      return Optional.empty();
    }
    var fetched = System.nanoTime();
    var documents = fetchedPackage.orElseThrow().documents();
    var xml = converter.convert(documents, celex);
    LOG.info(
        "Converted {} in {}: {} KB of Formex in {} file(s), fetched in {} ms, converted in {} ms",
        celex,
        language.code(),
        documents.stream().mapToLong(FormexConverter.Document::size).sum() / 1024,
        documents.size(),
        Duration.ofNanos(fetched - started).toMillis(),
        Duration.ofNanos(System.nanoTime() - fetched).toMillis());
    var text = xml.select(child(isElement())).asNode();
    var kind = Objects.requireNonNull(text.attribute("kind"), "legalText/@kind");
    var version = text.attribute("version");
    var starts = version == null ? null : LocalDate.parse(version);
    if (differentDocument.answer(
        new TheFormexOfADifferentDocument.Facts(celex, CONSOLIDATED.equals(kind), starts))) {
      throw new MisfiledFormexException(
          "Cellar files under "
              + celex
              + " the Formex of a different document: a text of the kind "
              + kind
              + (starts == null ? "" : " that starts on " + starts));
    }
    return Optional.of(
        new Converted(
            xml,
            fetchedPackage.orElseThrow().manifestation(),
            fetchedPackage.orElseThrow().images()));
  }

  @Override
  public String converterVersion() {
    return converter.version();
  }
}
