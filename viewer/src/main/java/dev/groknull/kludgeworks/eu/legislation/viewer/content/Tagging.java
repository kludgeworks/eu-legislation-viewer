// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.content;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * The tags of a text, by the part of the text that each tag is on. Each tag of the text is in one
 * of the four parts. In each part, each tag is there one time, in the order of the text.
 *
 * @param occurrences the own tags of each occurrence of the text that has an eId, by its eId: the
 *     tags on the occurrence and on its parts that have no eId. Each tag tells the part that it is
 *     on ({@link Tag.On}). The tags of an occurrence in it are not its own tags. A kept deletion
 *     that holds an occurrence is not a part of it. An occurrence without tags is left out.
 * @param deletedOccurrences the tags of the kept deletions that hold occurrences, by the eId of
 *     each outermost occurrence in them. These are the tags of the act that deleted the occurrence.
 *     For example, the text of 2015/1998 of 22 March 2026 keeps point 6.1.3 of its annex, deleted
 *     by 2019/103.
 * @param title the tags in the title of the act
 * @param elsewhere the other tags of the text: the tags in a part that is not an occurrence and not
 *     the title, for example a deleted footnote or the conclusions, and the tags in an occurrence
 *     that a kept deletion holds
 * @param tags the tags of each occurrence, by its eId ({@link #tagsOf(String)}): its own tags, each
 *     act and modification one time, else the tags from an occurrence that holds it. An occurrence
 *     without tags is left out.
 * @param outsideTables the tags of each occurrence with the tags in its tables not counted, by its
 *     eId ({@link #tagsOutsideTables}). An occurrence without such tags is left out.
 */
@ValueObject
public record Tagging(
    Map<String, List<Tag>> occurrences,
    Map<String, List<Tag>> deletedOccurrences,
    List<Tag> title,
    List<Tag> elsewhere,
    Map<String, TagsOf> tags,
    Map<String, TagsOf> outsideTables) {

  public Tagging {
    occurrences = Map.copyOf(copy(occurrences));
    deletedOccurrences = Map.copyOf(copy(deletedOccurrences));
    title = List.copyOf(title);
    elsewhere = List.copyOf(elsewhere);
    tags = Map.copyOf(tags);
    outsideTables = Map.copyOf(outsideTables);
  }

  /**
   * The tags of an occurrence, and the occurrence that they are on.
   *
   * @param tags the tags, each once and in the order of the text. Empty if the occurrence has none.
   * @param takenFrom the eId of the occurrence that holds it and that the tags are on. Null for the
   *     own tags of the occurrence, and for no tags.
   */
  @ValueObject
  public record TagsOf(List<Tag> tags, @Nullable String takenFrom) {
    public TagsOf {
      tags = List.copyOf(tags);
    }
  }

  private static final TagsOf NONE = new TagsOf(List.of(), null);

  /** Returns the tagging of a text that has no tags. */
  public static Tagging none() {
    return new Tagging(Map.of(), Map.of(), List.of(), List.of(), Map.of(), Map.of());
  }

  /**
   * Returns the tags of the occurrence {@code eId}, as {@code TheTagsOfAText.of} gave them: its own
   * tags, each act and modification one time, in order, else the tags from an occurrence that holds
   * it. Empty if it has none.
   */
  public TagsOf tagsOf(String eId) {
    return tags.getOrDefault(eId, NONE);
  }

  /**
   * Returns the tags of the occurrence {@code eId} with the tags in its tables not counted, as
   * {@code TheTagsOfAText.of} gave them. For example, a comparison that compares the tables of an
   * occurrence by their rows takes the tags in the tables as tags of the rows, not of the
   * occurrence.
   */
  public TagsOf tagsOutsideTables(String eId) {
    return outsideTables.getOrDefault(eId, NONE);
  }

  private static Map<String, List<Tag>> copy(Map<String, List<Tag>> tags) {
    return tags.entrySet().stream()
        .collect(
            Collectors.toUnmodifiableMap(Map.Entry::getKey, each -> List.copyOf(each.getValue())));
  }
}
