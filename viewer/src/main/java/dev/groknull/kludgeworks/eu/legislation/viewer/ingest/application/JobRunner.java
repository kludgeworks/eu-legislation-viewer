// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.ingest.application;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Content;
import dev.groknull.kludgeworks.eu.legislation.viewer.image.Images;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.ConversionFailed;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.ConversionPostponed;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.ConversionStarted;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.Failure;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.TextConverted;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.model.ConversionException;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.model.ConversionQueued;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.model.IngestJob;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.model.IngestJobs;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.model.MisfiledFormexException;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.model.OutOfScopeException;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.model.SourceUnavailableException;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.model.UnsupportedFormexException;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import java.time.Duration;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Runs a requested job on one of the workers of this instance. The event registry gives the runner
 * an {@link ConversionQueued} after the request is committed.
 *
 * <ol>
 *   <li>The runner starts the job and publishes {@link ConversionStarted}. If the job is running or
 *       done already, the runner does nothing.
 *   <li>The runner converts the Formex of the text.
 *   <li>In one transaction, it stores the text, marks the job built and publishes {@link
 *       TextConverted}.
 * </ol>
 *
 * <p>If the job fails, the runner publishes {@link ConversionFailed}. A refusal of the converter
 * fails the job at once. For example, the document is not a legal act, or the converter does not
 * handle its Formex. If Cellar gives no Formex file, the job fails at once as "unavailable". Any
 * other error fails the job only on the last attempt ({@code viewer.ingest.max-attempts}). The
 * failure is "unavailable" if Cellar did not answer ({@link SourceUnavailableException}), and
 * "error" if not. Before the last attempt, the runner puts the job back in the queue and publishes
 * {@link ConversionPostponed}. It also fails the request, so that the registry gives it out again a
 * little later. The resubmission of {@code EventsConfiguration} does this.
 *
 * <p>The work of a job is a span ({@code ingest.job}) in the trace of the request that scheduled
 * it. Its log lines carry the job, the CELEX and the language in the MDC. A failure carries the
 * trace id of the span, which the failure panel shows. The runner logs the outcome of each job
 * once. Another worker can start the job again while it runs, after {@code viewer.ingest.takeover}.
 * That start changes the version of the job, so this runner cannot finish it. Nor can it finish a
 * job that was removed, because its version was withdrawn.
 */
@Component
class JobRunner {
  private static final Logger LOG = LoggerFactory.getLogger(JobRunner.class);

  private final Conversions conversions;
  private final Content content;
  private final Images images;
  private final IngestJobs jobs;
  private final ApplicationEventPublisher events;
  private final TransactionTemplate transactions;
  private final Tracer tracer;
  private final Propagator propagator;
  private final IngestProperties properties;

  JobRunner(
      Conversions conversions,
      Content content,
      Images images,
      IngestJobs jobs,
      ApplicationEventPublisher events,
      TransactionTemplate transactions,
      Tracer tracer,
      Propagator propagator,
      IngestProperties properties) {
    this.conversions = conversions;
    this.content = content;
    this.images = images;
    this.jobs = jobs;
    this.events = events;
    this.transactions = transactions;
    this.tracer = tracer;
    this.propagator = propagator;
    this.properties = properties;
  }

  /**
   * Runs the job of the request. The returned future completes when the job is built or failed, or
   * when the job is not for this worker to run. The future fails if the job is deferred, so that
   * the registry gives out the request again.
   */
  @Async(IngestApplicationConfiguration.WORKERS)
  @TransactionalEventListener
  CompletableFuture<@Nullable Void> on(ConversionQueued requested) {
    var started = Objects.requireNonNull(transactions.execute(status -> start(requested)));
    if (started.isEmpty()) {
      LOG.debug(
          "{} in {} is running, done or gone: nothing to run",
          requested.celex(),
          requested.language().code());
      return CompletableFuture.completedFuture(null);
    }
    var deferred = run(started.orElseThrow());
    return deferred == null
        ? CompletableFuture.completedFuture(null)
        : CompletableFuture.failedFuture(deferred);
  }

  private Optional<IngestJob> start(ConversionQueued requested) {
    var job = jobs.start(requested.celex(), requested.language(), properties.takeover());
    job.ifPresent(each ->
        events.publishEvent(new ConversionStarted(each.celex(), each.language(), each.attempts())));
    return job;
  }

  /** Runs the started job. Returns the reason why the job was deferred, or null if it was not. */
  private @Nullable RuntimeException run(IngestJob job) {
    var span = span(job);
    var start = System.nanoTime();
    try (var _ = MDC.putCloseable("job", String.valueOf(job.id()));
        var _ = MDC.putCloseable("celex", job.celex());
        var _ = MDC.putCloseable("language", job.language().code());
        var _ = tracer.withSpan(span)) {
      return build(job, start);
    } catch (OptimisticLockingFailureException e) {
      // Nothing of this attempt is written. The job is another worker's now, or is gone.
      LOG.warn(
          "Gave up {} in {}: started again by another worker, or removed, after {} ms",
          job.celex(),
          job.language().code(),
          millis(start));
      return null;
    } catch (RuntimeException e) {
      span.error(e);
      throw e;
    } finally {
      span.end();
    }
  }

  private Span span(IngestJob job) {
    var traceparent = job.traceparent();
    var builder =
        traceparent == null
            ? tracer.spanBuilder()
            : propagator.extract(Map.of("traceparent", traceparent), Map::get);
    return builder
        .name("ingest.job")
        .tag("celex", job.celex())
        .tag("language", job.language().code())
        .tag("attempt", String.valueOf(job.attempts()))
        .start();
  }

  // Any failure defers or fails this one job, and the worker goes on with the next.
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  private @Nullable RuntimeException build(IngestJob job, long start) {
    try {
      var converted = conversions.convert(job.celex(), job.language());
      if (converted.isEmpty()) {
        // Cellar lists Formex of each text that is asked for, but its SPARQL replicas do not always
        // agree. So an empty answer is no fact, and another attempt may get the files.
        fail(job, Failure.UNAVAILABLE, "Cellar gave no Formex file of it in the language");
        return null;
      }
      var converter = conversions.converterVersion();
      var stored =
          Objects.requireNonNull(
              transactions.execute(status -> {
                var result = converted.orElseThrow();
                var id = content.store(job.celex(), job.language(), converter, result.legalText());
                images.register(id, result.manifestation(), result.images());
                jobs.save(job.built());
                events.publishEvent(new TextConverted(job.celex(), job.language()));
                return id;
              }));
      LOG.info(
          "Built {} in {} as text {} in {} ms, attempt {}",
          job.celex(),
          job.language().code(),
          stored,
          millis(start),
          job.attempts());
    } catch (OutOfScopeException e) {
      fail(job, Failure.OUT_OF_SCOPE, detail(e));
    } catch (MisfiledFormexException e) {
      fail(job, Failure.MISFILED, detail(e));
    } catch (UnsupportedFormexException e) {
      fail(job, Failure.UNSUPPORTED, detail(e));
    } catch (OptimisticLockingFailureException e) {
      throw e;
    } catch (ConversionException e) {
      fail(job, Failure.ERROR, detail(e));
    } catch (SourceUnavailableException e) {
      return retryOrFail(job, e, Failure.UNAVAILABLE, start);
    } catch (RuntimeException e) {
      return retryOrFail(job, e, Failure.ERROR, start);
    }
    return null;
  }

  /**
   * Defers the job after a failure that another attempt can get past, and returns that failure.
   * After the last attempt, fails the job as {@code failure} and returns null.
   */
  private @Nullable RuntimeException retryOrFail(
      IngestJob job, RuntimeException e, Failure failure, long start) {
    if (job.attempts() >= properties.maxAttempts()) {
      LOG.error(
          "Failed {} in {} after {} attempts",
          job.celex(),
          job.language().code(),
          job.attempts(),
          e);
      fail(job, failure, e.toString());
      return null;
    }
    LOG.warn(
        "Attempt {} at {} in {} failed after {} ms, to be tried again: {}",
        job.attempts(),
        job.celex(),
        job.language().code(),
        millis(start),
        e.toString());
    defer(job, e.toString());
    return e;
  }

  private void fail(IngestJob job, Failure failure, String detail) {
    transactions.executeWithoutResult(status -> {
      jobs.save(job.failed(failure, detail));
      events.publishEvent(
          new ConversionFailed(job.celex(), job.language(), failure, detail, traceId()));
    });
    LOG.info(
        "Couldn't build {} in {}: {}, {}", job.celex(), job.language().code(), failure, detail);
  }

  /** The trace id of the attempt that runs now. It is null if tracing records no trace. */
  private @Nullable String traceId() {
    var span = tracer.currentSpan();
    if (span == null || span.isNoop()) {
      return null;
    }
    return span.context().traceId();
  }

  private void defer(IngestJob job, String detail) {
    transactions.executeWithoutResult(status -> {
      jobs.save(job.retry());
      events.publishEvent(
          new ConversionPostponed(job.celex(), job.language(), job.attempts(), detail));
    });
  }

  private static String detail(RuntimeException e) {
    return Objects.requireNonNullElse(e.getMessage(), e.toString());
  }

  private static long millis(long since) {
    return Duration.ofNanos(System.nanoTime() - since).toMillis();
  }
}
