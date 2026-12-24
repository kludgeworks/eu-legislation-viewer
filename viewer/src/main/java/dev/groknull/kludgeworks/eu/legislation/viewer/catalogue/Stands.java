// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

/**
 * How an amending act stands on a day: its state as a whole, and how many of its changes are in
 * each state.
 */
public record Stands(State state, int applies, int notApplying, int notKnown) {}
