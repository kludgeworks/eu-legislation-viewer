// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.ingest.model;

/**
 * The document is not a legal act that the viewer shows. For example, it is a notice, case law or
 * the table of contents of the OJ. Or its package holds more than one document and does not say
 * which document is the text, as for the treaties in OJ C 326/2012.
 */
public final class OutOfScopeException extends ConversionException {

  public OutOfScopeException(String message) {
    super(message);
  }

  public OutOfScopeException(String message, Throwable cause) {
    super(message, cause);
  }
}
