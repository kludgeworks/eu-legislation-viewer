// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.ingest.application;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.VersionWithdrawn;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.ConversionFailed;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.ConversionRequested;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.ConversionStarted;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.Ingest;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.IngestProgress;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.Reason;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.TextConverted;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.model.ConversionQueued;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.model.IngestJob;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.model.IngestJobs;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Queues the conversions that are asked for, and tells where they stand.
 *
 * <p>A text has one job, which is its progress. The work itself is an event. For a request, the
 * service adds a job, or resets one to run again, and publishes {@link ConversionQueued} in the
 * same transaction, with the trace of the request that asked. When the transaction commits, a
 * worker in {@link JobRunner} gets it. For a {@link ConversionRequested} for a job that it leaves
 * as it is, the service publishes where the job stands, so that whoever asked comes to know. When a
 * version is withdrawn, the service removes its jobs.
 */
@Service
class IngestService implements Ingest {
  private static final Logger LOG = LoggerFactory.getLogger(IngestService.class);

  private final IngestJobs jobs;
  private final ApplicationEventPublisher events;
  private final Tracer tracer;
  private final Propagator propagator;

  IngestService(
      IngestJobs jobs, ApplicationEventPublisher events, Tracer tracer, Propagator propagator) {
    this.jobs = jobs;
    this.events = events;
    this.tracer = tracer;
    this.propagator = propagator;
  }

  /** A request from the release before. To be removed with {@link ConversionRequested}. */
  @ApplicationModuleListener
  void on(ConversionRequested requested) {
    var celex = requested.celex();
    var language = requested.language();
    var reason =
        switch (requested.reason()) {
          case NEEDED -> Reason.NEEDED;
          case RETRIED -> Reason.RETRIED;
          case REPUBLISHED -> Reason.REPUBLISHED;
        };
    if (!queue(celex, language, reason, traceparent())) {
      jobs.find(celex, language).ifPresent(this::tell);
    }
  }

  @ApplicationModuleListener
  void on(VersionWithdrawn withdrawn) {
    var start = System.nanoTime();
    var deleted = jobs.delete(withdrawn.celex());
    LOG.info(
        "Removed {} jobs of withdrawn version {} in {} ms",
        deleted,
        withdrawn.celex(),
        (System.nanoTime() - start) / 1_000_000);
  }

  @Override
  @Transactional
  public List<String> request(Collection<String> celexes, Language language, Reason reason) {
    var traceparent = traceparent();
    // In one order, so that two requests for the same texts do not deadlock.
    var queued = new ArrayList<String>();
    for (var celex : new TreeSet<>(celexes)) {
      if (queue(celex, language, reason, traceparent)) {
        queued.add(celex);
      }
    }
    return queued;
  }

  /** Adds or resets the job of the text, as the reason asks. Returns whether it queued it. */
  private boolean queue(
      String celex, Language language, Reason reason, @Nullable String traceparent) {
    var reset =
        switch (reason) {
          case NEEDED, ADDED -> false;
          case RETRIED -> jobs.resetRetryable(celex, language, traceparent);
          case REPUBLISHED -> jobs.resetFinished(celex, language, traceparent);
        };
    if (reset || jobs.add(celex, language, reason, traceparent)) {
      events.publishEvent(new ConversionQueued(celex, language, traceparent));
      LOG.info("Queued {} in {}: {}", celex, language.code(), reason);
      return true;
    }
    if (reason == Reason.NEEDED) {
      jobs.need(celex, language);
    }
    return false;
  }

  /** Publishes where the job stands, if it started: the event that told it first, once more. */
  private void tell(IngestJob job) {
    var celex = job.celex();
    var language = job.language();
    // A queued job has nothing to tell: it waits its turn, as whoever asked takes it to.
    @Nullable Object told =
        switch (job.progress()) {
          case QUEUED -> null;
          case RUNNING -> new ConversionStarted(celex, language, job.attempts());
          case BUILT -> new TextConverted(celex, language);
          case FAILED -> {
            var failed = Objects.requireNonNull(job.failed());
            yield new ConversionFailed(celex, language, failed.failure(), failed.detail(), null);
          }
        };
    if (told != null) {
      LOG.debug("{} in {} is {} already: telling so again", celex, language.code(), job.progress());
      events.publishEvent(told);
    }
  }

  @Override
  public Optional<IngestProgress> progress(String celex, Language language) {
    return jobs.find(celex, language).map(IngestJob::ingestProgress);
  }

  @Override
  public Map<String, IngestProgress> progress(Collection<String> celexes, Language language) {
    return jobs.allFor(celexes, language).stream()
        .collect(Collectors.toMap(IngestJob::celex, IngestJob::ingestProgress));
  }

  @Override
  public int ahead(Collection<String> celexes, Language language) {
    return jobs.ahead(celexes, language);
  }

  /**
   * Returns the current trace, in the form of the W3C Trace Context header. Returns null outside a
   * trace.
   */
  private @Nullable String traceparent() {
    var context = tracer.currentTraceContext().context();
    if (context == null) {
      return null;
    }
    var headers = new HashMap<String, String>();
    propagator.inject(context, headers, (carrier, key, value) -> headers.put(key, value));
    return headers.get("traceparent");
  }
}
