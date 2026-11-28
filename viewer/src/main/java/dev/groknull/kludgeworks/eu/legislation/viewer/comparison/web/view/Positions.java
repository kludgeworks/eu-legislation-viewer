// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Sibling;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.regex.Pattern;

/**
 * Names occurrences without a number by their position, as the Joint Practical Guide does (15.4):
 * "the first subparagraph", "the second paragraph". Folds spell the position out ("First and second
 * subparagraphs"); outline rows are short ("Art. 9, 2nd subpara.").
 *
 * <p>The converter gives an occurrence without a number an eId that ends with its position among
 * the occurrences of its kind in its parent, from 1. For example, {@code art_3/par_1/sub_2} is the
 * second subparagraph of Article 3(1), and {@code art_2/unp_1} the first paragraph of Article 2,
 * which has no number.
 */
final class Positions {
  private Positions() {}

  /** The last segment of an eId with a position. For example, {@code sub_2}. */
  private static final Pattern POSITION = Pattern.compile("(?:^|/)[a-z]+_(\\d+)$");

  /** An article in an eId. For example, {@code art_9}. */
  private static final Pattern ARTICLE = Pattern.compile("(?:^|/)art_([^/]+)");

  /** A numbered paragraph in an eId. For example, {@code par_2}. */
  private static final Pattern PARAGRAPH = Pattern.compile("(?:^|/)par_([^/]+)");

  /** Returns the position of the occurrence {@code eId}, which has no number, from 1. */
  static OptionalInt of(String eId) {
    var position = POSITION.matcher(eId);
    return position.find()
        ? OptionalInt.of(Integer.parseInt(position.group(1)))
        : OptionalInt.empty();
  }

  /**
   * Returns the label of a fold of {@code occurrences} that have no number, by their positions. For
   * example, "First subparagraph", "First and second subparagraphs" or "Second to fourth indents".
   * {@code noun} is the noun of their kind, for that many. Returns empty if they are not all of one
   * kind, or if any has no position.
   */
  static Optional<Message> spelled(List<Sibling> occurrences, Message noun) {
    var kind = occurrences.getFirst().kind();
    if (occurrences.stream().anyMatch(occurrence -> !occurrence.kind().equals(kind))) {
      return Optional.empty();
    }
    var first = of(occurrences.getFirst().eId());
    var last = of(occurrences.getLast().eId());
    if (first.isEmpty()
        || last.isEmpty()
        || occurrences.stream().anyMatch(occurrence -> of(occurrence.eId()).isEmpty())) {
      return Optional.empty();
    }
    return Optional.of(
        Message.of("provision.run.positions")
            .with("count", occurrences.size())
            .with("first", Message.of("provision.ordinal.first").with("n", first.getAsInt()))
            .with("last", Message.of("provision.ordinal").with("n", last.getAsInt()))
            .with("kind", noun));
  }

  /**
   * Returns the short label of the outline row of the occurrence {@code eId} of {@code kind}, which
   * has no number. For example, "Art. 9, 2nd subpara." or "Art. 3(1), 2nd subpara.". Returns empty
   * if it has no position.
   */
  static Optional<Message> row(String eId, String kind) {
    var position = of(eId);
    if (position.isEmpty()) {
      return Optional.empty();
    }
    var said =
        Message.of("outline.row.position")
            .with("position", Message.of("provision.ordinal.short").with("n", position.getAsInt()))
            .with("kind", ProvisionKind.of(kind));
    var article = ARTICLE.matcher(eId);
    if (!article.find()) {
      return Optional.of(said);
    }
    var paragraph = PARAGRAPH.matcher(eId);
    return Optional.of(
        paragraph.find()
            ? Message.of("outline.row.paragraph")
                .with("article", article.group(1))
                .with("paragraph", paragraph.group(1))
                .with("position", said)
            : Message.of("outline.row.article")
                .with("article", article.group(1))
                .with("position", said));
  }
}
