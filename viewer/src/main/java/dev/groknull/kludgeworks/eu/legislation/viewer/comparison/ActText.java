// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * The text of the page of an act: the later text with each change in its position, and the change
 * that each sign in it stands for, in the order of the text.
 *
 * <p>{@link ChangesInPosition} gives each change a number, {@code change="<n>"}, and the page
 * writes a sign {@code change-<n>} at it. The signs are in the order of the text. A sign of a
 * change that counts also has its step: 1 for the first change that counts in the text, up to
 * {@link ActPage#count()}.
 *
 * <p>Null-marked here: it is built with {@link ChangesInPosition}, apart from the module's base
 * types.
 *
 * @param element the later text, with the changes in their position. It is the plain later text
 *     when the page has no changes.
 * @param signs the sign of each change, in the order of the text
 */
@NullMarked
@ValueObject
public record ActText(Element element, List<Sign> signs) {

  public ActText {
    signs = List.copyOf(signs);
  }

  /**
   * The sign at one change.
   *
   * @param number the number of the change in the text, as {@code change-<n>} names it
   * @param change the change
   * @param step its step among the changes that count, from 1, or null if it does not count
   */
  public record Sign(int number, ActPage.Change change, @Nullable Integer step) {

    /** Returns whether the change counts: the selected act made it. */
    public boolean counts() {
      return step != null;
    }

    /** Returns the acts that made the change, in their order. Empty if none is known. */
    public List<ActPage.Reference> acts() {
      return change.madeBy().stream().map(ActPage.ByAct::reference).distinct().toList();
    }

    /**
     * Returns the acts of which one made the change, when the data does not tell which. Empty if
     * the acts that made it are known.
     */
    public List<ActPage.Reference> possibleActs() {
      return change.oneOf().stream().map(ActPage.ByAct::reference).distinct().toList();
    }

    /**
     * Returns the days from which the change applies where they are not the day of the act that
     * made it, the first day first. Empty if the change applies from the day of its act.
     */
    public List<LocalDate> differentDays() {
      return change.madeBy().stream()
          .map(ActPage.ByAct::differentDay)
          .filter(Objects::nonNull)
          .distinct()
          .sorted()
          .toList();
    }
  }

  /**
   * Returns the text of a page: {@code later} with {@code changes} in their position, and their
   * signs. {@code earlier} is the earlier text of the page, or null if it has none.
   */
  public static ActText of(@Nullable Element earlier, Element later, List<ActPage.Change> changes) {
    if (earlier == null || changes.isEmpty()) {
      return new ActText(later, List.of());
    }
    var element =
        ChangesInPosition.of(
            earlier, later, changes.stream().map(ActPage.Change::difference).toList());
    var signs = new ArrayList<Sign>();
    var step = 0;
    for (var number : numbers(element)) {
      var change = changes.get(number - 1);
      signs.add(new Sign(number, change, change.counts() ? ++step : null));
    }
    if (signs.size() != changes.size()) {
      throw new IllegalStateException(
          signs.size() + " signs in the text for " + changes.size() + " changes");
    }
    return new ActText(element, signs);
  }

  /** Returns the sign of the change with {@code number}, or empty if the text has none. */
  public Optional<Sign> sign(int number) {
    return signs.stream().filter(sign -> sign.number() == number).findFirst();
  }

  /** Returns the sign of the first change that counts, or empty if no change counts. */
  public Optional<Sign> first() {
    return signs.stream().filter(Sign::counts).findFirst();
  }

  /** Returns the numbers of the changes in the order of the text. */
  private static List<Integer> numbers(Element root) {
    var found = new ArrayList<Integer>();
    var stack = new ArrayDeque<Element>();
    stack.push(root);
    while (!stack.isEmpty()) {
      var element = stack.pop();
      var number = element.attribute("change");
      if (number != null) {
        found.add(Integer.parseInt(number));
      }
      var children = element.children();
      for (var at = children.size() - 1; at >= 0; at--) {
        stack.push(children.get(at));
      }
    }
    return found;
  }
}
