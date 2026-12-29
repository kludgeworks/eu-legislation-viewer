// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.ingest;

import java.time.Instant;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * The progress of the job of a text. A reader who waits for the text sees this progress.
 *
 * @param attempts how often it was started
 * @param failure once failed, why
 * @param reason why it was last queued
 * @param requestedAt when it was last queued
 * @param finishedAt once built or failed, when
 */
@ValueObject
public record IngestProgress(
    Progress progress,
    int attempts,
    @Nullable Failure failure,
    Reason reason,
    Instant requestedAt,
    @Nullable Instant finishedAt) {

  /** How far the job is: queued, running, built, or failed. */
  public enum Progress {
    QUEUED,
    RUNNING,
    BUILT,
    FAILED
  }
}
