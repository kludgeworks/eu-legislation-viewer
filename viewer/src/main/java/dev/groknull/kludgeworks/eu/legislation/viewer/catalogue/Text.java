// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.Failure;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/** Where a version's text in a language stands, for a reader asking for it. */
@ValueObject
public sealed interface Text {

  /** Returns whether it is built or failed. Nothing more is done about it then. */
  default boolean settled() {
    return switch (this) {
      case Ready _, Failed _ -> true;
      case Waiting _, Converting _ -> false;
    };
  }

  /** Returns why the text could not be built, or null if it is not {@link Failed}. */
  @Nullable Failure failure();

  /**
   * Returns whether trying again may build the text: it failed for a reason that another attempt
   * may help ({@link Failure#retryable}). A text that did not fail is never tried again.
   */
  default boolean retryable() {
    return false;
  }

  /**
   * Built.
   *
   * @param text the text in the content module
   */
  @ValueObject
  record Ready(TextId text) implements Text {
    @Override
    public @Nullable Failure failure() {
      return null;
    }
  }

  /**
   * Waiting its turn to be converted, behind other texts. It waits for the first time, or again
   * after a failed attempt.
   *
   * @param attempt the last attempt that failed. It is 0 if none was made yet.
   */
  @ValueObject
  record Waiting(int attempt) implements Text {
    @Override
    public @Nullable Failure failure() {
      return null;
    }
  }

  /**
   * Being converted now.
   *
   * @param attempt which attempt this is, from 1
   */
  @ValueObject
  record Converting(int attempt) implements Text {
    @Override
    public @Nullable Failure failure() {
      return null;
    }
  }

  /**
   * The text could not be built. Another request does not try again. Its {@code failure} accessor
   * is the {@link Text#failure} of the interface.
   *
   * @param trace the trace id of the attempt that failed. It is null if no trace was recorded.
   */
  @ValueObject
  record Failed(Failure failure, @Nullable String trace) implements Text {
    @Override
    public @NonNull Failure failure() {
      return failure;
    }

    @Override
    public boolean retryable() {
      return failure().retryable();
    }
  }
}
