// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.application;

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
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Finds the replacements that Cellar records at a different place in each of two stored texts. Each
 * comparison of the two texts pairs those places: the comparison that is kept, and the comparison
 * of one provision when a reader opens it.
 */
@Component
class ReplacedOccurrences {
  private static final Logger LOG = LoggerFactory.getLogger(ReplacedOccurrences.class);

  private final Content content;
  private final Acts acts;
  private final Texts texts;
  private final Histories histories;

  ReplacedOccurrences(Content content, Acts acts, Texts texts, Histories histories) {
    this.content = content;
    this.acts = acts;
    this.texts = texts;
    this.histories = histories;
  }

  /**
   * Returns the replacements that are at one occurrence of each text. Returns none if the texts are
   * not two stored versions of one act in one language.
   */
  @Cacheable(
      cacheNames = ComparisonCaches.REPLACED,
      key = "#earlier.value() + ':' + #later.value()")
  public Set<Replaced> between(TextId earlier, TextId later) {
    var from = content.versionOf(earlier);
    var to = content.versionOf(later);
    if (from.isEmpty()
        || to.isEmpty()
        || from.orElseThrow().language() != to.orElseThrow().language()) {
      return Set.of();
    }
    var language = to.orElseThrow().language();
    var act = acts.findByVersion(to.orElseThrow().celex());
    if (act.isEmpty()) {
      return Set.of();
    }
    var versions = texts.preparation(act.orElseThrow(), language).texts().keySet();
    var fromVersion = version(versions, from.orElseThrow().celex());
    var toVersion = version(versions, to.orElseThrow().celex());
    var earlierOutlined = content.outlined(earlier);
    var laterOutlined = content.outlined(later);
    if (fromVersion.isEmpty()
        || toVersion.isEmpty()
        || earlierOutlined.isEmpty()
        || laterOutlined.isEmpty()) {
      return Set.of();
    }
    return histories
        .amended(
            act.orElseThrow(),
            fromVersion.orElseThrow(),
            toVersion.orElseThrow(),
            TextTags.of(earlierOutlined.orElseThrow()),
            TextTags.of(laterOutlined.orElseThrow()),
            language)
        .replacedAtTwoPlaces()
        .entrySet()
        .stream()
        .map(each -> new Replaced(each.getKey(), each.getValue()))
        .collect(Collectors.toUnmodifiableSet());
  }

  /** Empties the cache: the replacements of the act can be different now. */
  @ApplicationModuleListener
  @CacheEvict(cacheNames = ComparisonCaches.REPLACED, allEntries = true)
  public void on(AmendmentsUpdated updated) {
    LOG.info("The amendments of {} changed: the replacements are found again", updated.act());
  }

  private static Optional<Version> version(Set<Version> versions, String celex) {
    return versions.stream().filter(each -> each.celex().equals(celex)).findFirst();
  }
}
