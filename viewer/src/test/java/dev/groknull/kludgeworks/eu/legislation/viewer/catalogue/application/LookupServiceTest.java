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
 * Tests that a lookup of an act forgets a failure of the Publications Office. The acts are a fake
 * catalogue that fails once, because the stand-in for Cellar of the module tests cannot fail.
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
    // Until the failure is forgotten, the failed lookup answers. Then a new lookup starts.
    var again =
        await()
            .atMost(Duration.ofSeconds(10))
            .until(() -> lookups.lookUp(OneActCellar.CELEX), each -> !each.equals(failed));

    assertThat(failed).isCompletedExceptionally();
    assertThat(again)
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

    private Optional<Act> ask() {
      asked.incrementAndGet();
      var answer = answers.pollFirst();
      return answer == null ? Optional.empty() : answer.get();
    }
  }
}
