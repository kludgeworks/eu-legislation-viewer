// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import java.util.Map;
import org.jmolecules.ddd.annotation.ValueObject;

/**
 * The differing tables of one consecutive version step {@code from -> to}, keyed by occurrence
 * {@code eId}.
 */
@ValueObject
public record StepTables(Version from, Version to, Map<String, Difference.OccurrenceTables> byEId) {
  public StepTables {
    byEId = Map.copyOf(byEId);
  }
}
