// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.application;

import dev.groknull.kludgeworks.eu.legislation.viewer.broadcast.Broadcast;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Acts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.AmendmentsUpdated;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Histories;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Texts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Replaced;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Content;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Finds the replacements that Cellar records at a different place in each of two stored texts. Each
 * comparison of the two texts pairs those places: the comparison that is kept, and the comparison
 * of one provision when a reader opens it.
 */
@Component
public class ReplacedOccurrences {
  private static final Logger LOG = LoggerFactory.getLogger(ReplacedOccurrences.class);

  private final Content content;
  private final Acts acts;
  private final Texts texts;
  private final Histories histories;
  private final AtomicLong revision = new AtomicLong();

  ReplacedOccurrences(Content content, Acts acts, Texts texts, Histories histories) {
    this.content = content;
    this.acts = acts;
    this.texts = texts;
    this.histories = histories;
  }

  /**
   * Returns each replacement that Cellar records for the two texts, at the occurrences of the texts
   * where it is. Returns none if the texts are not two stored versions of one act in one language.
   * The cache key has the {@link #revision}, so a result that read amendments that changed
   * meanwhile is never read.
   */
  @Cacheable(
      cacheNames = ComparisonCaches.REPLACED,
      key = "#earlier.value() + ':' + #later.value() + ':' + #root.target.revision()")
  public Set<Replaced> between(TextId earlier, TextId later) {
    var start = System.nanoTime();
    var from = content.versionOf(earlier);
    var to = content.versionOf(later);
    if (from.isEmpty()
        || to.isEmpty()
        || from.orElseThrow().language() != to.orElseThrow().language()) {
      return none(earlier, later, "they are not two stored texts in one language");
    }
    var language = to.orElseThrow().language();
    var act = acts.cataloguedByVersion(to.orElseThrow().celex());
    if (act.isEmpty()) {
      return none(earlier, later, "the catalogue has no act of " + to.orElseThrow().celex());
    }
    var versions = texts.preparation(act.orElseThrow(), language).texts().keySet();
    var fromVersion = version(versions, from.orElseThrow().celex());
    var toVersion = version(versions, to.orElseThrow().celex());
    if (fromVersion.isEmpty() || toVersion.isEmpty()) {
      return none(earlier, later, "they are not texts of versions of " + act.orElseThrow().id());
    }
    var earlierOutlined = content.outlined(earlier);
    var laterOutlined = content.outlined(later);
    if (earlierOutlined.isEmpty() || laterOutlined.isEmpty()) {
      return none(earlier, later, "a text has no outline");
    }
    var found =
        histories
            .amended(
                act.orElseThrow(),
                fromVersion.orElseThrow(),
                toVersion.orElseThrow(),
                TextTags.of(earlierOutlined.orElseThrow()),
                TextTags.of(laterOutlined.orElseThrow()),
                language)
            .placesOfEachReplacement()
            .stream()
            .map(Replaced::new)
            .collect(Collectors.toUnmodifiableSet());
    LOG.debug(
        "Found {} replacements for texts {} and {} in {} ms",
        found.size(),
        earlier,
        later,
        (System.nanoTime() - start) / 1_000_000);
    return found;
  }

  /**
   * Returns how many times the amendments of an act changed since the start. It is part of each
   * cache key.
   */
  public long revision() {
    return revision.get();
  }

  /**
   * Makes each result in the cache old: the replacements of the act can be different now. Every
   * instance receives the broadcast, so no instance keeps a result from the old amendments.
   */
  @EventListener
  @CacheEvict(cacheNames = ComparisonCaches.REPLACED, allEntries = true)
  public void on(Broadcast<AmendmentsUpdated> broadcast) {
    var now = revision.incrementAndGet();
    LOG.info(
        "The amendments of {} changed: the replacements are found again (revision {})",
        broadcast.event().act(),
        now);
  }

  private static Set<Replaced> none(TextId earlier, TextId later, String reason) {
    LOG.debug("No replacements for texts {} and {}: {}", earlier, later, reason);
    return Set.of();
  }

  private static Optional<Version> version(Set<Version> versions, String celex) {
    return versions.stream().filter(each -> each.celex().equals(celex)).findFirst();
  }
}
