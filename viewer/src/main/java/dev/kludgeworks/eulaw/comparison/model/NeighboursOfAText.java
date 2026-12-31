// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.comparison.model;

import static dev.kludgeworks.eulaw.content.AttributeNames.E_ID;
import static dev.kludgeworks.eulaw.content.AttributeNames.KIND;
import static dev.kludgeworks.eulaw.content.AttributeNames.V;
import static dev.kludgeworks.eulaw.content.ElementNames.NUM;
import static dev.kludgeworks.eulaw.content.ElementNames.T;

import dev.kludgeworks.eulaw.comparison.Difference.Sibling;
import dev.kludgeworks.eulaw.comparison.Difference.Tag;
import dev.kludgeworks.eulaw.content.Element;
import dev.kludgeworks.eulaw.content.Tagging;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jmolecules.ddd.annotation.ValueObject;
import org.springframework.stereotype.Service;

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

  /**
   * Makes the finder of neighbours.
   *
   * @param tags the rules of the tags of an occurrence
   */
  NeighboursOfAText(TagsOfAnOccurrence tags) {
    this.tags = tags;
  }

  /**
   * An occurrence the same in both texts.
   *
   * @param occurrence the occurrence, as the later text has it, with the occurrences in it
   * @param tags the tags on its own content, or the tags of the nearest enclosing occurrence
   */
  @ValueObject
  public record Neighbour(Element occurrence, List<Tag> tags) {
    public Neighbour {
      tags = List.copyOf(tags);
    }
  }

  /** Returns {@code occurrence} as a row cites it: its eId, kind and num. */
  public Sibling sibling(Element occurrence) {
    var eId = occurrence.attribute(E_ID);
    var kind = occurrence.attribute(KIND);
    var num = new StringBuilder();
    for (var child : occurrence.children()) {
      if (NUM.equals(child.name())) {
        said(child, num);
      }
    }
    return new Sibling(eId == null ? "" : eId, kind == null ? "" : kind, num.toString().strip());
  }

  private static void said(Element element, StringBuilder out) {
    var words = element.attribute(V);
    if (words != null && T.equals(element.name())) {
      out.append(words);
    }
    element.children().forEach(child -> said(child, out));
  }

  /**
   * Returns the occurrences {@code eIds} of {@code later}, by eId. An occurrence that {@code later}
   * does not have is not in the result.
   *
   * @param later the later text
   * @param tags the tags of the later text
   * @param eIds the eIds of the occurrences to find
   */
  public Map<String, Neighbour> of(Element later, Tagging tags, Set<String> eIds) {
    var occurrences = Occurrences.of(later, tags);
    var found = new HashMap<String, Neighbour>();
    for (var eId : eIds) {
      var occurrence = occurrences.get(eId);
      if (occurrence != null) {
        found.put(eId, new Neighbour(occurrence.element(), this.tags.of(occurrence, occurrences)));
      }
    }
    return found;
  }
}
