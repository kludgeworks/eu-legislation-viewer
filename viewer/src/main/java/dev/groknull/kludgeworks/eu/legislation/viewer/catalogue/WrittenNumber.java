// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import org.jmolecules.ddd.annotation.ValueObject;

/**
 * The number of an act as the Official Journal writes it ({@link Search#theNumberAsWritten}). For
 * example, "No 2531/98" for Regulation (EC) No 2531/98, or "2015/1998" for Implementing Regulation
 * (EU) 2015/1998.
 *
 * @param no whether "No" is before the number, as in "Regulation (EU) No 185/2010"
 * @param number the year and the number, in the order and with the digits of the Official Journal.
 *     For example, {@code 2531/98}, {@code 185/2010} or {@code 95/46}.
 */
@ValueObject
public record WrittenNumber(boolean no, String number) {}
