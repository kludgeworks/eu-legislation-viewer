// SPDX-License-Identifier: MIT
/**
 * The contract of the business rules: a record that implements {@link Rule} is one rule. Each
 * module has its own rules, and no module owns the contract.
 */
@ApplicationModule(displayName = "Rules")
@DomainRing
@NullMarked
package dev.groknull.kludgeworks.eu.legislation.viewer.rules;

import org.jmolecules.architecture.onion.simplified.DomainRing;
import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
