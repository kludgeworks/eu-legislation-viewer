// SPDX-License-Identifier: MIT
/**
 * The web side of the comparison module: {@link ApiComparisonController} serves the comparisons in
 * the API, and {@link ComparisonApiDocsConfiguration} adds them to its documentation.
 *
 * <p>The controller decides nothing about the law. The module's {@code Attributions} finds who made
 * each difference.
 */
@InfrastructureRing
@NullMarked
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web;

import org.jmolecules.architecture.onion.simplified.InfrastructureRing;
import org.jspecify.annotations.NullMarked;
