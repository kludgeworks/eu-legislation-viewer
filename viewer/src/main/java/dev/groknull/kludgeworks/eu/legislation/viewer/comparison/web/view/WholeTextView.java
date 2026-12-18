// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView.Shown;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/**
 * Where each shown difference stands in the Whole text view of a comparison. The view shows every
 * provision of the later text as it reads, and each shown difference with its edits in place.
 *
 * <ul>
 *   <li>A changed provision has its own content with its edits, then the occurrences in it ({@link
 *       #inside}). These occurrences can also differ.
 *   <li>An inserted provision is one insertion, as a whole.
 *   <li>The later text does not have a deleted provision. The deleted provision stands where the
 *       comparison places it ({@link Difference.Where#stands}): where it stood in the earlier text.
 *       One that stands at the end of the text, or beside an occurrence that the later text does
 *       not have, goes at the end ({@link #last}).
 * </ul>
 */
public final class WholeTextView {
  private final Element later;
  private final Map<String, Shown> at = new HashMap<>();
  private final Map<String, List<Shown>> before = new HashMap<>();
  private final Map<String, List<Shown>> after = new HashMap<>();
  private final List<Shown> last = new ArrayList<>();

  private WholeTextView(Element later) {
    this.later = later;
  }

  /** Returns where each difference of {@code shown} stands in the later text {@code later}. */
  public static WholeTextView of(Element later, List<Shown> shown) {
    var occurrences =
        all(later).map(WholeTextView::eId).filter(Objects::nonNull).collect(Collectors.toSet());
    var view = new WholeTextView(later);
    for (var each : shown) {
      var difference = each.difference();
      if (difference.kind() != Kind.DELETED) {
        view.at.put(difference.eId(), each);
        continue;
      }
      var stands = difference.where().stands();
      if (stands == null || !occurrences.contains(stands.eId())) {
        view.last.add(each);
      } else {
        (stands.after() ? view.after : view.before)
            .computeIfAbsent(stands.eId(), eId -> new ArrayList<>())
            .add(each);
      }
    }
    return view;
  }

  /** Returns the later text. */
  public Element later() {
    return later;
  }

  /**
   * Returns the eIds of the occurrences that the view writes in another way: each occurrence that
   * differs, or that a deleted difference stands before or after.
   */
  public Set<String> hooked() {
    return Stream.of(at.keySet(), before.keySet(), after.keySet())
        .flatMap(Set::stream)
        .collect(Collectors.toUnmodifiableSet());
  }

  /**
   * Returns the changed or inserted difference at the occurrence {@code eId}. Returns null if the
   * occurrence is the same in both texts.
   */
  public @Nullable Shown at(String eId) {
    return at.get(eId);
  }

  /** Returns the deleted differences that stand before the occurrence {@code eId}, in order. */
  public List<Shown> before(String eId) {
    return List.copyOf(before.getOrDefault(eId, List.of()));
  }

  /** Returns the deleted differences that stand after the occurrence {@code eId}, in order. */
  public List<Shown> after(String eId) {
    return List.copyOf(after.getOrDefault(eId, List.of()));
  }

  /**
   * Returns the deleted differences that stand at the end of the text, in order. These are the ones
   * with no place, and the ones beside an occurrence that the later text does not have.
   */
  public List<Shown> last() {
    return List.copyOf(last);
  }

  /**
   * Returns the outermost occurrences in {@code occurrence}, in the order of the text. These are
   * the occurrences in it that are not inside another occurrence in it.
   */
  public static List<Element> inside(Element occurrence) {
    var occurrences = new ArrayList<Element>();
    for (var child : occurrence.children()) {
      outermost(child, occurrences);
    }
    return List.copyOf(occurrences);
  }

  private static void outermost(Element element, List<Element> occurrences) {
    if (eId(element) != null) {
      occurrences.add(element);
      return;
    }
    for (var child : element.children()) {
      outermost(child, occurrences);
    }
  }

  private static Stream<Element> all(Element element) {
    return Stream.concat(
        Stream.of(element), element.children().stream().flatMap(WholeTextView::all));
  }

  private static @Nullable String eId(Element element) {
    return element.name().equals("occurrence") ? element.attribute("eId") : null;
  }
}
