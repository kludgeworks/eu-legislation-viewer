// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SequencedMap;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * An act being prepared in a language. It holds the progress of the text of every version in that
 * language.
 *
 * <p>An act is prepared whole, up front. Thus its pages wait until it has settled. Then every text
 * is built or failed, and no text is queued or being built. A version that appears later is
 * prepared on its own, as an arriving version. The pages of the act do not wait for it.
 *
 * @param act the act
 * @param started when a reader last had texts of it queued: a text that the viewer did not have, or
 *     a text to try again. Null if no reader had a text of it queued.
 * @param settledAt when the last of the texts that readers had queued was built or failed. Null
 *     while it is being prepared, and when {@code started} is null.
 * @param texts the text of each of its versions in the language, in date order
 * @param ahead about how many texts are ahead of its own texts in the queue, counting the texts of
 *     all acts. This applies while none of its texts is being built.
 */
@ValueObject
public record Preparation(
    ActIdentifier act,
    Language language,
    @Nullable Instant started,
    @Nullable Instant settledAt,
    SequencedMap<Version, Text> texts,
    int ahead) {

  public Preparation {
    texts = Collections.unmodifiableSequencedMap(new LinkedHashMap<>(texts));
  }

  /** Returns the texts in date order. The map cannot be changed. */
  @Override
  public SequencedMap<Version, Text> texts() {
    return Collections.unmodifiableSequencedMap(texts);
  }

  /**
   * Returns whether it is being prepared, so that its pages wait. This is true if it has not
   * settled, the first time or again after Try again, and some text is not settled.
   */
  public boolean preparing() {
    return settledAt == null && !settled();
  }

  /**
   * Returns the versions that appeared after it had settled and whose texts are not yet settled, in
   * date order. Returns an empty list while it is being prepared.
   */
  public List<Version> arriving() {
    if (settledAt == null) {
      return List.of();
    }
    return texts.entrySet().stream()
        .filter(each -> !each.getValue().settled())
        .map(Map.Entry::getKey)
        .toList();
  }

  /** Returns whether every text is built or failed. */
  public boolean settled() {
    return texts.values().stream().allMatch(Text::settled);
  }

  /** Returns whether any of its texts failed in a way that trying again may help. */
  public boolean retryable() {
    return texts.values().stream().anyMatch(Text::retryable);
  }

  /** Returns how long it took, once it is settled. */
  public Optional<Duration> took() {
    if (started == null || settledAt == null) {
      return Optional.empty();
    }
    return Optional.of(Duration.between(started, settledAt));
  }

  /** Returns how many texts are built. */
  public int ready() {
    return count(Text.Ready.class);
  }

  /** Returns how many texts failed. */
  public int failed() {
    return count(Text.Failed.class);
  }

  /**
   * Returns how many texts are being built now, that is, how many a worker has. It is 0 while the
   * act waits its turn, with its texts queued behind the texts of other acts.
   */
  public int running() {
    return count(Text.Converting.class);
  }

  /** Returns how many versions are prepared. These are the versions in the language. */
  public int size() {
    return texts.size();
  }

  /** Returns the versions, in date order. */
  public List<Version> versions() {
    return List.copyOf(texts.sequencedKeySet());
  }

  private int count(Class<? extends Text> kind) {
    return (int) texts.values().stream().filter(kind::isInstance).count();
  }
}
