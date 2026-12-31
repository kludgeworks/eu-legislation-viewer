// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.catalogue;

import dev.kludgeworks.eulaw.content.EIdName;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * The occurrences of one text, by their eIds, made ready to find {@link Location locations} among
 * them. To find many locations in one text, make it one time.
 *
 * <p>Each code of a location is one level down, to the one occurrence below that has its number
 * ({@code Places}). A child is tried before any further descendant. This is necessary because the
 * frames of our eIds differ from those of Cellar. Our eIds keep some frames flat, and add others,
 * such as the levels of an annex. For example, a chapter of an annex can be a point beside its own
 * points, such as {@code anx/pnt_3} and {@code anx/pnt_3.0.1}. Or the chapter is not there at all.
 */
public final class TextOccurrences {

  private final List<String> eIds;
  private final Set<String> all;

  /**
   * The occurrences by the last segment of their eIds in lower case, each list in the order of the
   * eIds.
   */
  private final Map<String, List<String>> bySegment = new HashMap<>();

  private final @Nullable String annex;

  private TextOccurrences(List<String> eIds) {
    this.eIds = List.copyOf(eIds);
    this.all = new HashSet<>(eIds);
    var named = new HashMap<String, List<String>>();
    for (var occurrence : all.stream().sorted().toList()) {
      named
          .computeIfAbsent(
              occurrence.substring(occurrence.lastIndexOf('/') + 1).toLowerCase(Locale.ROOT),
              segment -> new ArrayList<>())
          .add(occurrence);
    }
    named.forEach((segment, occurrences) -> bySegment.put(segment, List.copyOf(occurrences)));
    var annexes =
        eIds.stream().filter(e -> EIdName.ANNEX.names(e) && !e.contains("/")).distinct().toList();
    this.annex = annexes.size() == 1 ? annexes.getFirst() : null;
  }

  /** Returns the occurrences of a text, {@code eIds} in document order. */
  public static TextOccurrences of(List<String> eIds) {
    return new TextOccurrences(eIds);
  }

  /**
   * Returns whether the numbered point {@code holder} of an annex holds the occurrence {@code eId}
   * by its number, where the text has the two beside each other. Some annexes keep a chapter flat:
   * the chapter is a point with only its heading, and its points and its attachments come after it.
   * A point numbered 3 holds:
   *
   * <ul>
   *   <li>the points beside it whose numbers start with "3.", for example {@code anx/pnt_3.0.1}
   *   <li>the attachments beside it whose numbers start with "3-", for example {@code
   *       anx/level_ATTACHMENT-3-B}
   *   <li>the occurrences in these, for example {@code anx/pnt_3.1.3/pnt_a}
   * </ul>
   *
   * <p>It does not hold itself, and it does not hold the occurrences below it, which are in it by
   * their eIds.
   */
  public static boolean holds(String holder, String eId) {
    var slash = holder.lastIndexOf('/');
    var segment = holder.substring(slash + 1);
    var prefix = holder.substring(0, slash + 1);
    if (!segment.startsWith(EIdName.POINT.prefix()) || !eId.startsWith(prefix)) {
      return false;
    }
    var number = segment.substring(EIdName.POINT.prefix().length());
    var rest = eId.substring(prefix.length());
    var end = rest.indexOf('/');
    var beside = end < 0 ? rest : rest.substring(0, end);
    return beside.startsWith(EIdName.POINT.numbered(number + "."))
        || beside.startsWith(EIdName.LEVEL_ATTACHMENT.numbered(number + "-"));
  }

  /** Returns whether the text has the occurrence {@code eId}. */
  public boolean has(String eId) {
    return all.contains(eId);
  }

  /** Returns the eIds of the occurrences, in document order. */
  public List<String> eIds() {
    return eIds;
  }

  /** Returns the eId of the one annex of the text, or null if it has none or more than one. */
  public @Nullable String annex() {
    return annex;
  }

  /**
   * Returns the occurrences named {@code names} and {@code number} below {@code at}. If there are
   * none, and {@code at} is a frame, returns those below {@code outer}, the occurrence that the
   * frame is in.
   */
  public List<String> below(String at, @Nullable String outer, List<EIdName> names, String number) {
    var found = below(at, names, number);
    return found.isEmpty() && outer != null ? below(outer, names, number) : found;
  }

  /**
   * Returns the occurrences named {@code names} and {@code number} below {@code at}. These are its
   * children if there are any, or else any of its descendants. The first name that an occurrence
   * has decides. An occurrence that has the number in the same case is tried first, because Cellar
   * and our eIds do not always agree on the case: Cellar writes {@code IXA} and {@code C)} where
   * our eIds have {@code IXa} and {@code c}.
   */
  private List<String> below(String at, List<EIdName> names, String number) {
    var prefix = at.isEmpty() ? "" : at + "/";
    var segments = names.stream().map(name -> name.numbered(number)).toList();
    for (var children : List.of(true, false)) {
      for (var exact : List.of(true, false)) {
        for (var segment : segments) {
          var found =
              named(segment).stream()
                  .filter(occurrence -> occurrence.startsWith(prefix))
                  .filter(occurrence -> !children || occurrence.indexOf('/', prefix.length()) < 0)
                  .filter(occurrence ->
                      !exact
                          || occurrence.substring(occurrence.lastIndexOf('/') + 1).equals(segment))
                  .toList();
          if (!found.isEmpty()) {
            return found;
          }
        }
      }
    }
    return List.of();
  }

  /**
   * Returns the occurrences whose eIds end with the segment {@code segment}, in any case, sorted by
   * their eIds.
   */
  private List<String> named(String segment) {
    return bySegment.getOrDefault(segment.toLowerCase(Locale.ROOT), List.of());
  }
}
