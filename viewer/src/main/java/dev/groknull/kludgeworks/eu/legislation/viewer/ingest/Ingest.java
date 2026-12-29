// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.ingest;

import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Takes requests for texts, and tells where their conversions stand. Ingest converts in the
 * background, and tells the outcome with its events.
 */
public interface Ingest {

  /**
   * Asks for the texts of {@code celexes} in the language, in the caller's transaction. It adds a
   * job for each text that has none, and resets a job that the reason asks to run again ({@link
   * Reason}). The jobs that one call queues share the time of the request.
   *
   * @return the CELEXes that it queued
   */
  List<String> request(Collection<String> celexes, Language language, Reason reason);

  /**
   * Returns the progress of the jobs of the texts, by CELEX. A text that was never asked for is not
   * in the map.
   */
  Map<String, IngestProgress> progress(Collection<String> celexes, Language language);

  /** Returns the progress of the job of the text. Returns none if the text was never asked for. */
  Optional<IngestProgress> progress(String celex, Language language);

  /**
   * Returns about how many conversions are waiting or running ahead of the waiting conversions of
   * {@code celexes} in the language. It counts every other conversion queued before the first of
   * them. The number is approximate, because the workers take the jobs only roughly in that order.
   * Returns 0 if none of them is waiting.
   */
  int ahead(Collection<String> celexes, Language language);
}
