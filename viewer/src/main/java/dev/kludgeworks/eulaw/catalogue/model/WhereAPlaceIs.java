// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.catalogue.model;

import dev.kludgeworks.eulaw.catalogue.Amendment;
import dev.kludgeworks.eulaw.catalogue.Location;
import dev.kludgeworks.eulaw.catalogue.Location.Found;
import dev.kludgeworks.eulaw.catalogue.LocationCode;
import dev.kludgeworks.eulaw.catalogue.TextOccurrences;
import dev.kludgeworks.eulaw.catalogue.TextTags;
import dev.kludgeworks.eulaw.content.EIdName;
import dev.kludgeworks.eulaw.rules.Rule;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * Which occurrences of a text is a place. The first rule that applies gives the answer: {@link
 * APlaceIsTheOccurrencesItNames}, then {@link APlaceTheTextDoesNotHave}. A place that finds no
 * occurrence, and that no occurrence of the text holds, has no answer. Each rule reads how far the
 * place goes in the text ({@link Walk#of}).
 */
public final class WhereAPlaceIs {

  private WhereAPlaceIs() {}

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
    Reached {
      eIds = List.copyOf(eIds);
    }
  }

  /**
   * A code found no occurrence: the text does not have the place.
   *
   * @param at the occurrence found so far. Empty if the first code found none.
   * @param outer the occurrence that {@code at} is in, if {@code at} is a frame such as a chapter.
   *     What follows a frame can be beside it. Else null.
   * @param names the names of the code in an eId. Empty if the viewer does not know the code.
   * @param number the number that found no occurrence. Null for a code that the viewer does not
   *     know, and for a range of points.
   */
  @ValueObject
  record Missing(String at, @Nullable String outer, List<EIdName> names, @Nullable String number)
      implements Walk {
    Missing {
      names = List.copyOf(names);
    }
  }

  /** A code found several occurrences, or nothing that a place can be in. */
  @ValueObject
  record DeadEnd() implements Walk {}

  /**
   * How far a location goes in a text: the viewer reads its codes from the outermost in, and finds
   * the occurrence of each code below the occurrence of the code before it. The rules tell what the
   * place is.
   */
  sealed interface Walk {

    /**
     * Codes that may only frame what our eIds keep flat. Such a code is passed when no occurrence
     * has it.
     */
    Set<LocationCode> FRAMES =
        Set.of(
            LocationCode.TIT,
            LocationCode.CHA,
            LocationCode.SCT,
            LocationCode.SECTION,
            LocationCode.SBS,
            LocationCode.PRT);

    /**
     * Codes of an occurrence that our eIds do not always number. Where no occurrence has the
     * number, the location is in the occurrence found so far. {@code P} is a part of an annex in
     * some acts and a paragraph of a point in others.
     */
    Set<LocationCode> WITHIN = Set.of(LocationCode.ALN, LocationCode.PA, LocationCode.P);

    /** Returns how far {@code location} goes in {@code text}: a fact that each rule reads. */
    static Walk of(Location location, TextOccurrences text) {
      var tokens = location.tokens();
      var at = "";
      String outer = null;
      var within = false;
      var i = 0;
      while (i < tokens.size()) {
        var code = LocationCode.of(tokens.get(i));
        var next = i + 1 < tokens.size() ? tokens.get(i + 1) : null;
        var numbered = Location.isNumber(next);
        if (code == null) {
          return new Missing(at, null, List.of(), null);
        }
        if (code.finer()) {
          within = true;
          i += numbered ? 2 : 1;
          continue;
        }
        var names = code.names();
        if (!numbered || next == null) {
          if (code != LocationCode.AN) {
            within = true;
            i++;
            continue;
          }
          var annex = text.annex();
          if (annex == null) {
            return new DeadEnd();
          }
          at = annex;
          i++;
          continue;
        }
        i += 2;
        var number = Location.number(next);
        if (number.contains("-") && (code == LocationCode.PO || code == LocationCode.PTA)) {
          return range(text, at, outer, names, number, within);
        }
        var found = text.below(at, outer, names, number);
        // a numbered paragraph coded as a point
        if (found.isEmpty()
            && (code == LocationCode.PO || code == LocationCode.PT)
            && isDigits(number)) {
          found = text.below(at, outer, List.of(EIdName.PARAGRAPH), number);
        }
        // a numbered point coded as a paragraph, for example a definition of an article
        if (found.isEmpty() && code == LocationCode.PA) {
          var point = at + "/" + EIdName.POINT.numbered(number);
          if (text.has(point)) {
            found = List.of(point);
          }
        }
        outer = outerAfter(code, found, at);
        if (found.size() == 1) {
          at = found.getFirst();
        } else if (found.size() > 1) {
          return new DeadEnd();
        } else if (!FRAMES.contains(code)) {
          // A frame that our eIds do not have is passed over.
          if (!WITHIN.contains(code)) {
            return new Missing(at, outer, names, number);
          }
          // A subparagraph or a paragraph that our occurrences do not number, for example one of a
          // point.
          within = true;
        }
      }
      return at.isEmpty() ? new DeadEnd() : new Reached(List.of(at), within);
    }

    /** Returns the place around the next one: {@code at}, if {@code code} found a frame in it. */
    private static @Nullable String outerAfter(LocationCode code, List<String> found, String at) {
      return found.size() == 1 && FRAMES.contains(code) ? at : null;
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
        List<EIdName> names,
        String number,
        boolean within) {
      var ends = number.split("-", 2);
      var first = text.below(at, outer, names, ends[0]);
      var last = text.below(at, outer, names, ends[1]);
      if (first.size() == 1 && last.size() == 1) {
        var eIds = text.eIds();
        return new Reached(
            eIds.subList(eIds.indexOf(first.getFirst()), eIds.indexOf(last.getFirst()) + 1),
            within);
      }
      return first.isEmpty() && last.isEmpty()
          ? new Missing(at, null, List.of(), null)
          : new DeadEnd();
    }

    private static boolean isDigits(String value) {
      return !value.isEmpty() && value.chars().allMatch(Character::isDigit);
    }
  }

  /**
   * A kept deletion and a live provision with the same number have one eId.
   *
   * {@snippet
   *  lang="properties" file="catalogue/places.feature" region="a-place-is-the-occurrences-it-names"
   * }
   *
   * @param walk how far the place goes in the text ({@link Walk#of})
   * @param role what the change did there. For example, a deletion.
   * @param deletedByItsAct the eIds of the deleted provisions that the text keeps, and that the act
   *     of the change deleted
   * @param live whether the text has a live provision with an eId ({@link TextTags#live}). It is
   *     asked only for an eId of {@code deletedByItsAct}.
   */
  record APlaceIsTheOccurrencesItNames(
      Walk walk, Amendment.Role role, Set<String> deletedByItsAct, Predicate<String> live)
      implements Rule<Optional<Found>> {

    APlaceIsTheOccurrencesItNames {
      deletedByItsAct = Set.copyOf(deletedByItsAct);
    }

    @Override
    public Optional<Found> answer() {
      if (!(walk instanceof Reached reached)) {
        return Optional.empty();
      }
      var kept =
          reached.eIds().stream()
              .filter(eId -> role.removes() && deletedByItsAct.contains(eId) && live.test(eId))
              .collect(Collectors.toUnmodifiableSet());
      return Optional.of(new Found(reached.eIds(), reached.within(), kept));
    }
  }

  /**
   * The occurrence that holds the place is the nearest one: the point that holds a point, else the
   * occurrence of the codes before it.
   *
   * {@snippet
   *  lang="properties" file="catalogue/places.feature" region="a-place-the-text-does-not-have"}
   *
   * @param walk how far the place goes in the text ({@link Walk#of})
   */
  record APlaceTheTextDoesNotHave(Walk walk, TextOccurrences text)
      implements Rule<Optional<Found>> {

    @Override
    public Optional<Found> answer() {
      return holder().map(holder -> new Found(List.of(holder), true));
    }

    /** Returns the occurrence that holds the place, if the walk stopped at a missing code. */
    private Optional<String> holder() {
      if (!(walk instanceof Missing missing)) {
        return Optional.empty();
      }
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
