// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.infra;

import com.github.luben.zstd.ZstdInputStream;
import com.github.luben.zstd.ZstdOutputStream;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparison;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparison.Side;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Context;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.DifferenceBuilder;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.DifferenceId;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.application.ComparisonStore;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.stereotype.Repository;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Keeps the comparisons in Valkey, on the connection of the app.
 *
 * <ul>
 *   <li>A comparison has two entries. {@code comparison:{version}:{from}:{to}} is the comparison
 *       ({@link Kept}), and {@code comparison:{version}:{from}:{to}:index} is its index ({@link
 *       KeptIndex}), which is small.
 *   <li>The version names the rules and the form of an entry, which {@code DifferVersion} digests,
 *       and the replacements in Cellar that a comparison read. A text identity is never used again.
 *       So a change to them gives a new key, and no entry is invalidated.
 *   <li>An entry lives for {@code viewer.comparison.cache.ttl}.
 *   <li>The values are JSON, compressed with zstd.
 *   <li>If Valkey fails, or an entry can not be read, the store logs a warning without the stack
 *       trace and is as if it did not have the entry. After a write fails, {@link #add} does not
 *       write the index.
 * </ul>
 */
@Repository
@EnableConfigurationProperties(ComparisonCacheProperties.class)
class ValkeyComparisonStore implements ComparisonStore {
  private static final Logger LOG = LoggerFactory.getLogger(ValkeyComparisonStore.class);

  private final RedisTemplate<String, byte[]> valkey = new RedisTemplate<>();
  private final JsonMapper json;
  private final ComparisonCacheProperties properties;

  ValkeyComparisonStore(
      RedisConnectionFactory connections, JsonMapper json, ComparisonCacheProperties properties) {
    valkey.setConnectionFactory(connections);
    valkey.setKeySerializer(RedisSerializer.string());
    valkey.setValueSerializer(RedisSerializer.byteArray());
    valkey.afterPropertiesSet();
    this.json = json;
    this.properties = properties;
  }

  @Override
  public Optional<Comparison> find(TextId from, TextId to, String version) {
    return read(key(from, to, version), Kept.class).map(kept -> kept.comparison(from, to));
  }

  @Override
  public Optional<Index> findIndex(TextId from, TextId to, String version) {
    return read(indexKey(from, to, version), KeptIndex.class).map(KeptIndex::index);
  }

  @Override
  public Comparison add(Comparison comparison, String version) {
    var stored =
        new Comparison(
            comparison.from(),
            comparison.to(),
            comparison.differences().stream().map(Difference::kept).toList(),
            comparison.closing(),
            comparison.withoutPreamble());
    // After one failed write, the next would wait for Valkey too.
    if (write(key(stored.from(), stored.to(), version), Kept.of(stored))) {
      write(indexKey(stored.from(), stored.to(), version), KeptIndex.of(Index.of(stored)));
    }
    return stored;
  }

  private static String key(TextId from, TextId to, String version) {
    return "comparison:" + version + ":" + from.value() + ":" + to.value();
  }

  private static String indexKey(TextId from, TextId to, String version) {
    return key(from, to, version) + ":index";
  }

  private <T> Optional<T> read(String key, Class<T> type) {
    try {
      var bytes = valkey.opsForValue().get(key);
      if (bytes == null) {
        return Optional.empty();
      }
      try (var in = new ZstdInputStream(new ByteArrayInputStream(bytes))) {
        return Optional.of(json.readValue(in, type));
      }
    } catch (IOException | DataAccessException | JacksonException e) {
      LOG.warn("Can't read {} from Valkey: {}", key, e.toString());
      return Optional.empty();
    }
  }

  /** Keeps {@code value} at {@code key}, and returns whether Valkey kept it. */
  private boolean write(String key, Object value) {
    try {
      var bytes = new ByteArrayOutputStream();
      try (var out = new ZstdOutputStream(bytes)) {
        json.writeValue(out, value);
      }
      valkey.opsForValue().set(key, bytes.toByteArray(), properties.ttl());
      return true;
    } catch (IOException | DataAccessException | JacksonException e) {
      LOG.warn("Can't keep {} in Valkey: {}", key, e.toString());
      return false;
    }
  }

  /**
   * The index of a comparison as it is kept. It is apart from {@link Index}, so that its form is in
   * the packages that {@code DifferVersion} digests.
   *
   * @param differences as {@link Index#differences}
   * @param tables as {@link Index#tables}
   */
  record KeptIndex(Set<DifferenceId> differences, List<Difference.OccurrenceTables> tables) {
    KeptIndex {
      differences = Set.copyOf(differences);
      tables = List.copyOf(tables);
    }

    static KeptIndex of(Index index) {
      return new KeptIndex(index.differences(), index.tables());
    }

    Index index() {
      return new Index(differences, tables);
    }
  }

  /**
   * A comparison as it is kept, with each occurrence's opening once. A difference's lead and a
   * context's opening are both the opening of an occurrence, and the differences in one occurrence
   * all have its opening as their lead. So the openings are kept by the eId of their occurrence,
   * and each difference and context names its opening's occurrence instead of holding the opening.
   *
   * @param openings the openings, by the eId of their occurrence
   * @param differences the differences, without their leads and the openings of their contexts
   * @param closing the closing, without the openings of its contexts
   * @param withoutPreamble as {@link Comparison#withoutPreamble}
   */
  record Kept(
      Map<String, Element> openings,
      List<KeptDifference> differences,
      List<KeptContext> closing,
      @Nullable Side withoutPreamble) {

    static Kept of(Comparison comparison) {
      var openings = new Openings();
      var differences =
          comparison.differences().stream()
              .map(each -> {
                var before = each.before();
                var lead = openings.name(each.where().parent(), before.lead());
                return new KeptDifference(
                    DifferenceBuilder.builder(each)
                        .before(
                            new Difference.Before(lead == null ? before.lead() : null, List.of()))
                        .build(),
                    lead,
                    before.context().stream().map(openings::kept).toList());
              })
              .toList();
      var closing = comparison.closing().stream().map(openings::kept).toList();
      return new Kept(openings.byOccurrence, differences, closing, comparison.withoutPreamble());
    }

    Comparison comparison(TextId from, TextId to) {
      var differences =
          this.differences.stream()
              .map(each -> {
                var difference = each.difference();
                return DifferenceBuilder.builder(difference)
                    .before(
                        new Difference.Before(
                            each.lead() == null
                                ? difference.before().lead()
                                : openings.get(each.lead()),
                            each.context().stream().map(this::context).toList()))
                    .build();
              })
              .toList();
      return new Comparison(
          from, to, differences, closing.stream().map(this::context).toList(), withoutPreamble);
    }

    private Context context(KeptContext kept) {
      var context = kept.context();
      return kept.opening() == null
          ? context
          : new Context(context.occurrences(), context.parent(), openings.get(kept.opening()));
    }
  }

  /**
   * A difference as it is kept.
   *
   * @param difference the difference, without its context, and without its lead if {@code lead}
   *     names it
   * @param lead the eId of the occurrence whose opening is its lead, or null if the difference
   *     holds its lead itself, or has none
   * @param context its context
   */
  record KeptDifference(Difference difference, @Nullable String lead, List<KeptContext> context) {}

  /**
   * A context as it is kept.
   *
   * @param context the context, without its opening if {@code opening} names it
   * @param opening the eId of the occurrence whose opening it is, or null if the context holds its
   *     opening itself, or has none
   */
  record KeptContext(Context context, @Nullable String opening) {}

  /**
   * The openings of a comparison, by the eId of their occurrence, as {@link Kept#of} collects them.
   */
  private static final class Openings {
    private final Map<String, Element> byOccurrence = new HashMap<>();

    /**
     * Returns {@code occurrence}, under which the openings keep {@code opening}. Returns null if
     * there is no opening, or if the openings have another opening for the occurrence: then whoever
     * has it holds it.
     */
    @Nullable String name(@Nullable String occurrence, @Nullable Element opening) {
      if (occurrence == null || opening == null) {
        return null;
      }
      var known = byOccurrence.putIfAbsent(occurrence, opening);
      return known == null || Objects.equals(known, opening) ? occurrence : null;
    }

    KeptContext kept(Context context) {
      var opening =
          context.occurrences().size() == 1
              ? name(context.occurrences().getFirst().eId(), context.opening())
              : null;
      return new KeptContext(
          opening == null ? context : new Context(context.occurrences(), context.parent(), null),
          opening);
    }
  }
}
