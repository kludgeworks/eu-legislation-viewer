// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;

/**
 * An act and how a page cites it.
 *
 * @param id the act
 * @param citation how the page cites it, for example "2017/815"
 */
public record Cited(ActIdentifier id, String citation) {}
