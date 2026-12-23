// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Sibling;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Tag;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TheTagsOfAText;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jmolecules.ddd.annotation.Service;

/**
 * Finds the neighbours of the differences of a comparison, as the Synopsis shows them. A neighbour
 * is an occurrence near a difference that is the same in both texts.
 *
 * <p>Each neighbour is the occurrence as the later text has it, with its tags, found as for each
 * occurrence ({@link TagsOfAnOccurrence#of(Occurrences.Occurrence, Occurrences)}).
 */
@Service
public final class NeighboursOfAText {
  private final TagsOfAnOccurrence tags;
  private final TheTagsOfAText tagging;

  /**
   * Makes the finder of neighbours.
   *
   * @param tags the rules of the tags of an occurrence
   * @param tagging the reader of the tags of a text
   */
  NeighboursOfAText(TagsOfAnOccurrence tags, TheTagsOfAText tagging) {
    this.tags = tags;
    this.tagging = tagging;
  }

  /**
   * An occurrence the same in both texts.
   *
   * @param occurrence the occurrence, as the later text has it, with the occurrences in it
   * @param tags the tags on its own content, or the tags of the nearest enclosing occurrence
   */
  public record Neighbour(Element occurrence, List<Tag> tags) {
    public Neighbour {
      tags = List.copyOf(tags);
    }
  }

  /** Returns {@code occurrence} as a row cites it: its eId, kind and num. */
  public Sibling sibling(Element occurrence) {
    var eId = occurrence.attribute("eId");
    var kind = occurrence.attribute("kind");
    var num = new StringBuilder();
    for (var child : occurrence.children()) {
      if (child.name().equals("num")) {
        said(child, num);
      }
    }
    return new Sibling(eId == null ? "" : eId, kind == null ? "" : kind, num.toString().strip());
  }

  private static void said(Element element, StringBuilder out) {
    var words = element.attribute("v");
    if (element.name().equals("t") && words != null) {
      out.append(words);
    }
    element.children().forEach(child -> said(child, out));
  }

  /**
   * Returns the occurrences {@code eIds} of {@code later}, by eId. An occurrence that {@code later}
   * does not have is not in the result.
   */
  public Map<String, Neighbour> of(Element later, Set<String> eIds) {
    var occurrences = Occurrences.of(later, tagging.of(later));
    var found = new HashMap<String, Neighbour>();
    for (var eId : eIds) {
      var occurrence = occurrences.get(eId);
      if (occurrence != null) {
        found.put(eId, new Neighbour(occurrence.element(), tags.of(occurrence, occurrences)));
      }
    }
    return found;
  }
}
