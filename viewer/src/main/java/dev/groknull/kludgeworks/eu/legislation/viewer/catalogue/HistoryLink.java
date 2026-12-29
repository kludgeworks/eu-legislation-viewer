// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

/** What a page gives for the history of one provision of a text. */
public enum HistoryLink {
  /** A link at the provision, and the history opens at its address. */
  SHOWN,
  /** No link at the provision, but the history opens at its address. */
  OPENS,
  /** No link, and no history at its address. */
  NONE
}
