// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import java.time.LocalDate;

/**
 * A day that a message shows with the month in short, as the title of a page has it. For example,
 * "14 Feb 2022". A {@link LocalDate} alone shows with the month in full.
 *
 * @param day the day
 */
public record ShortDay(LocalDate day) {}
