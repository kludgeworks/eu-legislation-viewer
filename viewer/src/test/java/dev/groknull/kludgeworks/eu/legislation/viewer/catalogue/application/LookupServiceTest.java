// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Acts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Eli;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.OneActCellar;
import java.time.Duration;
import java.util.Deque;
import java.util.Optional;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * Tests what a lookup of an act keeps: it forgets a failure of the Publications Office, and keeps
 * the answer that no act has a consolidated text. The acts are a fake catalogue that answers in
 * turn, because the stand-in for Cellar of the module tests cannot fail.
 */
class LookupServiceTest {
  private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
  private final Catalogue catalogue = new Catalogue();
  private final LookupService lookups = new LookupService(catalogue, executor);

  @AfterEach
  void stop() {
    executor.shutdownNow();
  }

  @Test
  void asksAgainAfterThePublicationsOfficeDidNotAnswer() {
    catalogue.answers.addLast(() -> {
      throw new IllegalStateException("Read timed out");
    });
    catalogue.answers.addLast(() -> Optional.of(OneActCellar.ACT));

    var failed = lookups.lookUp(OneActCellar.CELEX);
    assertThat(failed).failsWithin(Duration.ofSeconds(10));
    // Until the failure is forgotten, the failed lookup answers. Then a new lookup starts.
    var again =
        await()
            .atMost(Duration.ofSeconds(10))
            .until(
                () -> lookups.lookUp(OneActCellar.CELEX), each -> !each.isCompletedExceptionally());

    assertThat(again)
        .succeedsWithin(Duration.ofSeconds(10))
        .isEqualTo(Optional.of(OneActCellar.ACT));
    assertThat(catalogue.asked).hasValue(2);
  }

  @Test
  void looksUpAnActByItsConsolidatedTextAndKeepsTheAnswerThatNoActHasIt() {
    catalogue.answers.addLast(Optional::empty);
    catalogue.answers.addLast(() -> Optional.of(OneActCellar.ACT));

    var missing = lookups.lookUpByVersion("02015R1998-20991231");
    assertThat(missing).succeedsWithin(Duration.ofSeconds(10)).isEqualTo(Optional.empty());
    assertThat(lookups.lookUpByVersion("02015R1998-20991231")).isSameAs(missing);
    assertThat(lookups.lookUpByVersion("02015R1998-20261001"))
        .succeedsWithin(Duration.ofSeconds(10))
        .isEqualTo(Optional.of(OneActCellar.ACT));
    assertThat(catalogue.asked).hasValue(2);
  }

  /** A catalogue that holds no act and answers in turn from {@link #answers}. */
  private static final class Catalogue implements Acts {
    final Deque<Supplier<Optional<Act>>> answers = new ConcurrentLinkedDeque<>();
    final AtomicInteger asked = new AtomicInteger();

    @Override
    public Optional<Act> find(ActIdentifier id) {
      return ask();
    }

    @Override
    public Optional<Act> find(Eli eli) {
      return ask();
    }

    @Override
    public Optional<Act> findByVersion(String celex) {
      return ask();
    }

    @Override
    public Optional<Act> catalogued(ActIdentifier id) {
      return Optional.empty();
    }

    @Override
    public Optional<Act> catalogued(Eli eli) {
      return Optional.empty();
    }

    @Override
    public Optional<Act> cataloguedByVersion(String celex) {
      return Optional.empty();
    }

    private Optional<Act> ask() {
      asked.incrementAndGet();
      var answer = answers.pollFirst();
      return answer == null ? Optional.empty() : answer.get();
    }
  }
}
