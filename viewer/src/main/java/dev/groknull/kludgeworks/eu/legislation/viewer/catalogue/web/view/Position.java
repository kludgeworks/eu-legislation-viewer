// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

/**
 * Where a part is in a line of parts. A message chooses its form from it: the first part starts
 * with a capital letter. For example, {@code {position, select, first {In force} other {in
 * force}}}.
 */
public enum Position {
  /** The part starts the line. */
  FIRST,
  /** The part comes after another part. */
  LATER
}
