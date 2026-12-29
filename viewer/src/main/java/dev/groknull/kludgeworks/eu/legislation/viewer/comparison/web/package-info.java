// SPDX-License-Identifier: MIT
/**
 * The web side of the comparison module. {@link ActController} serves the page The act, and {@link
 * ApiComparisonController} serves the comparison in the API. The views are Kotlin, in {@code
 * src/main/kotlin/.../comparison/web}.
 *
 * <p>The controllers decide nothing about the law. The module's {@code Attributions} finds who made
 * each difference, and the views put it into words.
 */
@InfrastructureRing
@NullMarked
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web;

import org.jmolecules.architecture.onion.simplified.InfrastructureRing;
import org.jspecify.annotations.NullMarked;
