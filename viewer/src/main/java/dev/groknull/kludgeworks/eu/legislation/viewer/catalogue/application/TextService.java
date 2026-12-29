// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ConsecutiveTextsBuilt;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.LanguageAdded;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.PreparationChanged;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Texts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.VersionAdded;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.VersionRepublished;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Content;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.VersionWithdrawn;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.ConversionFailed;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.ConversionPostponed;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.ConversionStarted;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.Ingest;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.IngestProgress;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.Reason;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.TextConverted;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Prepares an act in a language, and tells the state of the texts of its versions. It asks ingest
 * for a text with {@link Ingest#request}, and reads how far each is from the jobs of ingest. A text
 * that the content module has is ready, whatever its job says.
 *
 * <ul>
 *   <li>To prepare an act asks for the texts that the content module does not have. Once the
 *       preparation of a reader has settled, it asks for them as {@link Reason#ADDED}, so that they
 *       arrive without the pages waiting again.
 *   <li>To try an act again asks for its failed texts again, where that may help.
 *   <li>The events of ingest publish a {@link PreparationChanged} event.
 *   <li>When a text is built, and the text of the version before or after it in the language is
 *       built too, it publishes a {@link ConsecutiveTextsBuilt} event for each such pair. A reader
 *       will probably compare them, so another module can get ready before the reader asks.
 * </ul>
 *
 * <p>The texts themselves are in the content module. The service asks it for the texts of the
 * versions whenever it gives the state of a text, so that a text that is ready names the text that
 * the content module has now.
 */
@Service
class TextService implements Texts {
  private static final Logger LOG = LoggerFactory.getLogger(TextService.class);

  private final Content content;
  private final ActStore acts;
  private final Ingest ingest;
  private final ApplicationEventPublisher events;
  private final TheVersions theVersions;

  TextService(
      Content content,
      ActStore acts,
      Ingest ingest,
      ApplicationEventPublisher events,
      TheVersions theVersions) {
    this.content = content;
    this.acts = acts;
    this.ingest = ingest;
    this.events = events;
    this.theVersions = theVersions;
  }

  @Override
  @Transactional
  public Preparation prepare(Act act, Language language) {
    var celexes = celexes(act, language);
    var stored = content.texts(celexes, language);
    var missing = celexes.stream().filter(celex -> !stored.containsKey(celex)).toList();
    if (!missing.isEmpty()) {
      var asked = asked(ingest.progress(celexes, language).values());
      var settled = !asked.isEmpty() && asked.stream().allMatch(job -> job.finishedAt() != null);
      ingest.request(missing, language, settled ? Reason.ADDED : Reason.NEEDED);
    }
    return read(act, language);
  }

  @Override
  @Transactional
  public void retry(Act act, Language language) {
    var celexes = celexes(act, language);
    var retryable =
        texts(celexes, language, ingest.progress(celexes, language)).entrySet().stream()
            .filter(text -> text.getValue().retryable())
            .map(Map.Entry::getKey)
            .toList();
    var retried =
        retryable.isEmpty()
            ? List.<String>of()
            : ingest.request(retryable, language, Reason.RETRIED);
    if (retried.isEmpty()) {
      LOG.debug("Nothing of {} in {} to try again", act.id(), language.code());
      return;
    }
    LOG.info("Trying {} in {} again: {} versions", act.id(), language.code(), retried.size());
    events.publishEvent(new PreparationChanged(act.id(), language));
  }

  /**
   * {@inheritDoc}
   *
   * <p>The content module keeps the outline and the tags of each text.
   */
  @Override
  public Map<Version, TextTags> tags(Preparation preparation) {
    var start = System.nanoTime();
    var tags = new LinkedHashMap<Version, TextTags>();
    preparation
        .texts()
        .forEach((version, text) -> {
          switch (text) {
            case Text.Ready ready ->
                content
                    .outlined(ready.text())
                    .ifPresent(outlined -> tags.put(version, TextTags.of(outlined)));
            case Text.Waiting _, Text.Converting _, Text.Failed _ -> {
              // not built: it gives no tags
            }
          }
        });
    LOG.debug(
        "Tags of {} of {} texts of {} in {}, in {} ms",
        tags.size(),
        preparation.texts().size(),
        preparation.act(),
        preparation.language().code(),
        (System.nanoTime() - start) / 1_000_000);
    return tags;
  }

  /**
   * {@inheritDoc}
   *
   * <p>It reads the texts and the jobs in one snapshot of the database.
   */
  @Override
  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public Preparation preparation(Act act, Language language) {
    return read(act, language);
  }

  /** Reads the preparation in the transaction of the caller. */
  private Preparation read(Act act, Language language) {
    var versions = theVersions.versions(act, language);
    var celexes = versions.stream().map(Version::celex).toList();
    var jobs = ingest.progress(celexes, language);
    var kept = texts(celexes, language, jobs);
    var texts = new LinkedHashMap<Version, Text>();
    for (var version : versions) {
      texts.put(version, Objects.requireNonNull(kept.get(version.celex())));
    }
    var asked = asked(jobs.values());
    var started =
        asked.stream().map(IngestProgress::requestedAt).max(Comparator.naturalOrder()).orElse(null);
    Instant settledAt = null;
    if (started != null
        && texts.values().stream().anyMatch(Text::settled)
        && asked.stream().allMatch(job -> job.finishedAt() != null)) {
      settledAt =
          asked.stream()
              .map(job -> Objects.requireNonNull(job.finishedAt()))
              .max(Comparator.naturalOrder())
              .orElseThrow();
    }
    var waiting =
        texts.values().stream().noneMatch(Text.Converting.class::isInstance)
            && texts.values().stream().anyMatch(Text.Waiting.class::isInstance);
    return new Preparation(
        act.id(),
        language,
        started,
        settledAt,
        texts,
        waiting ? ingest.ahead(celexes, language) : 0);
  }

  /** Returns the jobs that a reader asked for. */
  private static List<IngestProgress> asked(Collection<IngestProgress> jobs) {
    return jobs.stream().filter(TextService::asked).toList();
  }

  private static boolean asked(IngestProgress job) {
    return job.reason() == Reason.NEEDED || job.reason() == Reason.RETRIED;
  }

  /**
   * Logs the preparation of the act in the language once, if the job of {@code celex} was the last
   * job that a reader waited for.
   */
  private void logIfSettled(Act act, String celex, Language language) {
    var finished =
        ingest.progress(celex, language).filter(TextService::asked).map(IngestProgress::finishedAt);
    if (finished.isEmpty()) {
      return;
    }
    var preparation = read(act, language);
    if (!finished.orElseThrow().equals(preparation.settledAt())) {
      return;
    }
    LOG.info(
        "Prepared {} in {}: {} of {} versions built, {} failed, in {} ms",
        act.id(),
        language.code(),
        preparation.ready(),
        preparation.size(),
        preparation.failed(),
        preparation.took().orElseThrow().toMillis());
  }

  @ApplicationModuleListener
  void on(ConversionStarted started) {
    changed(started.celex(), started.language());
  }

  @ApplicationModuleListener
  void on(ConversionPostponed deferred) {
    changed(deferred.celex(), deferred.language());
  }

  @ApplicationModuleListener
  void on(ConversionFailed failed) {
    LOG.debug(
        "{} in {} couldn't be converted: {}",
        failed.celex(),
        failed.language().code(),
        failed.failure());
    acts.findByVersion(failed.celex())
        .ifPresent(act -> {
          events.publishEvent(new PreparationChanged(act.id(), failed.language()));
          logIfSettled(act, failed.celex(), failed.language());
        });
  }

  @ApplicationModuleListener
  void on(VersionAdded added) {
    for (var language : added.languages()) {
      prepareText(added.act(), added.celex(), language, false);
    }
  }

  @ApplicationModuleListener
  void on(LanguageAdded added) {
    prepareText(added.act(), added.celex(), added.language(), false);
  }

  @ApplicationModuleListener
  void on(VersionRepublished republished) {
    prepareText(republished.act(), republished.celex(), republished.language(), true);
  }

  @ApplicationModuleListener
  void on(TextConverted built) {
    var act = acts.findByVersion(built.celex());
    if (act.isEmpty()) {
      // A version that the catalogue does not have, or no longer has: it was withdrawn while its
      // text was built. The content module deletes the text again.
      LOG.info(
          "{} in {} is converted, but the version was withdrawn", built.celex(), built.language());
      events.publishEvent(new VersionWithdrawn(built.celex()));
      return;
    }
    LOG.info("{} in {} is ready", built.celex(), built.language().code());
    events.publishEvent(new PreparationChanged(act.orElseThrow().id(), built.language()));
    logIfSettled(act.orElseThrow(), built.celex(), built.language());
    var timeline = theVersions.in(act.orElseThrow(), built.language());
    if (timeline.isEmpty()) {
      return;
    }
    var version =
        timeline.orElseThrow().versions().stream()
            .filter(each -> each.celex().equals(built.celex()))
            .findFirst()
            .orElseThrow();
    var before = timeline.orElseThrow().predecessor(version);
    var after = timeline.orElseThrow().successor(version);
    var celexes = new ArrayList<String>(List.of(built.celex()));
    before.ifPresent(each -> celexes.add(each.celex()));
    after.ifPresent(each -> celexes.add(each.celex()));
    var stored = content.texts(celexes, built.language());
    var text = stored.get(built.celex());
    if (text == null) {
      // The content module no longer has it: nothing to compare.
      return;
    }
    before.map(each -> stored.get(each.celex())).ifPresent(earlier -> consecutive(earlier, text));
    after.map(each -> stored.get(each.celex())).ifPresent(later -> consecutive(text, later));
  }

  /**
   * Prepares the text of a version in a language, which Cellar added or, {@code again},
   * republished. It is asked for, whether or not the act was ever prepared in the language. A text
   * ready already is read until the new text replaces it in the content module. Ingest makes this
   * idempotent.
   */
  private void prepareText(ActIdentifier act, String celex, Language language, boolean again) {
    var queued =
        ingest.request(List.of(celex), language, again ? Reason.REPUBLISHED : Reason.ADDED);
    LOG.info(
        "Preparing {} of {} in {}{}",
        celex,
        act,
        language.code(),
        again ? " again: Cellar republished it" : "");
    if (again && !queued.isEmpty()) {
      events.publishEvent(new PreparationChanged(act, language));
    }
  }

  /** Records that a text changed, if the catalogue has its version. */
  private void changed(String celex, Language language) {
    acts.findByVersion(celex)
        .ifPresent(act -> events.publishEvent(new PreparationChanged(act.id(), language)));
  }

  /** Returns the text of each of these versions in the language as it stands, by CELEX. */
  private Map<String, Text> texts(
      List<String> celexes, Language language, Map<String, IngestProgress> jobs) {
    var stored = content.texts(celexes, language);
    var texts = new LinkedHashMap<String, Text>();
    for (var celex : celexes) {
      var text = stored.get(celex);
      texts.put(celex, text != null ? new Text.Ready(text) : unbuilt(jobs.get(celex)));
    }
    return texts;
  }

  /** The state of a text that the content module does not have. */
  private static Text unbuilt(@Nullable IngestProgress job) {
    if (job == null) {
      return new Text.Waiting(0);
    }
    return switch (job.progress()) {
      case QUEUED -> new Text.Waiting(job.attempts());
      case RUNNING -> new Text.Converting(job.attempts());
      case BUILT -> new Text.Waiting(0);
      case FAILED -> new Text.Failed(Objects.requireNonNull(job.failure()));
    };
  }

  /** Tells that {@code earlier} and {@code later}, texts of consecutive versions, are built. */
  private void consecutive(TextId earlier, TextId later) {
    LOG.debug("Neighbouring texts {} and {} are built", earlier, later);
    events.publishEvent(new ConsecutiveTextsBuilt(earlier, later));
  }

  private List<String> celexes(Act act, Language language) {
    return theVersions.versions(act, language).stream().map(Version::celex).toList();
  }
}
