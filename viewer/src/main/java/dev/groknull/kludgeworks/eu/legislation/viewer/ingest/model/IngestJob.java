// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.ingest.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.Failure;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.IngestProgress;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.IngestProgress.Progress;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.Reason;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import io.soabase.recordbuilder.core.RecordBuilder;
import java.time.Instant;
import org.jmolecules.ddd.annotation.AggregateRoot;
import org.jmolecules.ddd.annotation.Identity;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * The work to build one text. A job is queued, then a worker starts it. Then it is built, failed,
 * or back in the queue for another attempt.
 *
 * <p>Each start is an attempt and changes the version. Another worker can take over the job with
 * {@link IngestJobs#start}. The first worker then cannot finish it. The withers of {@code
 * IngestJobBuilder.With}, which RecordBuilder generates, make the changes.
 *
 * @param id the identifier of the job
 * @param celex the CELEX of the text to build
 * @param language the language of the text
 * @param progress how far the job is
 * @param attempts how many times a worker started it
 * @param traceparent the trace of the request that asked for the text, in W3C Trace Context form.
 *     The work continues this trace.
 * @param failed why the last attempt failed. Null if no attempt failed.
 * @param reason why it was last queued
 * @param requestedAt when it was last queued
 * @param finishedAt once built or failed, when
 * @param version the version of the job, which each start changes
 */
@AggregateRoot
@RecordBuilder
public record IngestJob(
    @Identity long id,
    String celex,
    Language language,
    Progress progress,
    int attempts,
    @Nullable String traceparent,
    @Nullable Failed failed,
    Reason reason,
    Instant requestedAt,
    @Nullable Instant finishedAt,
    long version)
    implements IngestJobBuilder.With {

  /**
   * Why an attempt failed.
   *
   * @param failure the kind of failure
   * @param detail what the failure says, for the log and the page
   * @param trace the trace id of the attempt, if tracing recorded one
   */
  @ValueObject
  public record Failed(Failure failure, String detail, @Nullable String trace) {}

  public IngestProgress ingestProgress() {
    return new IngestProgress(
        progress,
        attempts,
        failed == null ? null : failed.failure(),
        reason,
        requestedAt,
        finishedAt,
        failed == null ? null : failed.trace());
  }

  public IngestJob built() {
    return withProgress(Progress.BUILT);
  }

  public IngestJob failed(Failure failure, String detail, @Nullable String trace) {
    return with(job -> job.progress(Progress.FAILED).failed(new Failed(failure, detail, trace)));
  }

  /** Returns the job back in the queue, for another attempt. */
  public IngestJob retry() {
    return withProgress(Progress.QUEUED);
  }
}
