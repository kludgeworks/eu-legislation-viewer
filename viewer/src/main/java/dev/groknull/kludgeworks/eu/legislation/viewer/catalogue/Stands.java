// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import org.jmolecules.ddd.annotation.ValueObject;

/**
 * How an amending act stands on a day: its state as a whole, and how many of its changes are in
 * each state.
 */
@ValueObject
public record Stands(State state, int applies, int notApplying, int notKnown) {}
