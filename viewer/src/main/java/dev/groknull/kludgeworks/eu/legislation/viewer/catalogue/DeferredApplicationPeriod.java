// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import java.time.LocalDate;

/**
 * The period in which the application of an act is deferred.
 *
 * @param from its first day
 * @param inFull the date from which the act applies in full: the day after its last day
 */
public record DeferredApplicationPeriod(LocalDate from, ActDate inFull) {}
