// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.application;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text.Ready;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparison;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ComparisonServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.OccurrenceTables;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.DifferenceId;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.WhoMadeIt;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Differ;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Content;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outline;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outlined;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.PublicText;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Tagging;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import io.micrometer.observation.ObservationRegistry;
import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import net.sf.saxon.s9api.XdmNode;
import org.junit.jupiter.api.Test;

class ComparisonServiceTest {
  private static final WhoMadeIt WHO = ComparisonServices.get(WhoMadeIt.class);
  private static final Differ DIFFER = ComparisonServices.get(Differ.class);
  private static final TextId FROM = new TextId(1);
  private static final TextId TO = new TextId(2);

  @Test
  void worksOutAComparisonOnceWhenItsAskedForAgainMeanwhile() {
    var texts = new HeldTexts();
    var service =
        new ComparisonService(
            texts,
            new KeptComparisons(),
            ObservationRegistry.NOOP,
            Thread.ofVirtual()::start,
            WHO,
            DIFFER);

    // The texts are held until both comparisons are asked for. A second working out would read
    // the texts again.
    var first = service.comparing(FROM, TO);
    var second = service.comparing(FROM, TO);
    texts.held.countDown();

    assertThat(second).succeedsWithin(Duration.ofSeconds(5)).isEqualTo(first.join());
    assertThat(texts.reads).hasValue(2);
  }

  @Test
  void readsTableStepsFromCompactStoreWithoutDeserializingFullComparisons() {
    var timeline = RecordedActs.act(new ActIdentifier("32015R1998")).timeline();
    var versions = timeline.versions();
    var s0 = versions.getFirst();
    var s1 = versions.get(1);
    var s2 = versions.get(2);
    var textsMap =
        Map.<Version, Text>of(
            s0,
            new Ready(new TextId(10)),
            s1,
            new Ready(new TextId(11)),
            s2,
            new Ready(new TextId(12)));
    var findCalls = new AtomicInteger();
    var findTablesCalls = new AtomicInteger();
    var store =
        new ComparisonStore() {
          @Override
          public Optional<Comparison> find(TextId from, TextId to, String version) {
            findCalls.incrementAndGet();
            return Optional.empty();
          }

          @Override
          public Optional<List<OccurrenceTables>> findTables(
              TextId from, TextId to, String version) {
            findTablesCalls.incrementAndGet();
            return Optional.of(List.of());
          }

          @Override
          public Optional<Element> whole(TextId from, TextId to, DifferenceId id) {
            return Optional.empty();
          }

          @Override
          public Comparison add(Comparison comparison, String version) {
            return comparison;
          }

          @Override
          public int remove(TextId text) {
            return 0;
          }

          @Override
          public boolean remove(TextId from, TextId to) {
            return false;
          }
        };
    var service =
        new ComparisonService(
            new HeldTexts(),
            store,
            ObservationRegistry.NOOP,
            Thread.ofVirtual()::start,
            WHO,
            DIFFER);
    var steps = service.tableSteps(timeline, textsMap, s0, s2);
    assertThat(steps).hasSize(2);
    assertThat(findTablesCalls).hasValue(2);
    assertThat(findCalls).hasValue(0);
  }

  /**
   * Gives the same empty {@code legalText} for each text. A read returns when {@link #held} is let
   * go.
   */
  private static final class HeldTexts implements Content {
    final CountDownLatch held = new CountDownLatch(1);
    final AtomicInteger reads = new AtomicInteger();

    @Override
    public Optional<Element> read(TextId text) {
      reads.incrementAndGet();
      try {
        if (!held.await(5, TimeUnit.SECONDS)) {
          throw new IllegalStateException("the test did not let the read go");
        }
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      }
      return Optional.of(new Element("legalText", Map.of(), List.of(), ""));
    }

    @Override
    public TextId store(String celex, Language language, String converter, XdmNode legalText) {
      throw new UnsupportedOperationException();
    }

    @Override
    public Optional<PublicText> publicText(TextId text) {
      throw new UnsupportedOperationException();
    }

    @Override
    public Optional<PublicText.OccurrenceWithFootnotes> publicOccurrence(TextId text, String eId) {
      throw new UnsupportedOperationException();
    }

    @Override
    public PublicText.Occurrence publicOccurrence(Element occurrence) {
      throw new UnsupportedOperationException();
    }

    @Override
    public PublicText.Edited publicWording(Element occurrence) {
      throw new UnsupportedOperationException();
    }

    @Override
    public Optional<Outline> outline(TextId text) {
      throw new UnsupportedOperationException();
    }

    @Override
    public Optional<Tagging> tags(TextId text) {
      return Optional.of(Tagging.none());
    }

    @Override
    public Optional<Outlined> outlined(TextId text) {
      throw new UnsupportedOperationException();
    }

    @Override
    public boolean contains(TextId text) {
      throw new UnsupportedOperationException();
    }

    @Override
    public Map<String, TextId> texts(Collection<String> celexes, Language language) {
      throw new UnsupportedOperationException();
    }
  }

  private static final class KeptComparisons implements ComparisonStore {
    private final Map<List<TextId>, Comparison> kept = new ConcurrentHashMap<>();

    @Override
    public Optional<Comparison> find(TextId from, TextId to, String version) {
      return Optional.ofNullable(kept.get(List.of(from, to)));
    }

    @Override
    public Optional<Element> whole(TextId from, TextId to, DifferenceId id) {
      return Optional.empty();
    }

    @Override
    public Comparison add(Comparison comparison, String version) {
      kept.putIfAbsent(List.of(comparison.from(), comparison.to()), comparison);
      return comparison;
    }

    @Override
    public int remove(TextId text) {
      throw new UnsupportedOperationException();
    }

    @Override
    public boolean remove(TextId from, TextId to) {
      throw new UnsupportedOperationException();
    }
  }
}
