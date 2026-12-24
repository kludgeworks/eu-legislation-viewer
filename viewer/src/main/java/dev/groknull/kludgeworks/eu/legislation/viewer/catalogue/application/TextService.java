// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ConsecutiveTextsBuilt;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.LanguageAdded;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation.Entry;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.PreparationChanged;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.PreparationCompleted;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.PreparationFailed;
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
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.ConversionRequested;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.ConversionRequested.Reason;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.ConversionStarted;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.Failure;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.Ingest;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.TextConverted;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Prepares an act in a language, and stores the state of the texts of its versions. It asks ingest
 * for a text with {@link ConversionRequested}, and stores each state as the events of ingest tell
 * it, each event in its own transaction. A text can be waiting, being converted, waiting again
 * after a failed attempt, ready, or failed.
 *
 * <ul>
 *   <li>Each change to a text is an entry of the log of the preparation of its act. It publishes a
 *       {@link PreparationChanged} event.
 *   <li>The last text to settle settles the preparation, once. This publishes {@link
 *       PreparationCompleted}, or {@link PreparationFailed} if no text was built.
 *   <li>To prepare an act starts its preparation, and queues and asks for the texts that are not
 *       stored yet. A text is asked for once, in the transaction that queues it: the event registry
 *       keeps the request until ingest has it.
 *   <li>To try an act again queues its failed texts again, where that may help, and asks for them
 *       again. It also starts the preparation again.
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

  private final TextProgressStore progress;
  private final Content content;
  private final PreparationStore preparations;
  private final ActStore acts;
  private final Ingest ingest;
  private final ApplicationEventPublisher events;
  private final Clock clock;
  private final TheVersions theVersions;

  TextService(
      TextProgressStore progress,
      Content content,
      PreparationStore preparations,
      ActStore acts,
      Ingest ingest,
      ApplicationEventPublisher events,
      Clock clock,
      TheVersions theVersions) {
    this.progress = progress;
    this.content = content;
    this.preparations = preparations;
    this.acts = acts;
    this.ingest = ingest;
    this.events = events;
    this.clock = clock;
    this.theVersions = theVersions;
  }

  @Override
  @Transactional
  public Preparation prepare(Act act, Language language) {
    for (var celex : progress.queue(celexes(act, language), language)) {
      events.publishEvent(new ConversionRequested(celex, language, Reason.NEEDED));
    }
    // Start the preparation after the texts, because a change of a text locks the text first and
    // then the preparation.
    preparations.start(act.id(), language);
    var settled =
        preparations
            .lock(act.id(), language)
            .filter(kept -> settle(act, language, kept))
            .isPresent();
    if (settled) {
      events.publishEvent(new PreparationChanged(act.id(), language));
    }
    return read(act, language);
  }

  @Override
  @Transactional
  public void retry(Act act, Language language) {
    var retried = 0;
    for (var text : texts(celexes(act, language), language).entrySet()) {
      if (text.getValue().retryable() && progress.requeue(text.getKey(), language)) {
        events.publishEvent(new ConversionRequested(text.getKey(), language, Reason.RETRIED));
        retried++;
      }
    }
    if (retried == 0) {
      LOG.debug("Nothing of {} in {} to try again", act.id(), language.code());
      return;
    }
    // Restart the preparation after the texts, because a change of a text locks the text first
    // and then the preparation.
    preparations.restart(act.id(), language);
    LOG.info("Trying {} in {} again: {} versions", act.id(), language.code(), retried);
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
   * <p>It reads the texts, the preparation and its entries in one snapshot of the database. In
   * separate snapshots, a text that fails between the reads shows as converting in a preparation
   * that has settled with its failure.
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
    var kept = texts(celexes, language);
    var texts = new LinkedHashMap<Version, Text>();
    for (var version : versions) {
      texts.put(version, kept.getOrDefault(version.celex(), new Text.Waiting(0)));
    }
    var preparation = preparations.find(act.id(), language);
    var waiting =
        texts.values().stream().noneMatch(Text.Converting.class::isInstance)
            && texts.values().stream().anyMatch(Text.Waiting.class::isInstance);
    return new Preparation(
        act.id(),
        language,
        preparation.map(PreparationStore.Kept::started).orElseGet(clock::instant),
        preparation.map(PreparationStore.Kept::settledAt).orElse(null),
        texts,
        preparations.entries(act.id(), language),
        waiting ? ingest.ahead(celexes, language) : 0);
  }

  /**
   * Settles the act's preparation if every text is settled. {@code kept} is the preparation as
   * locked. It settles once, and the last change of its texts sees the others. Returns whether it
   * settled now.
   */
  private boolean settle(Act act, Language language, PreparationStore.Kept kept) {
    if (kept.settledAt() != null) {
      return false;
    }
    // It runs in the transaction of the caller, which locks the preparation.
    var preparation = read(act, language);
    if (!preparation.settled()) {
      return false;
    }
    var prepared = preparation.ready() > 0;
    if (!preparations.settle(act.id(), language, prepared)) {
      return false;
    }
    LOG.info(
        "Prepared {} in {}: {} of {} versions built, {} failed, in {} s",
        act.id(),
        language.code(),
        preparation.ready(),
        preparation.size(),
        preparation.failed(),
        Duration.between(kept.started(), clock.instant()).toSeconds());
    events.publishEvent(
        prepared
            ? new PreparationCompleted(
                act.id(), language, preparation.ready(), preparation.failed())
            : new PreparationFailed(act.id(), language));
    return true;
  }

  @ApplicationModuleListener
  void on(ConversionStarted started) {
    var act = acts.findByVersion(started.celex());
    if (act.isPresent() && progress.start(started.celex(), started.language(), started.attempt())) {
      LOG.debug(
          "{} in {} is being converted, attempt {}",
          started.celex(),
          started.language().code(),
          started.attempt());
      changed(
          act.orElseThrow(),
          started.celex(),
          started.language(),
          Entry.Kind.STARTED,
          started.attempt(),
          null);
    }
  }

  @ApplicationModuleListener
  void on(ConversionPostponed deferred) {
    var act = acts.findByVersion(deferred.celex());
    if (act.isPresent()
        && progress.defer(deferred.celex(), deferred.language(), deferred.attempt())) {
      LOG.debug(
          "{} in {} waits again after attempt {}",
          deferred.celex(),
          deferred.language().code(),
          deferred.attempt());
      changed(
          act.orElseThrow(),
          deferred.celex(),
          deferred.language(),
          Entry.Kind.POSTPONED,
          deferred.attempt(),
          null);
    }
  }

  @ApplicationModuleListener
  void on(ConversionFailed failed) {
    var act = acts.findByVersion(failed.celex());
    if (act.isPresent()
        && progress.fail(failed.celex(), failed.language(), failed.failure(), failed.trace())) {
      LOG.debug(
          "{} in {} couldn't be converted: {}",
          failed.celex(),
          failed.language().code(),
          failed.failure());
      changed(
          act.orElseThrow(),
          failed.celex(),
          failed.language(),
          Entry.Kind.FAILED,
          null,
          failed.failure());
    }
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
    if (progress.keep(built.celex(), built.language())) {
      LOG.info("{} in {} is ready", built.celex(), built.language().code());
      changed(act.orElseThrow(), built.celex(), built.language(), Entry.Kind.BUILT, null, null);
    }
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
   * republished. It is queued and asked for, whether or not the act was ever prepared in the
   * language. A text ready already stays as it is, and is read, until the new text replaces it in
   * the content module. A text that failed is queued again. Each of these is idempotent: an event
   * handed out twice asks for the text once, or converts it again to the same text.
   */
  private void prepareText(ActIdentifier act, String celex, Language language, boolean again) {
    var queued = !progress.queue(List.of(celex), language).isEmpty();
    var changed = again && progress.requeue(celex, language);
    if (again) {
      events.publishEvent(new ConversionRequested(celex, language, Reason.REPUBLISHED));
    } else if (queued) {
      events.publishEvent(new ConversionRequested(celex, language, Reason.NEEDED));
    }
    LOG.info(
        "Preparing {} of {} in {}{}",
        celex,
        act,
        language.code(),
        again ? " again: Cellar republished it" : "");
    if (changed) {
      events.publishEvent(new PreparationChanged(act, language));
    }
  }

  /**
   * Records that a text of the act changed. The change is an entry of the log of its preparation in
   * the language, and it may settle the preparation. The preparation is locked first, so the
   * reference of the entry to it waits on no other change.
   */
  private void changed(
      Act act,
      String celex,
      Language language,
      Entry.Kind kind,
      @Nullable Integer attempt,
      @Nullable Failure failure) {
    var kept = preparations.lock(act.id(), language);
    preparations.entry(act.id(), language, celex, kind, attempt, failure);
    kept.ifPresent(each -> settle(act, language, each));
    events.publishEvent(new PreparationChanged(act.id(), language));
  }

  /**
   * Returns the texts of these versions in the language as they stand, by CELEX, with the texts
   * that the content module has for them.
   */
  private Map<String, Text> texts(Collection<String> celexes, Language language) {
    return progress.texts(celexes, language, content.texts(celexes, language));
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
