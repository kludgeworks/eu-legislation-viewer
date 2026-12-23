// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleForm;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Location;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Location.Found;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextOccurrences;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;
import org.springframework.core.annotation.Order;

/**
 * The rule point "which occurrences of a text is a place". The first rule that applies gives the
 * answer. A place that finds no occurrence, and that no occurrence of the text holds, has no
 * answer.
 */
@Kludgement(group = RuleGroup.PLACES, form = RuleForm.FIRST_OR_NONE)
public interface WhereAPlaceIs extends Rule<WhereAPlaceIs.Facts, Found> {

  /**
   * The facts that the rules read.
   *
   * @param walk how far the place goes in the text
   * @param role what the change did there. For example, a deletion.
   * @param text the occurrences of the text
   * @param deletedByItsAct the eIds of the deleted provisions that the text keeps, and that the act
   *     of the change deleted
   * @param live whether the text has a live provision with an eId ({@link TextTags#live}). It is
   *     asked only for an eId of {@code deletedByItsAct}.
   */
  @ValueObject
  record Facts(
      Walk walk,
      Amendment.Role role,
      TextOccurrences text,
      Set<String> deletedByItsAct,
      Predicate<String> live) {

    /**
     * Codes that may only frame what our eIds keep flat. Such a code is passed when no occurrence
     * has it.
     */
    private static final Set<String> FRAMES = Set.of("TIT", "CHA", "SCT", "SECTION", "SBS", "PRT");

    /**
     * Codes of an occurrence that our eIds do not always number. Where no occurrence has the
     * number, the location is in the occurrence found so far. {@code P} is a part of an annex in
     * some acts and a paragraph of a point in others.
     */
    private static final Set<String> WITHIN = Set.of("ALN", "PA", "P");

    public Facts {
      deletedByItsAct = Set.copyOf(deletedByItsAct);
    }

    /**
     * The facts for {@code location}, the place as Cellar codes it, in {@code text}.
     *
     * @param location the place, as Cellar codes it
     * @param role what the change did there
     * @param text the occurrences of the text
     * @param deletedByItsAct the eIds of the deleted provisions that the text keeps, and that the
     *     act of the change deleted
     * @param live whether the text has a live provision with an eId
     */
    public Facts(
        Location location,
        Amendment.Role role,
        TextOccurrences text,
        Set<String> deletedByItsAct,
        Predicate<String> live) {
      this(walk(location, text), role, text, deletedByItsAct, live);
    }

    /**
     * How far a location goes in a text: the viewer reads its codes from the outermost in, and
     * finds the occurrence of each code below the occurrence of the code before it. The rules tell
     * what the place is.
     */
    sealed interface Walk {

      /**
       * Each code found its occurrence.
       *
       * @param eIds the occurrence, or for a range of points each occurrence from the first to the
       *     last, in document order
       * @param within whether the location is finer than the occurrence: it ends in a part that the
       *     text does not number, for example a sentence
       */
      @ValueObject
      record Reached(List<String> eIds, boolean within) implements Walk {
        public Reached {
          eIds = List.copyOf(eIds);
        }
      }

      /**
       * A code found no occurrence: the text does not have the place.
       *
       * @param at the occurrence found so far. Empty if the first code found none.
       * @param outer the occurrence that {@code at} is in, if {@code at} is a frame such as a
       *     chapter. What follows a frame can be beside it. Else null.
       * @param names the names of the code in an eId. Empty if the viewer does not know the code.
       * @param number the number that found no occurrence. Null for a code that the viewer does not
       *     know, and for a range of points.
       */
      @ValueObject
      record Missing(String at, @Nullable String outer, List<String> names, @Nullable String number)
          implements Walk {
        public Missing {
          names = List.copyOf(names);
        }
      }

      /** A code found several occurrences, or nothing that a place can be in. */
      @ValueObject
      record DeadEnd() implements Walk {}
    }

    /** Returns how far {@code location} goes in {@code text}. */
    private static Walk walk(Location location, TextOccurrences text) {
      var tokens = location.tokens();
      var at = "";
      // The occurrence in which a frame, such as a chapter, was found. What follows the frame may
      // be beside it, not in it.
      String outer = null;
      var within = false;
      for (var i = 0; i < tokens.size(); i++) {
        var token = tokens.get(i);
        var next = i + 1 < tokens.size() ? tokens.get(i + 1) : null;
        var numbered = Location.isNumber(next);
        if (Location.FINER.contains(token)) {
          within = true;
          i += numbered ? 1 : 0;
          continue;
        }
        var names = Location.NAMES.get(token);
        if (names == null) {
          return new Walk.Missing(at, null, List.of(), null);
        }
        if (!numbered || next == null) {
          if (!token.equals("AN")) {
            within = true;
            continue;
          }
          var annex = text.annex();
          if (annex == null) {
            return new Walk.DeadEnd();
          }
          at = annex;
          continue;
        }
        i++;
        var number = Location.number(next);
        if (number.contains("-") && (token.equals("PO") || token.equals("PTA"))) {
          return range(text, at, outer, names, number, within);
        }
        var found = text.below(at, outer, names, number);
        // a numbered paragraph coded as a point
        if (found.isEmpty() && (token.equals("PO") || token.equals("PT")) && isDigits(number)) {
          found = text.below(at, outer, List.of("par"), number);
        }
        // a numbered point coded as a paragraph, for example a definition of an article
        if (found.isEmpty() && token.equals("PA") && text.has(at + "/pnt_" + number)) {
          found = List.of(at + "/pnt_" + number);
        }
        var in = at;
        outer = null;
        if (found.size() == 1) {
          at = found.getFirst();
          if (FRAMES.contains(token)) {
            outer = in;
          }
        } else if (found.size() > 1) {
          return new Walk.DeadEnd();
        } else if (!FRAMES.contains(token)) {
          // A frame that our eIds do not have is passed over.
          if (!WITHIN.contains(token)) {
            return new Walk.Missing(at, outer, names, number);
          }
          // A subparagraph or a paragraph that our occurrences do not number, for example one of a
          // point.
          within = true;
        }
      }
      return at.isEmpty() ? new Walk.DeadEnd() : new Walk.Reached(List.of(at), within);
    }

    /**
     * Returns how far a range of points goes, for example {@code 11.3.2-11.3.5}, below {@code at}:
     * each occurrence from its first point to its last. The text does not have the range if neither
     * end is there.
     */
    private static Walk range(
        TextOccurrences text,
        String at,
        @Nullable String outer,
        List<String> names,
        String number,
        boolean within) {
      var ends = number.split("-", 2);
      var first = text.below(at, outer, names, ends[0]);
      var last = text.below(at, outer, names, ends[1]);
      if (first.size() == 1 && last.size() == 1) {
        var eIds = text.eIds();
        return new Walk.Reached(
            eIds.subList(eIds.indexOf(first.getFirst()), eIds.indexOf(last.getFirst()) + 1),
            within);
      }
      return first.isEmpty() && last.isEmpty()
          ? new Walk.Missing(at, null, List.of(), null)
          : new Walk.DeadEnd();
    }

    private static boolean isDigits(String value) {
      return !value.isEmpty() && value.chars().allMatch(Character::isDigit);
    }
  }

  /**
   * A place is the occurrence of the text that it names. A part of an occurrence that the text does
   * not number, such as a subparagraph or a sentence, is in the occurrence that holds it. A range
   * of points is each occurrence from the first point to the last.
   *
   * <p>A text can keep a deleted provision and have a live provision with the same number. The two
   * have one eId. A live provision is a provision that is not a kept deletion and is not in one.
   * The place of the deletion or the repeal by the act that deleted the kept provision is the kept
   * provision. The place of each other change at that number is the live provision, also a change
   * of the same act. For example, the text of 752/1993 of 1 July 2004 keeps Article 10, deleted by
   * 1526/1998, and has the Article 10 that 1526/1998 inserted. The place of the deletion is the
   * kept Article 10, and the place of the insertion is the live one.
   *
   * <p>A place that finds no occurrence, or that finds more than one occurrence where it names one,
   * finds none.
   */
  @Kludgement(name = "a-place-is-the-occurrences-it-names")
  @Order(10)
  final class APlaceIsTheOccurrencesItNames implements WhereAPlaceIs {
    @Override
    public boolean supports(Facts facts) {
      return facts.walk() instanceof Facts.Walk.Reached;
    }

    @Override
    public Found answer(Facts facts) {
      var reached = (Facts.Walk.Reached) facts.walk();
      var kept =
          reached.eIds().stream()
              .filter(eId ->
                  facts.role().removes()
                      && facts.deletedByItsAct().contains(eId)
                      && facts.live().test(eId))
              .collect(Collectors.toUnmodifiableSet());
      return new Found(reached.eIds(), reached.within(), kept);
    }
  }

  /**
   * A place that the text does not have is in the occurrence that holds it. For example, a point
   * 4.1.3.4 is in point 4.1.3.
   *
   * <p>An act can insert an occurrence after the occurrence of the same number, with a letter after
   * the number. Such an occurrence is at the occurrence of the number alone. For example, an
   * Article 18a is at Article 18.
   *
   * <p>If the text has no such occurrence, the place is in no occurrence. The occurrence that holds
   * the place is the nearest one: the point that holds a point, else the occurrence of the codes
   * before it.
   */
  @Kludgement(name = "a-place-the-text-does-not-have")
  @Order(20)
  final class APlaceTheTextDoesNotHave implements WhereAPlaceIs {
    @Override
    public boolean supports(Facts facts) {
      return holder(facts).isPresent();
    }

    @Override
    public Found answer(Facts facts) {
      return new Found(List.of(holder(facts).orElseThrow()), true);
    }

    /** Returns the occurrence that holds the place, if the walk stopped at a missing code. */
    private static Optional<String> holder(Facts facts) {
      if (!(facts.walk() instanceof Facts.Walk.Missing missing)) {
        return Optional.empty();
      }
      var text = facts.text();
      var number = missing.number();
      List<String> found = List.of();
      if (number != null) {
        for (var upper = upper(number); upper != null && found.isEmpty(); upper = upper(upper)) {
          found = text.below(missing.at(), missing.outer(), missing.names(), upper);
        }
        var alone = withoutLetters(number);
        if (found.isEmpty() && !alone.equals(number)) {
          found = text.below(missing.at(), missing.outer(), missing.names(), alone);
        }
      }
      var holder = found.size() == 1 ? found.getFirst() : missing.at();
      return holder.isEmpty() ? Optional.empty() : Optional.of(holder);
    }

    /**
     * Returns the number of the point that holds the point numbered {@code number}, or null if the
     * number has no dot. For example, 4.1.3 for 4.1.3.4.
     */
    private static @Nullable String upper(String number) {
      var dot = number.lastIndexOf('.');
      return dot > 0 ? number.substring(0, dot) : null;
    }

    /**
     * Returns {@code number} without the letters after it. For example, 18 for 18a. Returns {@code
     * number} as it is if it does not start with a digit, or if it has no letter after it.
     */
    private static String withoutLetters(String number) {
      var end = number.length();
      while (end > 0 && Character.isLetter(number.charAt(end - 1))) {
        end--;
      }
      var digits = number.substring(0, end);
      return end > 0 && digits.chars().allMatch(Character::isDigit) ? digits : number;
    }
  }
}
