// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.application;

import static java.util.concurrent.TimeUnit.NANOSECONDS;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ConsecutiveTextsBuilt;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Timeline;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparison;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparisons;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.DifferenceId;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Replaced;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.StepTables;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.WhoMadeIt;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Differ;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.DifferVersion;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Content;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.Executor;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Compares the texts that the content module stores.
 *
 * <ul>
 *   <li>A kept comparison comes from the store, if the rules of this build worked it out ({@link
 *       DifferVersion}) with the replacements that Cellar records now at a different place in each
 *       text ({@link ReplacedOccurrences}). So a change to those replacements makes it again.
 *   <li>Otherwise the service reads both texts whole with {@link Content#read}, works out the
 *       comparison on the executor, and keeps it. It does this for the request that asks for the
 *       comparison, or before the request, on {@link ConsecutiveTextsBuilt}: a reader will probably
 *       compare the texts of two consecutive versions.
 *   <li>A request for a comparison that is being worked out waits for that work. A reader often
 *       asks while the comparison is being worked out before the reader asked.
 * </ul>
 *
 * <p>The work is observed as {@code comparison.compare}, with the diff in it as {@code
 * comparison.diff}. The content module observes the reads.
 */
@Service
class ComparisonService implements Comparisons {
  private static final Logger LOG = LoggerFactory.getLogger(ComparisonService.class);

  private final Content content;
  private final ComparisonStore comparisons;
  private final ObservationRegistry observations;
  private final Executor executor;
  private final WhoMadeIt who;
  private final Differ differ;
  private final ReplacedOccurrences replaced;
  private final ConcurrentMap<Asked, CompletableFuture<Optional<Comparison>>> asked =
      new ConcurrentHashMap<>();
  private final ConcurrentMap<Kept, CompletableFuture<Optional<Comparison>>> running =
      new ConcurrentHashMap<>();

  /**
   * The two texts of a comparison, and the {@link ReplacedOccurrences#revision} when it was asked
   * for. A request after a change to the amendments has a new revision, so it reads the
   * replacements again.
   */
  private record Asked(TextId from, TextId to, long revision) {}

  /** The two texts of a comparison, and the version that it is kept with. */
  private record Kept(TextId from, TextId to, String version) {}

  /**
   * @param executor the executor that works out comparisons. It is the task executor of Spring
   *     Boot.
   */
  ComparisonService(
      Content content,
      ComparisonStore comparisons,
      ObservationRegistry observations,
      @Qualifier("applicationTaskExecutor") Executor executor,
      WhoMadeIt who,
      Differ differ,
      ReplacedOccurrences replaced) {
    this.content = content;
    this.comparisons = comparisons;
    this.observations = observations;
    this.executor = executor;
    this.who = who;
    this.differ = differ;
    this.replaced = replaced;
  }

  @Override
  public Optional<Comparison> between(TextId from, TextId to) {
    try {
      return comparing(from, to).join();
    } catch (CompletionException e) {
      throw e.getCause() instanceof RuntimeException cause ? cause : e;
    }
  }

  @Override
  public Map<DifferenceId, Version> appeared(
      Timeline timeline,
      Map<Version, Text> texts,
      Version from,
      Version to,
      Set<DifferenceId> changes) {
    return who.firstTexts(
        timeline,
        from,
        to,
        changes,
        version ->
            timeline
                .predecessor(version)
                .flatMap(before ->
                    texts.get(before) instanceof Text.Ready earlier
                            && texts.get(version) instanceof Text.Ready later
                        ? index(earlier.text(), later.text())
                        : Optional.empty())
                .map(ComparisonStore.Index::differences));
  }

  @Override
  public List<StepTables> tableSteps(
      Timeline timeline, Map<Version, Text> texts, Version from, Version to) {
    if (timeline.predecessor(to).equals(Optional.of(from))) {
      return List.of();
    }
    var steps = new ArrayList<StepTables>();
    var previous = from;
    for (var version : timeline.versions()) {
      if (!version.date().isAfter(from.date()) || version.date().isAfter(to.date())) {
        continue;
      }
      if (!(texts.get(previous) instanceof Text.Ready earlier)
          || !(texts.get(version) instanceof Text.Ready later)) {
        continue;
      }
      var tables = index(earlier.text(), later.text()).map(ComparisonStore.Index::tables);
      Version stepFrom = previous;
      tables.ifPresent(list -> {
        var byEId =
            list.stream().collect(Collectors.toMap(Difference.OccurrenceTables::eId, each -> each));
        steps.add(new StepTables(stepFrom, version, byEId));
      });
      previous = version;
    }
    return List.copyOf(steps);
  }

  /**
   * Returns the difference {@code id} of {@code from} with {@code to}, uncut. A kept comparison has
   * an inserted annex cut down, so this compares the texts again for it.
   */
  @Override
  public Optional<Difference> difference(TextId from, TextId to, DifferenceId id) {
    return between(from, to)
        .flatMap(comparison -> find(comparison, id))
        .flatMap(difference ->
            difference.whole() == null
                ? Optional.of(difference)
                : observed(from, to, replaced.between(from, to)).flatMap(uncut -> find(uncut, id)));
  }

  private static Optional<Difference> find(Comparison comparison, DifferenceId id) {
    return comparison.differences().stream().filter(id::identifies).findFirst();
  }

  /** Returns the kept index of {@code from} with {@code to}, or that of their comparison. */
  private Optional<ComparisonStore.Index> index(TextId from, TextId to) {
    return comparisons
        .findIndex(from, to, version(replaced.between(from, to)))
        .or(() -> between(from, to).map(ComparisonStore.Index::of));
  }

  /**
   * Returns the future comparison of {@code from} with {@code to}. It is the kept one, the one that
   * is being worked out already, or one that is worked out now. The future fails in the same way
   * that {@link #between} throws.
   *
   * <p>The replacements of the two texts are found on the executor first, because they read the
   * stored texts, as the working out does. A request meanwhile with the same revision waits for
   * them. Then the work is joined by the key of the kept comparison, so a request after a change to
   * the replacements does not wait for the work with the old ones.
   */
  // Whatever the executor throws must complete the future, or its callers wait for ever.
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  CompletableFuture<Optional<Comparison>> comparing(TextId from, TextId to) {
    var key = new Asked(from, to, replaced.revision());
    var lookup = new CompletableFuture<Set<Replaced>>();
    var mine = lookup.thenCompose(pairedToo -> working(from, to, pairedToo));
    var theirs = asked.putIfAbsent(key, mine);
    if (theirs != null) {
      LOG.debug("Waiting for the comparison of {} with {}, asked for already", from, to);
      return theirs;
    }
    var answered = mine.whenComplete((comparison, failure) -> asked.remove(key, mine));
    try {
      lookup.completeAsync(() -> replaced.between(from, to), executor);
    } catch (RuntimeException e) {
      // The executor refused the work.
      lookup.completeExceptionally(e);
    }
    return answered;
  }

  /**
   * Returns the future comparison of {@code from} with {@code to} with {@code pairedToo}: the work
   * with the same kept key that runs already, or new work.
   */
  private CompletableFuture<Optional<Comparison>> working(
      TextId from, TextId to, Set<Replaced> pairedToo) {
    var version = version(pairedToo);
    var key = new Kept(from, to, version);
    var mine = new CompletableFuture<Optional<Comparison>>();
    var theirs = running.putIfAbsent(key, mine);
    if (theirs != null) {
      LOG.debug("Waiting for the comparison of {} with {}, being worked out already", from, to);
      return theirs;
    }
    var answered = mine.whenComplete((comparison, failure) -> running.remove(key, mine));
    try {
      mine.completeAsync(() -> keptOrCompared(from, to, pairedToo, version), executor);
    } catch (RuntimeException e) {
      // The executor refused the work.
      mine.completeExceptionally(e);
    }
    return answered;
  }

  /** Returns the kept comparison of {@code from} with {@code to}, or works it out and keeps it. */
  private Optional<Comparison> keptOrCompared(
      TextId from, TextId to, Set<Replaced> pairedToo, String version) {
    var kept = comparisons.find(from, to, version);
    if (kept.isPresent()) {
      LOG.debug("Comparison of {} with {} is kept", from, to);
      return kept;
    }
    return observed(from, to, pairedToo).map(comparison -> comparisons.add(comparison, version));
  }

  private Optional<Comparison> observed(TextId from, TextId to, Set<Replaced> pairedToo) {
    return Observation.createNotStarted("comparison.compare", observations)
        .observe(() -> compare(from, to, pairedToo));
  }

  /**
   * Works out the comparison of {@code from} with {@code to}, uncut.
   *
   * @param pairedToo the replacements that also pair two occurrences
   */
  private Optional<Comparison> compare(TextId from, TextId to, Set<Replaced> pairedToo) {
    var start = System.nanoTime();
    var earlier = content.read(from);
    var later = content.read(to);
    var earlierTags = content.tags(from);
    var laterTags = content.tags(to);
    if (earlier.isEmpty() || later.isEmpty() || earlierTags.isEmpty() || laterTags.isEmpty()) {
      LOG.info("Can't compare {} with {}: not stored", from, to);
      return Optional.empty();
    }
    var read = System.nanoTime();
    var comparison =
        Observation.createNotStarted("comparison.diff", observations)
            .observe(() -> {
              var compared =
                  differ.differences(
                      earlier.orElseThrow(),
                      earlierTags.orElseThrow(),
                      later.orElseThrow(),
                      laterTags.orElseThrow(),
                      pairedToo);
              return new Comparison(
                  from, to, compared.differences(), compared.closing(), compared.withoutPreamble());
            });
    var diffed = System.nanoTime();
    LOG.info(
        "Compared text {} with {} (differ {}): {} differences in {} ms (read {} ms, diff {} ms)",
        from,
        to,
        version(pairedToo),
        comparison.differences().size(),
        NANOSECONDS.toMillis(diffed - start),
        NANOSECONDS.toMillis(read - start),
        NANOSECONDS.toMillis(diffed - read));
    return Optional.of(comparison);
  }

  /**
   * Returns the version that a comparison is kept with: {@link DifferVersion}, and the SHA-256 of
   * the places of the replacements in Cellar, if there are any. A change to those places makes the
   * comparison again.
   */
  private static String version(Set<Replaced> pairedToo) {
    if (pairedToo.isEmpty()) {
      return DifferVersion.value();
    }
    var places =
        pairedToo.stream()
            .map(each -> each.places().stream().sorted().collect(Collectors.joining(",")))
            .sorted()
            .collect(Collectors.joining(";"));
    try {
      var digest =
          MessageDigest.getInstance("SHA-256").digest(places.getBytes(StandardCharsets.UTF_8));
      return DifferVersion.value() + " replaced " + HexFormat.of().formatHex(digest);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("Every JDK has SHA-256", e);
    }
  }

  /**
   * Works out the comparison of two consecutive texts before a reader asks for it. It runs outside
   * any transaction: it waits for the work on the executor, which needs a connection of its own. A
   * transaction, even an empty one, keeps a connection for the listener while it waits. When the
   * texts of an act are all converted already, every pair of consecutive texts arrives at once, and
   * the listeners would hold every connection of the pool while their work waits for one.
   */
  @Async
  @TransactionalEventListener
  void on(ConsecutiveTextsBuilt built) {
    between(built.earlier(), built.later());
  }
}
