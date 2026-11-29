// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

/**
 * What can help when the Publications Office did not answer the lookup of an act.
 *
 * @param again the address that looks the act up again
 * @param eurLex the act on EUR-Lex
 */
public record Unanswered(String again, String eurLex) {}
