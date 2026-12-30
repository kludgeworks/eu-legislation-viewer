// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.ingest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Content;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.VersionWithdrawn;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.IngestProgress.Progress;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.infra.FormexFixtures;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.infra.FormexFixturesConfiguration;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.model.ConversionQueued;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.Kind;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import io.micrometer.tracing.Tracer;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.test.Scenario;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Tests that texts are built in the background, through the module's API, and stored in Postgres in
 * a container. The Formex comes from the converter's fixtures, {@code FormexFixtures}:
 *
 * <ul>
 *   <li>English: the consolidations of 2015/1998 of 1 January and 22 March 2026, and 2024/2867. A
 *       test can withhold the files of a text for one request, as Cellar can do.
 *   <li>French: a document that is not a legal act.
 *   <li>German: Formex that the converter does not handle.
 *   <li>Italian: the Formex of another version.
 *   <li>Swedish: Cellar does not answer.
 *   <li>Other languages: no Formex file. Tests use them where the reason of the failure is not
 *       important.
 * </ul>
 *
 * <p>{@code viewer.ingest.max-attempts} is 1, so a job is tried once. A job that cannot be built
 * fails at once.
 */
@Kind.ModuleIT(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestPropertySource(properties = "viewer.ingest.max-attempts=1")
@Import({
  FormexFixturesConfiguration.class,
  IngestModuleIT.Events.class,
  IngestModuleIT.Holds.class
})
class IngestModuleIT {
  private static final String CONSOLIDATION = "02015R1998-20260322";
  private static final String EARLIER = "02015R1998-20260101";
  private static final Duration MINUTE = Duration.ofMinutes(1);

  @Autowired Ingest ingest;
  @Autowired JdbcClient jdbc;
  @Autowired Events events;
  @Autowired Holds holds;
  @Autowired ApplicationEventPublisher publisher;
  @Autowired ObservationRegistry observations;
  @Autowired Tracer tracer;
  @Autowired FormexFixtures fixtures;

  @Test
  void buildsATextAndSaysSo(Scenario scenario) {
    requested(scenario, CONSOLIDATION, Language.ENG, ConversionRequested.Reason.NEEDED)
        .andWaitForStateChange(() -> finished(CONSOLIDATION, Language.ENG))
        .andVerify(finished -> {
          var progress = finished.orElseThrow();
          assertThat(progress.progress()).isEqualTo(Progress.BUILT);
          assertThat(progress.attempts()).isEqualTo(1);
        });
    assertThat(events.built)
        .filteredOn(built -> CONSOLIDATION.equals(built.celex()))
        .singleElement()
        .satisfies(built -> assertThat(built.language()).isEqualTo(Language.ENG));
    assertThat(events.read).contains(CONSOLIDATION);
  }

  /**
   * Each row is a language in which the Formex source answers with a failure, and whether another
   * attempt may help. Another attempt gets the same Formex for a misfiled document.
   */
  @ParameterizedTest
  @CsvSource({
    "FRA, OUT_OF_SCOPE, false",
    "ITA, MISFILED, false",
    "DEU, UNSUPPORTED, false",
    "SWE, UNAVAILABLE, true"
  })
  void failsAndTellsWhy(Language language, Failure failure, boolean retryable, Scenario scenario) {
    requested(scenario, CONSOLIDATION, language, ConversionRequested.Reason.NEEDED)
        .andWaitForStateChange(() -> finished(CONSOLIDATION, language))
        .andVerify(finished -> {
          var progress = finished.orElseThrow();
          assertThat(progress.progress()).isEqualTo(Progress.FAILED);
          assertThat(progress.failure()).isEqualTo(failure);
          assertThat(progress.attempts()).isEqualTo(1);
        });
    assertThat(events.failed)
        .filteredOn(failed -> CONSOLIDATION.equals(failed.celex()) && failed.language() == language)
        .singleElement()
        .satisfies(failed -> assertThat(failed.failure()).isEqualTo(failure));
    assertThat(failure.retryable()).as("another attempt").isEqualTo(retryable);
  }

  @Test
  void triesAgainOnlyWhatFailedWhereTryingAgainMayHelp(Scenario scenario) {
    requested(scenario, "32024R2867", Language.SWE, ConversionRequested.Reason.NEEDED)
        .andWaitForStateChange(() -> finished("32024R2867", Language.SWE))
        .andVerify(finished -> assertThat(finished).isPresent());
    requested(scenario, "32024R2867", Language.FRA, ConversionRequested.Reason.NEEDED)
        .andWaitForStateChange(() -> finished("32024R2867", Language.FRA))
        .andVerify(finished -> assertThat(finished).isPresent());

    // Both are told to have failed a second time: the Swedish after another attempt, the French
    // as it stood.
    scenario
        .stimulate(() -> {
          publisher.publishEvent(
              new ConversionRequested(
                  "32024R2867", Language.FRA, ConversionRequested.Reason.RETRIED));
          publisher.publishEvent(
              new ConversionRequested(
                  "32024R2867", Language.SWE, ConversionRequested.Reason.RETRIED));
        })
        .andWaitAtMost(MINUTE)
        .andWaitForStateChange(
            () ->
                List.of(failures("32024R2867", Language.SWE), failures("32024R2867", Language.FRA)),
            failures -> failures.equals(List.of(2L, 2L)))
        .andVerify(failures -> {
          assertThat(starts("32024R2867", Language.SWE)).isEqualTo(2);
          assertThat(starts("32024R2867", Language.FRA)).isEqualTo(1);
        });
    var progress = finished("32024R2867", Language.SWE).orElseThrow();
    assertThat(progress.failure()).isEqualTo(Failure.UNAVAILABLE);
    // The retry starts again from the first attempt.
    assertThat(progress.attempts()).isEqualTo(1);
  }

  /**
   * Cellar lists Formex of the text in English, but the first answer gives no file of it. A retry
   * gets the files.
   */
  @Test
  void failsAsUnavailableWhenCellarGivesNoFormexFileAndBuildsItOnARetry(Scenario scenario) {
    fixtures.withholdOnce(EARLIER, Language.ENG);

    requested(scenario, EARLIER, Language.ENG, ConversionRequested.Reason.NEEDED)
        .andWaitForStateChange(() -> finished(EARLIER, Language.ENG))
        .andVerify(finished -> {
          var progress = finished.orElseThrow();
          assertThat(progress.progress()).isEqualTo(Progress.FAILED);
          assertThat(progress.failure()).isEqualTo(Failure.UNAVAILABLE);
          assertThat(progress.attempts()).isEqualTo(1);
        });
    assertThat(events.failed)
        .filteredOn(failed -> EARLIER.equals(failed.celex()))
        .singleElement()
        .satisfies(failed -> assertThat(failed.failure()).isEqualTo(Failure.UNAVAILABLE));
    assertThat(Failure.UNAVAILABLE.retryable()).as("another attempt").isTrue();

    requested(scenario, EARLIER, Language.ENG, ConversionRequested.Reason.RETRIED)
        .andWaitForStateChange(() ->
            ingest
                .progress(EARLIER, Language.ENG)
                .filter(progress -> progress.progress() == Progress.BUILT))
        .andVerify(built -> assertThat(starts(EARLIER, Language.ENG)).isEqualTo(2));
    assertThat(events.built).extracting(TextConverted::celex).contains(EARLIER);
  }

  @Test
  void convertsAgainWhatCellarRepublished(Scenario scenario) {
    requested(scenario, CONSOLIDATION, Language.POL, ConversionRequested.Reason.NEEDED)
        .andWaitForStateChange(() -> finished(CONSOLIDATION, Language.POL))
        .andVerify(finished -> assertThat(finished).isPresent());

    requested(scenario, CONSOLIDATION, Language.POL, ConversionRequested.Reason.REPUBLISHED)
        .andWaitForStateChange(
            () -> failures(CONSOLIDATION, Language.POL), failures -> failures == 2)
        .andVerify(failures -> assertThat(starts(CONSOLIDATION, Language.POL)).isEqualTo(2));
  }

  @Test
  void queuesATextOnce(Scenario scenario) {
    scenario
        .stimulate(() -> {
          publisher.publishEvent(
              new ConversionRequested(
                  CONSOLIDATION, Language.SPA, ConversionRequested.Reason.NEEDED));
          publisher.publishEvent(
              new ConversionRequested(
                  CONSOLIDATION, Language.SPA, ConversionRequested.Reason.NEEDED));
        })
        .andWaitAtMost(MINUTE)
        .andWaitForStateChange(() -> finished(CONSOLIDATION, Language.SPA))
        .andVerify(finished -> assertThat(finished).isPresent());

    // It is not converted again: ingest tells again that it failed.
    requested(scenario, CONSOLIDATION, Language.SPA, ConversionRequested.Reason.NEEDED)
        .andWaitForStateChange(
            () -> failures(CONSOLIDATION, Language.SPA), failures -> failures >= 2)
        .andVerify(failures -> {
          assertThat(starts(CONSOLIDATION, Language.SPA)).isEqualTo(1);
          assertThat(jobs(CONSOLIDATION, "SPA")).isEqualTo(1);
        });
  }

  /**
   * Tests a job that runs for longer than the takeover time, because its instance is gone. The job
   * starts again when its request is handed out again, and it is built. The event registry hands
   * out a request again when the request is stale.
   */
  @Test
  void takesOverAJobRunningForTooLong(Scenario scenario) {
    jdbc.sql(
            """
            insert into ingest_job
              (celex, language_code, progress, attempts, started_at, created_at, revision)
            values ('32024R2867', 'ENG', 'RUNNING', 1, now() - interval '1 hour',
              now() - interval '1 hour', 1)
            """)
        .update();

    scenario
        .publish(new ConversionQueued("32024R2867", Language.ENG, null))
        .andWaitAtMost(MINUTE)
        .andWaitForStateChange(() -> finished("32024R2867", Language.ENG))
        .andVerify(finished -> {
          var progress = finished.orElseThrow();
          assertThat(progress.progress()).isEqualTo(Progress.BUILT);
          assertThat(progress.attempts()).isEqualTo(2);
        });
  }

  @Test
  void continuesTheTraceOfWhoeverAsked(Scenario scenario) {
    // An observation, as a web request is: its trace goes with the request to ingest's thread.
    // The transaction is in the observation, as the transaction of a web request is.
    scenario
        .stimulate(transaction ->
            Observation.createNotStarted("asking", observations)
                .observe(() -> {
                  transaction.executeWithoutResult(status ->
                      publisher.publishEvent(
                          new ConversionRequested(
                              CONSOLIDATION, Language.DAN, ConversionRequested.Reason.NEEDED)));
                  return Objects.requireNonNull(tracer.currentSpan()).context().traceId();
                }))
        .andWaitAtMost(MINUTE)
        .andWaitForStateChange(() -> finished(CONSOLIDATION, Language.DAN))
        .andVerify((finished, trace) ->
            assertThat(
                    jdbc.sql(
                            "select traceparent from ingest_job where celex = ? and language_code"
                                + " = 'DAN'")
                        .param(CONSOLIDATION)
                        .query(String.class)
                        .single())
                .contains(trace));
  }

  @ParameterizedTest
  @EnumSource(Reason.class)
  void queuesATextThatHasNoJobForEachReason(Reason reason) {
    // A CELEX of its own for each case, which no other test asks for.
    var celex = "3NONE" + reason;

    assertThat(ingest.request(List.of(celex), Language.ENG, reason)).containsExactly(celex);

    assertThat(ingest.progress(celex, Language.ENG).orElseThrow().reason()).isEqualTo(reason);
  }

  /** Each row is a job as it stands and a reason that queues it again. */
  @ParameterizedTest
  @CsvSource({
    "BUILT,  '',          REPUBLISHED",
    "FAILED, UNAVAILABLE, RETRIED",
    "FAILED, UNAVAILABLE, REPUBLISHED"
  })
  void queuesAJobAgainWhenTheReasonAsks(Progress progress, String failure, Reason reason) {
    var celex = "3" + progress + failure + reason;
    var before = job(celex, progress, failure);

    assertThat(ingest.request(List.of(celex), Language.ENG, reason)).containsExactly(celex);

    // The job may be running or finished by now, but its reason and request time stay.
    var after = ingest.progress(celex, Language.ENG).orElseThrow();
    assertThat(after.reason()).isEqualTo(reason);
    assertThat(after.requestedAt()).isAfter(before.requestedAt());
  }

  /** Each row is a job as it stands, a reason that does not queue it, and its reason after. */
  @ParameterizedTest
  @CsvSource({
    "QUEUED,  '',          NEEDED,      NEEDED",
    "QUEUED,  '',          ADDED,       ADDED",
    "QUEUED,  '',          RETRIED,     ADDED",
    "QUEUED,  '',          REPUBLISHED, ADDED",
    "RUNNING, '',          NEEDED,      NEEDED",
    "RUNNING, '',          ADDED,       ADDED",
    "RUNNING, '',          RETRIED,     ADDED",
    "RUNNING, '',          REPUBLISHED, ADDED",
    "BUILT,   '',          NEEDED,      ADDED",
    "BUILT,   '',          ADDED,       ADDED",
    "BUILT,   '',          RETRIED,     ADDED",
    "FAILED,  UNAVAILABLE, NEEDED,      ADDED",
    "FAILED,  UNAVAILABLE, ADDED,       ADDED",
    "FAILED,  NO_FORMEX,   RETRIED,     ADDED"
  })
  void leavesAJobAsItIsWhenTheReasonDoesNotAsk(
      Progress progress, String failure, Reason reason, Reason then) {
    var celex = "3" + progress + failure + reason;
    var before = job(celex, progress, failure);

    assertThat(ingest.request(List.of(celex), Language.ENG, reason)).isEmpty();

    var after = ingest.progress(celex, Language.ENG).orElseThrow();
    assertThat(after.reason()).isEqualTo(then);
    assertThat(after.requestedAt()).isEqualTo(before.requestedAt());
    assertThat(after.progress()).isEqualTo(before.progress());
  }

  /** Stores a job of {@code celex} as it stands, an hour after it was asked for. */
  private IngestProgress job(String celex, Progress progress, String failure) {
    jdbc.sql(
            """
            insert into ingest_job (celex, language_code, progress, failure, attempts,
              started_at, created_at, requested_at, reason, revision)
            values (?, 'ENG', ?, nullif(?, ''), 1, now(), now() - interval '1 hour',
              now() - interval '1 hour', 'ADDED', 1)
            """)
        .param(celex)
        .param(progress.name())
        .param(failure)
        .update();
    return ingest.progress(celex, Language.ENG).orElseThrow();
  }

  @Test
  void queuesAndTellsManyTextsAtOnce() {
    var celexes = List.of("32000R0001", "32000R0002");

    assertThat(ingest.request(celexes, Language.ENG, Reason.ADDED))
        .containsExactlyElementsOf(celexes);

    await()
        .atMost(MINUTE)
        .untilAsserted(() -> {
          var progress =
              ingest.progress(List.of("32000R0001", "32000R0002", "32000R0003"), Language.ENG);
          assertThat(progress).containsOnlyKeys(celexes);
          assertThat(progress.values())
              .allSatisfy(job -> {
                assertThat(job.failure()).isEqualTo(Failure.UNAVAILABLE);
                assertThat(job.finishedAt()).isNotNull();
              });
          assertThat(progress.values())
              .extracting(IngestProgress::requestedAt)
              .containsOnly(Objects.requireNonNull(progress.get("32000R0001")).requestedAt());
        });
  }

  @Test
  void convertsAVersionThatWasWithdrawnAndAddedAgain(Scenario scenario) {
    ingest.request(List.of("32024R2867"), Language.ENG, Reason.NEEDED);
    await().atMost(MINUTE).until(() -> finished("32024R2867", Language.ENG).isPresent());

    scenario
        .publish(new VersionWithdrawn("32024R2867"))
        .andWaitAtMost(MINUTE)
        .andWaitForStateChange(() -> jobs("32024R2867", "ENG"), count -> count == 0)
        .andVerify(count -> assertThat(count).isZero());

    assertThat(ingest.request(List.of("32024R2867"), Language.ENG, Reason.ADDED))
        .containsExactly("32024R2867");
    await()
        .atMost(MINUTE)
        .untilAsserted(() ->
            assertThat(finished("32024R2867", Language.ENG))
                .hasValueSatisfying(job -> assertThat(job.progress()).isEqualTo(Progress.BUILT)));
  }

  /** The worker is held after it started the job, until the job is removed. */
  @Test
  void givesUpAJobWhoseVersionIsWithdrawnWhileItRuns(Scenario scenario) {
    var celex = "32024R2867";
    var held = holds.hold(Language.NLD);
    ingest.request(List.of(celex), Language.NLD, Reason.NEEDED);
    await().atMost(MINUTE).until(() -> starts(celex, Language.NLD) == 1);

    scenario
        .publish(new VersionWithdrawn(celex))
        .andWaitAtMost(MINUTE)
        .andWaitForStateChange(() -> jobs(celex, "NLD"), count -> count == 0)
        .andVerify(count -> assertThat(count).isZero());
    held.countDown();

    // Its request is completed, without an outcome.
    await()
        .atMost(MINUTE)
        .until(() ->
            jdbc.sql(
                        """
                        select count(*) from event_publication
                        where completion_date is null and serialized_event like '%NLD%'
                        """)
                    .query(Long.class)
                    .single()
                == 0);
    assertThat(failures(celex, Language.NLD)).isZero();
    assertThat(jobs(celex, "NLD")).isZero();
  }

  @Test
  void hasNoStatusForWhatWasNeverAskedFor() {
    assertThat(ingest.progress(CONSOLIDATION, Language.SLK)).isEmpty();
  }

  /** Asks for the text, as another module does: in a transaction, which the registry needs. */
  private static Scenario.When<Void> requested(
      Scenario scenario, String celex, Language language, ConversionRequested.Reason reason) {
    return scenario.publish(new ConversionRequested(celex, language, reason)).andWaitAtMost(MINUTE);
  }

  /** The progress of the text once it is built or failed, else nothing. */
  private Optional<IngestProgress> finished(String celex, Language language) {
    return ingest
        .progress(celex, language)
        .filter(progress ->
            progress.progress() == Progress.BUILT || progress.progress() == Progress.FAILED);
  }

  private long failures(String celex, Language language) {
    return events.failed.stream()
        .filter(failed -> failed.celex().equals(celex) && failed.language() == language)
        .count();
  }

  private long starts(String celex, Language language) {
    return events.started.stream()
        .filter(started -> started.celex().equals(celex) && started.language() == language)
        .count();
  }

  private long jobs(String celex, String language) {
    return jdbc.sql("select count(*) from ingest_job where celex = ? and language_code = ?")
        .params(celex, language)
        .query(Long.class)
        .single();
  }

  /** The module's events, as a listener in another module would have them. */
  @TestConfiguration(proxyBeanMethods = false)
  static class Events {
    /** The versions whose text the content module gave when ingest told that it was built. */
    final List<String> read = new CopyOnWriteArrayList<>();

    final List<TextConverted> built = new CopyOnWriteArrayList<>();
    final List<ConversionFailed> failed = new CopyOnWriteArrayList<>();
    final List<ConversionStarted> started = new CopyOnWriteArrayList<>();

    private final Content content;

    Events(Content content) {
      this.content = content;
    }

    @EventListener
    void on(TextConverted event) {
      var text = content.texts(List.of(event.celex()), event.language()).get(event.celex());
      if (text != null && content.read(text).isPresent()) {
        read.add(event.celex());
      }
      built.add(event);
    }

    @EventListener
    void on(ConversionFailed event) {
      failed.add(event);
    }

    @EventListener
    void on(ConversionStarted event) {
      started.add(event);
    }
  }

  /**
   * Holds workers after they start a job. It is a bean apart from {@link Events}, because Modulith
   * proxies a bean with a transactional listener, and a proxy does not have its fields.
   */
  @TestConfiguration(proxyBeanMethods = false)
  static class Holds {
    private final Map<Language, CountDownLatch> latches = new ConcurrentHashMap<>();

    /** Holds the workers that start a job in the language, until the latch is counted down. */
    CountDownLatch hold(Language language) {
      var latch = new CountDownLatch(1);
      latches.put(language, latch);
      return latch;
    }

    /** After the start commits, on the worker's thread, so the job can be removed meanwhile. */
    @TransactionalEventListener
    void on(ConversionStarted event) throws InterruptedException {
      var latch = latches.get(event.language());
      if (latch != null) {
        awaitRelease(latch);
      }
    }

    private static void awaitRelease(CountDownLatch latch) throws InterruptedException {
      if (!latch.await(1, TimeUnit.MINUTES)) {
        throw new IllegalStateException("Not released");
      }
    }
  }
}
