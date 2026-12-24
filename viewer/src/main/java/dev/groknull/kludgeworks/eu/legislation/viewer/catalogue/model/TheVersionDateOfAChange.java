// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Location;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;
import org.springframework.core.annotation.Order;

/**
 * The rule point "the version date of a change". The version date of a change is the first day of
 * the first version whose text newly tags the changed place with the amending act. An occurrence
 * tags the place if it is an occurrence of the place, or an occurrence in it. A deleted occurrence
 * that the text keeps at the place, deleted by the amending act, also tags the place: 2022/1190
 * deletes Article 48(9) of 2018/1862, and the text of 1 August 2022 keeps the paragraph, deleted by
 * 2022/1190. The first rule that applies gives the answer: the version date, which has no version
 * if no version includes the amending act, or empty if the texts that are built do not tell it.
 */
@Kludgement(group = RuleGroup.THE_TEXT_AND_THE_LAW_ON_A_DAY, name = "the-version-date-of-a-change")
public interface TheVersionDateOfAChange
    extends Rule<TheVersionDateOfAChange.Facts, Optional<VersionDate>> {

  /**
   * The facts that the rules read: what the texts of the versions tell, in the order of the
   * versions ({@link #of}).
   *
   * @param notBuilt whether a version has no built text before the first version that newly tags
   *     the place
   * @param placeDate the day that Cellar gives for the place, or null if it gives none
   * @param newly the versions whose text newly tags the place, in order
   * @param around the first version that tags an occurrence around the place, or null if none does
   * @param included whether a version includes the amending act
   */
  @ValueObject
  record Facts(
      boolean notBuilt,
      @Nullable LocalDate placeDate,
      List<Version> newly,
      @Nullable Version around,
      BooleanSupplier included) {
    public Facts {
      newly = List.copyOf(newly);
    }

    /**
     * Returns the facts of the change {@code place} of {@code amending}, from the texts of the
     * versions.
     *
     * @param versions the versions of the act in the language, in order
     * @param texts the tags of the texts that are built, by version
     * @param places the place of the change in the text of each version that is built and that has
     *     it ({@link PlacesOfAText#place}), by version
     * @param includes whether a version includes {@code amending}
     */
    static Facts of(
        ActIdentifier amending,
        Amendment place,
        List<Version> versions,
        Map<Version, TextTags> texts,
        Map<Version, Location.Found> places,
        Predicate<Version> includes) {
      Version around = null;
      var newly = new ArrayList<Version>();
      Set<String> before = Set.of();
      var notBuilt = false;
      for (var version : versions) {
        var text = texts.get(version);
        if (text == null) {
          if (newly.isEmpty()) {
            notBuilt = true;
            break;
          }
          continue;
        }
        var found =
            Optional.ofNullable(places.get(version)).map(Location.Found::eIds).orElseGet(List::of);
        if (found.isEmpty()) {
          continue;
        }
        var of = Set.copyOf(found);
        var holders = holders(found);
        var now = new HashSet<String>();
        for (var tag : text.placesOf(amending)) {
          if (inOneOf(tag, of)) {
            now.add(tag);
          } else if (around == null && holders.contains(tag)) {
            around = version;
          }
        }
        if (!before.containsAll(now)) {
          newly.add(version);
        }
        before = now;
      }
      return new Facts(
          notBuilt, place.from(), newly, around, () -> versions.stream().anyMatch(includes));
    }
  }

  /** A version before the answer has no built text: the texts do not tell the version date. */
  @Order(10)
  final class AVersionBeforeTheAnswerIsNotBuilt implements TheVersionDateOfAChange {
    @Override
    public boolean supports(Facts facts) {
      return facts.notBuilt();
    }

    @Override
    public Optional<VersionDate> answer(Facts facts) {
      return Optional.empty();
    }
  }

  /**
   * The version that starts on the place date gives the version date, if it newly tags the place.
   */
  @Order(20)
  final class TheVersionOnThePlaceDate implements TheVersionDateOfAChange {
    @Override
    public boolean supports(Facts facts) {
      return onThePlaceDate(facts).isPresent();
    }

    @Override
    public Optional<VersionDate> answer(Facts facts) {
      return onThePlaceDate(facts).map(VersionDate::new);
    }
  }

  /**
   * The first version that newly tags the place gives the version date. If no version tags the
   * place, the first version that tags an occurrence around the place gives it.
   */
  @Order(30)
  final class TheFirstVersionThatTagsThePlace implements TheVersionDateOfAChange {
    @Override
    public boolean supports(Facts facts) {
      return !facts.newly().isEmpty() || facts.around() != null;
    }

    @Override
    public Optional<VersionDate> answer(Facts facts) {
      return Optional.of(
          new VersionDate(
              facts.newly().isEmpty()
                  ? Objects.requireNonNull(facts.around())
                  : facts.newly().getFirst()));
    }
  }

  /**
   * No version tags the place. The version date has no version if no version includes the act. If a
   * version includes the act, the texts do not tell the version date.
   */
  @Order(40)
  final class NoVersionTagsThePlace implements TheVersionDateOfAChange {
    @Override
    public Optional<VersionDate> answer(Facts facts) {
      return facts.included().getAsBoolean()
          ? Optional.empty()
          : Optional.of(new VersionDate(null));
    }
  }

  private static Optional<Version> onThePlaceDate(Facts facts) {
    var placeDate = facts.placeDate();
    return facts.newly().stream().filter(each -> each.date().equals(placeDate)).findFirst();
  }

  /** Returns whether {@code eId} is one of {@code occurrences}, or an occurrence in one of them. */
  private static boolean inOneOf(String eId, Set<String> occurrences) {
    if (occurrences.contains(eId)) {
      return true;
    }
    for (var slash = eId.lastIndexOf('/'); slash > 0; slash = eId.lastIndexOf('/', slash - 1)) {
      if (occurrences.contains(eId.substring(0, slash))) {
        return true;
      }
    }
    return false;
  }

  /** Returns the eIds of the occurrences that hold one of {@code occurrences}. */
  private static Set<String> holders(List<String> occurrences) {
    var holders = new HashSet<String>();
    for (var occurrence : occurrences) {
      for (var slash = occurrence.indexOf('/');
          slash > 0;
          slash = occurrence.indexOf('/', slash + 1)) {
        holders.add(occurrence.substring(0, slash));
      }
    }
    return holders;
  }
}
