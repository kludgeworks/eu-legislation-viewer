// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.DeferredApplication;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.DeferredApplicationPeriod;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Divergence;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Divergence.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.LegalState;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.NotTheLaw;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Publication;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.WhenAnActApplies.WholeAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.BiFunction;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * The feature "The text and the law on a day": its rules, in the order of the feature. The rule of
 * the version date of a change is the rule record {@link TheVersionDateOfAChange}.
 *
 * <p>For each place that an amending act changes, the rules compare two dates. The place date is
 * the day that Cellar gives for the place. The version date is the first day of the first version
 * whose text newly tags the place with the amending act.
 */
public final class TheTextAndTheLawOnADay {

  private TheTextAndTheLawOnADay() {}

  /**
   * How the text differs from the law at a place, or for a whole act.
   *
   * @param applies the date from which the change applies. For an undated pending amendment, the
   *     entry into force of the act.
   * @param included the first version that includes the change, or null if no version includes it
   * @param until the first day on which they agree again, or null if no such day is known
   */
  @ValueObject
  public record Differs(
      Kind kind,
      ActDate applies,
      @Nullable Version included,
      LocalDate from,
      @Nullable LocalDate until)
      implements AtAPlace {

    /** Returns the divergence of {@code amending} at {@code places}. */
    Divergence divergence(ActIdentifier amending, List<Amendment> places) {
      return new Divergence(kind, amending, applies, included, from, until, places);
    }
  }

  /**
   * The answer is the versions of the day: one version, or the original text and a consolidation
   * that start on the same day in different languages.
   *
   * {@snippet
   *  lang="properties" file="catalogue/the-text-and-the-law-on-a-day.feature" region="the-text-of-a-day-is-a-version"
   * }
   *
   * @param byDate the versions of the act, by the day on which they start
   */
  record TheTextOfADayIsAVersion(NavigableMap<LocalDate, List<Version>> byDate, LocalDate day)
      implements Rule<List<Version>> {
    TheTextOfADayIsAVersion {
      var copy = new TreeMap<>(byDate);
      copy.replaceAll((start, versions) -> List.copyOf(versions));
      byDate = Collections.unmodifiableNavigableMap(copy);
    }

    @Override
    public List<Version> answer() {
      var entry = byDate.floorEntry(day);
      return entry == null ? List.of() : List.copyOf(entry.getValue());
    }
  }

  /**
   * The answer is the date of the act that falls on the place date, if the place date counts. A
   * date of application is taken before an entry into force on the same day.
   *
   * {@snippet
   *  lang="properties" file="catalogue/the-text-and-the-law-on-a-day.feature" region="a-place-date-the-act-can-apply-from"
   * }
   *
   * @param placeDate the day that Cellar gives for the place, or null if it gives none
   */
  record APlaceDateTheActCanApplyFrom(
      @Nullable LocalDate placeDate, Set<LocalDate> canApplyFrom, List<ActDate> dates)
      implements Rule<Optional<ActDate>> {
    APlaceDateTheActCanApplyFrom {
      canApplyFrom = Set.copyOf(canApplyFrom);
      dates = List.copyOf(dates);
    }

    @Override
    public Optional<ActDate> answer() {
      var placeDate = this.placeDate;
      if (placeDate == null || !canApplyFrom.contains(placeDate)) {
        return Optional.empty();
      }
      return dates.stream()
          .filter(each -> placeDate.equals(each.date()))
          .min(Comparator.comparing(each -> each.kind() == ActDate.Kind.ENTRY_INTO_FORCE));
    }
  }

  /**
   * What the rules tell of the text and the law at a place: they differ ({@link Differs}), or they
   * agree ({@link Agrees}).
   */
  public sealed interface AtAPlace permits Differs, Agrees {}

  /** The text agrees with the law at a place. */
  @ValueObject
  public record Agrees() implements AtAPlace {}

  /**
   * A place of an act that no version includes is pending from its place date.
   *
   * {@snippet
   *  lang="properties" file="catalogue/the-text-and-the-law-on-a-day.feature" region="pending-amendment"
   * }
   *
   * @param placeDate the place date, if it counts ({@link APlaceDateTheActCanApplyFrom}), else null
   * @param versionDate the version whose first day is the version date, or null if no version
   *     includes the act
   */
  record PendingAmendment(@Nullable ActDate placeDate, @Nullable Version versionDate)
      implements Rule<Optional<Differs>> {

    @Override
    public Optional<Differs> answer() {
      var placeDate = this.placeDate;
      var versionDate = this.versionDate;
      if (placeDate == null
          || (versionDate != null && !day(placeDate).isBefore(versionDate.date()))) {
        return Optional.empty();
      }
      return Optional.of(
          new Differs(
              Kind.PENDING,
              placeDate,
              versionDate,
              day(placeDate),
              versionDate == null ? null : versionDate.date()));
    }
  }

  /**
   * {@snippet
   *  lang="properties" file="catalogue/the-text-and-the-law-on-a-day.feature" region="prospective-amendment"
   * }
   *
   * @param placeDate the place date, if it counts ({@link APlaceDateTheActCanApplyFrom}), else null
   * @param versionDate the version whose first day is the version date, or null if no version
   *     includes the act
   */
  record ProspectiveAmendment(@Nullable ActDate placeDate, @Nullable Version versionDate)
      implements Rule<Optional<Differs>> {

    @Override
    public Optional<Differs> answer() {
      var placeDate = this.placeDate;
      var versionDate = this.versionDate;
      if (placeDate == null || versionDate == null || !day(placeDate).isAfter(versionDate.date())) {
        return Optional.empty();
      }
      return Optional.of(
          new Differs(
              Kind.PROSPECTIVE, placeDate, versionDate, versionDate.date(), day(placeDate)));
    }
  }

  /**
   * {@snippet
   *  lang="properties" file="catalogue/the-text-and-the-law-on-a-day.feature" region="the-text-agrees-with-the-law"
   * }
   *
   * @param placeDate the place date, if it counts ({@link APlaceDateTheActCanApplyFrom}), else null
   * @param versionDate the version whose first day is the version date, or null if no version
   *     includes the act
   */
  record TheTextAgreesWithTheLaw(@Nullable ActDate placeDate, @Nullable Version versionDate)
      implements Rule<Optional<Agrees>> {

    @Override
    public Optional<Agrees> answer() {
      var placeDate = this.placeDate;
      var versionDate = this.versionDate;
      return versionDate != null && (placeDate == null || day(placeDate).equals(versionDate.date()))
          ? Optional.of(new Agrees())
          : Optional.empty();
    }
  }

  /**
   * {@snippet
   *  lang="properties" file="catalogue/the-text-and-the-law-on-a-day.feature" region="places-with-the-same-answer-are-one-divergence"
   * }
   *
   * @param places how the text differs from the law at each place where it differs, in the order of
   *     the data
   * @param inTextOrder puts places in the order of the text of a version
   */
  record PlacesWithTheSameAnswerAreOneDivergence(
      ActIdentifier amending,
      List<Map.Entry<Amendment, Differs>> places,
      BiFunction<List<Amendment>, @Nullable Version, List<Amendment>> inTextOrder)
      implements Rule<List<Divergence>> {
    PlacesWithTheSameAnswerAreOneDivergence {
      places = List.copyOf(places);
    }

    @Override
    public List<Divergence> answer() {
      var groups = new LinkedHashMap<Differs, List<Amendment>>();
      places.forEach(each ->
          groups.computeIfAbsent(each.getValue(), key -> new ArrayList<>()).add(each.getKey()));
      var found = new ArrayList<Divergence>();
      groups.forEach((differs, at) ->
          found.add(differs.divergence(amending, inTextOrder.apply(at, differs.included()))));
      return found;
    }
  }

  /**
   * The answer is empty if the act has no version, if it applies in full from the first day of its
   * deferred application, or if Cellar does not give the day from which it applies in full.
   *
   * {@snippet
   *  lang="properties" file="catalogue/the-text-and-the-law-on-a-day.feature" region="deferred-application-of-the-act"
   * }
   *
   * @param firstVersion the first day of the first version of the act in the language, or null if
   *     it has none
   * @param entryIntoForce the entry into force of the act, or null if Cellar does not give it
   */
  record DeferredApplicationOfTheAct(
      @Nullable LocalDate firstVersion, @Nullable LocalDate entryIntoForce, WholeAct appliesFrom)
      implements Rule<Optional<DeferredApplicationPeriod>> {

    @Override
    public Optional<DeferredApplicationPeriod> answer() {
      var firstVersion = this.firstVersion;
      var entryIntoForce = this.entryIntoForce;
      if (firstVersion == null) {
        return Optional.empty();
      }
      var from =
          entryIntoForce != null && firstVersion.isBefore(entryIntoForce)
              ? entryIntoForce
              : firstVersion;
      return appliesFrom
          .from()
          .filter(inFull -> inFull.date() != null && inFull.date().isAfter(from))
          .map(inFull -> new DeferredApplicationPeriod(from, inFull));
    }
  }

  /**
   * {@snippet
   *  lang="properties" file="catalogue/the-text-and-the-law-on-a-day.feature" region="the-deferred-application-of-a-day"
   * }
   *
   * @param deferred the deferred application of the act, or null if it has none
   */
  record TheDeferredApplicationOfADay(
      @Nullable DeferredApplicationPeriod deferred, LocalDate day, LegalState state)
      implements Rule<Optional<DeferredApplication>> {

    @Override
    public Optional<DeferredApplication> answer() {
      var deferred = this.deferred;
      if (deferred == null
          || day.isBefore(deferred.from())
          || !day.isBefore(TheTextAndTheLawOnADay.day(deferred.inFull()))) {
        return Optional.empty();
      }
      return Optional.of(
          new DeferredApplication(deferred.inFull(), state instanceof LegalState.InPart));
    }
  }

  /**
   * If no version includes the act, the act is a pending amendment from the day from which the
   * whole act applies.
   *
   * <p>{@link TheLawOfAnAct} asks this rule and {@link UndatedPendingAmendment}. Each answer
   * counts.
   *
   * {@snippet
   *  lang="properties" file="catalogue/the-text-and-the-law-on-a-day.feature" region="an-act-compared-as-a-whole"
   * }
   *
   * @param firstIncluding the first version that includes the act, or null if none does
   */
  record AnActComparedAsAWhole(
      boolean aProvisionGivesAnAnswer, WholeAct appliesFrom, @Nullable Version firstIncluding)
      implements Rule<Optional<Differs>> {

    @Override
    public Optional<Differs> answer() {
      var applies = appliesFrom.from();
      if (aProvisionGivesAnAnswer || applies.isEmpty()) {
        return Optional.empty();
      }
      var from = applies.orElseThrow();
      var first = firstIncluding;
      if (first != null && !day(from).isBefore(first.date())) {
        return Optional.empty();
      }
      return Optional.of(
          new Differs(Kind.PENDING, from, first, day(from), first == null ? null : first.date()));
    }
  }

  /**
   * {@snippet
   *  lang="properties" file="catalogue/the-text-and-the-law-on-a-day.feature" region="undated-pending-amendment"
   * }
   *
   * @param firstIncluding the first version that includes the act, or null if none does
   */
  record UndatedPendingAmendment(
      boolean aProvisionGivesAnAnswer,
      WholeAct appliesFrom,
      @Nullable Version firstIncluding,
      boolean everyTextBuilt,
      List<ActDate> dates)
      implements Rule<Optional<Differs>> {
    UndatedPendingAmendment {
      dates = List.copyOf(dates);
    }

    @Override
    public Optional<Differs> answer() {
      if (aProvisionGivesAnAnswer
          || appliesFrom.from().isPresent()
          || firstIncluding != null
          || !everyTextBuilt) {
        return Optional.empty();
      }
      return dates.stream()
          .filter(each -> each.kind() == ActDate.Kind.ENTRY_INTO_FORCE && each.date() != null)
          .min(Comparator.comparing(TheTextAndTheLawOnADay::day))
          .map(force -> new Differs(Kind.UNDATED, force, null, day(force), null));
    }
  }

  /**
   * The answer is the acts, in the order of the Publications Office.
   *
   * {@snippet
   *  lang="properties" file="catalogue/the-text-and-the-law-on-a-day.feature" region="the-acts-that-made-a-text-in-the-language"
   * }
   *
   * @param publications how the Publications Office published each act that the versions of the act
   *     integrate, by act
   */
  record TheActsThatMadeATextInTheLanguage(
      List<Amendment> amendments,
      Map<ActIdentifier, Publication> publications,
      Version version,
      Language language)
      implements Rule<List<ActIdentifier>> {
    TheActsThatMadeATextInTheLanguage {
      amendments = List.copyOf(amendments);
      publications = Map.copyOf(publications);
    }

    @Override
    public List<ActIdentifier> answer() {
      return version.integrates().stream()
          .filter(each ->
              each.corrigendum()
                  ? Optional.ofNullable(publications.get(each))
                      .flatMap(p -> p.title(language))
                      .isPresent()
                  : TheHistoryOfAProvision.inLanguage(amendments, each, language))
          .toList();
    }
  }

  /**
   * {@snippet
   *  lang="properties" file="catalogue/the-text-and-the-law-on-a-day.feature" region="where-the-text-of-a-day-is-not-the-law"
   * }
   *
   * @param deferred the deferred application of the act on the day, or null if it has none
   */
  record WhereTheTextOfADayIsNotTheLaw(
      @Nullable DeferredApplication deferred, List<Divergence> divergences, LocalDate day)
      implements Rule<NotTheLaw> {
    WhereTheTextOfADayIsNotTheLaw {
      divergences = List.copyOf(divergences);
    }

    @Override
    public NotTheLaw answer() {
      return new NotTheLaw(deferred, divergences.stream().filter(each -> each.on(day)).toList());
    }
  }

  /**
   * The answer is the acts, first those that the versions include, in their order.
   *
   * {@snippet
   *  lang="properties" file="catalogue/the-text-and-the-law-on-a-day.feature" region="the-acts-that-can-make-a-divergence"
   * }
   */
  record TheActsThatCanMakeADivergence(
      ActIdentifier act, List<Amendment> amendments, List<Version> versions, Language language)
      implements Rule<List<ActIdentifier>> {
    TheActsThatCanMakeADivergence {
      amendments = List.copyOf(amendments);
      versions = List.copyOf(versions);
    }

    @Override
    public List<ActIdentifier> answer() {
      var amending = new LinkedHashSet<ActIdentifier>();
      versions.forEach(each -> amending.addAll(each.integrates()));
      amendments.forEach(each -> amending.add(each.act()));
      amending.remove(act);
      return amending.stream()
          .filter(each -> {
            var own = amendments.stream().filter(a -> a.act().equals(each)).toList();
            return own.isEmpty() || own.stream().anyMatch(a -> a.changes(language));
          })
          .toList();
    }
  }

  private static LocalDate day(ActDate date) {
    return Objects.requireNonNull(date.date());
  }
}
