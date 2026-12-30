// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.catalogue.application;

import dev.kludgeworks.eulaw.catalogue.Act;
import dev.kludgeworks.eulaw.catalogue.ActIdentifier;
import dev.kludgeworks.eulaw.catalogue.Eli;
import java.util.Optional;

/** Where acts come from. This is Cellar, the system of record. */
public interface ActSource {

  /** Returns the act with this CELEX, or empty if there is no such work. */
  Optional<Act> find(ActIdentifier id);

  /** Returns the act that this ELI names, or empty if no act has it. */
  Optional<Act> find(Eli eli);

  /**
   * Returns the act that has a consolidated version with the CELEX number {@code celex}, or empty
   * if there is no such version.
   */
  Optional<Act> findByVersion(String celex);
}
