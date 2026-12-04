// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.State;
import org.jspecify.annotations.Nullable;

/**
 * The tone of a state: how a page marks an act, a group or a change in that state. A stylesheet
 * gives each tone its colour. The state is the act's: this class applies no rule.
 */
final class Tone {
  /** The tone of a state that needs care: a change does not apply on the day. */
  static final String WARN = "warn";

  /** The tone of a state that the data does not tell. */
  static final String UNKNOWN = "unknown";

  /** The tone of an act that is not in force yet, or no longer in force. */
  static final String NOT_IN_FORCE = "not-in-force";

  private Tone() {}

  /** Returns the tone of {@code state}, or null for a state that applies. */
  static @Nullable String of(State state) {
    return switch (state) {
      case IN_PART, NOT_APPLYING -> WARN;
      case NOT_KNOWN -> UNKNOWN;
      case NOT_IN_FORCE, NO_LONGER_IN_FORCE -> NOT_IN_FORCE;
      case APPLIES, APPLIES_PROVISIONALLY -> null;
    };
  }
}
