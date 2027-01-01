// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.comparison;

import dev.kludgeworks.eulaw.content.Element;
import dev.kludgeworks.eulaw.content.MarkAttribute;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * The text of the page of an act: the later text with each change in its position, and the change
 * that each sign in it stands for, in the order of the text.
 *
 * <p>The placing gives each change a number, {@code change="<n>"}, and the page writes a sign
 * {@code change-<n>} at it. A sign of a change that counts also has its step: 1 for the first
 * change that counts in the text, and one more for each next one.
 *
 * @param element the later text, with the changes in their position. It is the plain later text
 *     when the page has no changes.
 * @param signs the sign of each change, in the order of the text
 * @param <C> the change of the page
 */
@ValueObject
public record ActText<C extends ActText.Counted>(Element element, List<Sign<C>> signs) {

  public ActText {
    signs = List.copyOf(signs);
  }

  /** A change that the text places, and whether it counts: the selected act made it. */
  public interface Counted {
    Difference difference();

    boolean counts();
  }

  /**
   * The sign at one change.
   *
   * @param number the number of the change in the text, as {@code change-<n>} names it
   * @param step its step among the changes that count, from 1, or null if it does not count
   * @param <C> the change of the page
   */
  @ValueObject
  public record Sign<C>(int number, C change, @Nullable Integer step) {

    public boolean counts() {
      return step != null;
    }
  }

  /** Puts the differences in the later text. */
  @FunctionalInterface
  public interface Placing {
    Element of(Element earlier, Element later, List<Difference> differences);
  }

  /**
   * Returns the text of a page: {@code later} with {@code changes} in their position, and their
   * signs. {@code earlier} is the earlier text of the page, or null if it has none.
   */
  public static <C extends Counted> ActText<C> of(
      @Nullable Element earlier, Element later, List<C> changes, Placing placing) {
    if (earlier == null || changes.isEmpty()) {
      return new ActText<>(later, List.of());
    }
    var element = placing.of(earlier, later, changes.stream().map(Counted::difference).toList());
    var signs = new ArrayList<Sign<C>>();
    var step = 0;
    for (var number : numbers(element)) {
      var change = changes.get(number - 1);
      signs.add(new Sign<>(number, change, change.counts() ? ++step : null));
    }
    if (signs.size() != changes.size()) {
      throw new IllegalStateException(
          signs.size() + " signs in the text for " + changes.size() + " changes");
    }
    return new ActText<>(element, signs);
  }

  /** Returns the sign of the change with {@code number}, or empty if the text has none. */
  public Optional<Sign<C>> sign(int number) {
    return signs.stream().filter(sign -> sign.number() == number).findFirst();
  }

  /** Returns the sign of the first change that counts, or empty if no change counts. */
  public Optional<Sign<C>> first() {
    return signs.stream().filter(Sign::counts).findFirst();
  }

  private static List<Integer> numbers(Element root) {
    var found = new ArrayList<Integer>();
    var stack = new ArrayDeque<Element>();
    stack.addFirst(root);
    while (!stack.isEmpty()) {
      var element = stack.removeFirst();
      var number = element.attribute(MarkAttribute.CHANGE);
      if (number != null) {
        found.add(Integer.valueOf(number));
      }
      var children = element.children();
      for (var at = children.size() - 1; at >= 0; at--) {
        stack.addFirst(children.get(at));
      }
    }
    return found;
  }
}
