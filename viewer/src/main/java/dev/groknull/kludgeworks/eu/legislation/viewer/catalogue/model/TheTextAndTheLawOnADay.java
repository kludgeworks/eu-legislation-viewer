// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleForm;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.DeferredApplication;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.DeferredApplicationPeriod;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Divergence;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Divergence.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.LegalState;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.NotTheLaw;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.WhenAnActApplies.WholeAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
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
import org.springframework.core.annotation.Order;

/**
 * The feature "The text and the law on a day": its rules, in the order of the feature. The rule of
 * the version date of a change is the rule point {@link TheVersionDateOfAChange}. A rule reads
 * facts and gives one new fact. It does not call another rule: {@link TheLawOfAnAct} and {@link
 * TheVersions} ask the rules.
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
   * @param kind how the text differs
   * @param applies the date from which the change applies. For an undated pending amendment, the
   *     entry into force of the act.
   * @param included the first version that includes the change, or null if no version includes it
   * @param from the first day on which the text and the law differ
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
   * For a day, the reader gets the newest version that starts on or before it. This is also true
   * after a later act repeals the act: the reader gets its last version. The reader gets no version
   * before the first version of the act. The answer is the versions of the day: one version, or the
   * original text and a consolidation that start on the same day in different languages.
   */
  @Kludgement(
      group = RuleGroup.THE_TEXT_AND_THE_LAW_ON_A_DAY,
      name = "the-text-of-a-day-is-a-version")
  static final class TheTextOfADayIsAVersion
      implements Rule<TheTextOfADayIsAVersion.Facts, List<Version>> {

    /**
     * The facts that the rule reads.
     *
     * @param byDate the versions of the act, by the day on which they start
     * @param day the day
     */
    @ValueObject
    record Facts(NavigableMap<LocalDate, List<Version>> byDate, LocalDate day) {
      Facts {
        var copy = new TreeMap<>(byDate);
        copy.replaceAll((start, versions) -> List.copyOf(versions));
        byDate = Collections.unmodifiableNavigableMap(copy);
      }
    }

    @Override
    public List<Version> answer(TheTextOfADayIsAVersion.Facts facts) {
      var entry = facts.byDate().floorEntry(facts.day());
      return entry == null ? List.of() : List.copyOf(entry.getValue());
    }
  }

  /**
   * A place date counts only if the act can apply from it: it is one of the dates of the act. It
   * does not count if it is only the entry into force of the act, and the whole act applies from
   * another day. The answer is the date of the act that falls on the place date, if the place date
   * counts. A date of application is taken before an entry into force on the same day.
   */
  @Kludgement(
      group = RuleGroup.THE_TEXT_AND_THE_LAW_ON_A_DAY,
      name = "a-place-date-the-act-can-apply-from")
  static final class APlaceDateTheActCanApplyFrom
      implements Rule<APlaceDateTheActCanApplyFrom.Facts, Optional<ActDate>> {

    /**
     * The facts that the rule reads.
     *
     * @param placeDate the day that Cellar gives for the place, or null if it gives none
     * @param canApplyFrom the days that a provision of the act can apply from
     * @param dates the dates of the act
     */
    @ValueObject
    record Facts(@Nullable LocalDate placeDate, Set<LocalDate> canApplyFrom, List<ActDate> dates) {
      Facts {
        canApplyFrom = Set.copyOf(canApplyFrom);
        dates = List.copyOf(dates);
      }
    }

    @Override
    public Optional<ActDate> answer(APlaceDateTheActCanApplyFrom.Facts facts) {
      var placeDate = facts.placeDate();
      if (placeDate == null || !facts.canApplyFrom().contains(placeDate)) {
        return Optional.empty();
      }
      return facts.dates().stream()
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
   * The rule point "how the text and the law stand at a place": they differ, or they agree. The
   * first rule that applies gives the answer. Not more than one rule applies to a place, and at
   * some places no rule applies.
   */
  @Kludgement(group = RuleGroup.THE_TEXT_AND_THE_LAW_ON_A_DAY, form = RuleForm.FIRST_OR_NONE)
  interface PlaceDivergenceRule extends Rule<PlaceDivergenceRule.Facts, AtAPlace> {

    /**
     * The facts that the rules of the point read.
     *
     * @param placeDate the place date, if it counts ({@link APlaceDateTheActCanApplyFrom}), else
     *     null
     * @param versionDate the version whose first day is the version date, or null if no version
     *     includes the act
     */
    @ValueObject
    record Facts(@Nullable ActDate placeDate, @Nullable Version versionDate) {}
  }

  /**
   * A place date before the version date makes a pending amendment. The text and the law differ
   * from the place date to the day before the version date. A place of an act that no version
   * includes is pending from its place date. This is also true for a provision that the act adds,
   * and that the version before the version date does not have.
   */
  @Kludgement(name = "pending-amendment")
  @Order(10)
  static final class PendingAmendment implements PlaceDivergenceRule {
    @Override
    public boolean supports(PlaceDivergenceRule.Facts facts) {
      var placeDate = facts.placeDate();
      var versionDate = facts.versionDate();
      return placeDate != null
          && (versionDate == null || day(placeDate).isBefore(versionDate.date()));
    }

    @Override
    public Differs answer(PlaceDivergenceRule.Facts facts) {
      var placeDate = Objects.requireNonNull(facts.placeDate());
      var versionDate = facts.versionDate();
      return new Differs(
          Kind.PENDING,
          placeDate,
          versionDate,
          day(placeDate),
          versionDate == null ? null : versionDate.date());
    }
  }

  /**
   * A place date after the version date makes a prospective amendment. The text and the law differ
   * from the version date to the day before the place date.
   */
  @Kludgement(name = "prospective-amendment")
  @Order(20)
  static final class ProspectiveAmendment implements PlaceDivergenceRule {
    @Override
    public boolean supports(PlaceDivergenceRule.Facts facts) {
      var placeDate = facts.placeDate();
      var versionDate = facts.versionDate();
      return placeDate != null && versionDate != null && day(placeDate).isAfter(versionDate.date());
    }

    @Override
    public Differs answer(PlaceDivergenceRule.Facts facts) {
      var placeDate = Objects.requireNonNull(facts.placeDate());
      var versionDate = Objects.requireNonNull(facts.versionDate());
      return new Differs(
          Kind.PROSPECTIVE, placeDate, versionDate, versionDate.date(), day(placeDate));
    }
  }

  /**
   * The text agrees with the law at a place if the place date counts and is the version date. The
   * version date stands if the place date does not count.
   */
  @Kludgement(name = "the-text-agrees-with-the-law")
  @Order(30)
  static final class TheTextAgreesWithTheLaw implements PlaceDivergenceRule {
    @Override
    public boolean supports(PlaceDivergenceRule.Facts facts) {
      var placeDate = facts.placeDate();
      var versionDate = facts.versionDate();
      return versionDate != null
          && (placeDate == null || day(placeDate).equals(versionDate.date()));
    }

    @Override
    public Agrees answer(PlaceDivergenceRule.Facts facts) {
      return new Agrees();
    }
  }

  /**
   * The places of an amending act with the same type of divergence, from the same day until the
   * same day, are one divergence. Its places are in the order of the text of the first version that
   * includes the act. For example, 2017/2226 differs at 14 places of 767/2008 from 29 December 2017
   * until 12 October 2025: one divergence.
   */
  @Kludgement(
      group = RuleGroup.THE_TEXT_AND_THE_LAW_ON_A_DAY,
      name = "places-with-the-same-answer-are-one-divergence")
  static final class PlacesWithTheSameAnswerAreOneDivergence
      implements Rule<PlacesWithTheSameAnswerAreOneDivergence.Facts, List<Divergence>> {

    /**
     * The facts that the rule reads.
     *
     * @param amending the amending act
     * @param places how the text differs from the law at each place where it differs, in the order
     *     of the data
     * @param inTextOrder puts places in the order of the text of a version
     */
    @ValueObject
    record Facts(
        ActIdentifier amending,
        List<Map.Entry<Amendment, Differs>> places,
        BiFunction<List<Amendment>, @Nullable Version, List<Amendment>> inTextOrder) {
      Facts {
        places = List.copyOf(places);
      }
    }

    @Override
    public List<Divergence> answer(PlacesWithTheSameAnswerAreOneDivergence.Facts facts) {
      var groups = new LinkedHashMap<Differs, List<Amendment>>();
      facts
          .places()
          .forEach(each ->
              groups.computeIfAbsent(each.getValue(), key -> new ArrayList<>()).add(each.getKey()));
      var found = new ArrayList<Divergence>();
      groups.forEach((differs, at) ->
          found.add(
              differs.divergence(
                  facts.amending(), facts.inTextOrder().apply(at, differs.included()))));
      return found;
    }
  }

  /**
   * The deferred application of an act starts on its entry into force, or on its first version if
   * that day is later. It ends on the day before the whole act applies. For example, 2016/679 from
   * 24 May 2016 to 24 May 2018. The answer is empty if the act has no version, if it applies in
   * full from the first day of the period, or if Cellar does not give the day from which it applies
   * in full.
   */
  @Kludgement(
      group = RuleGroup.THE_TEXT_AND_THE_LAW_ON_A_DAY,
      name = "deferred-application-of-the-act")
  static final class DeferredApplicationOfTheAct
      implements Rule<DeferredApplicationOfTheAct.Facts, Optional<DeferredApplicationPeriod>> {

    /**
     * The facts that the rule reads.
     *
     * @param firstVersion the first day of the first version of the act in the language, or null if
     *     it has none
     * @param entryIntoForce the entry into force of the act, or null if Cellar does not give it
     * @param appliesFrom from which day the whole act applies
     */
    @ValueObject
    record Facts(
        @Nullable LocalDate firstVersion,
        @Nullable LocalDate entryIntoForce,
        WholeAct appliesFrom) {}

    @Override
    public Optional<DeferredApplicationPeriod> answer(DeferredApplicationOfTheAct.Facts facts) {
      var firstVersion = facts.firstVersion();
      var entryIntoForce = facts.entryIntoForce();
      if (firstVersion == null) {
        return Optional.empty();
      }
      var from =
          entryIntoForce != null && firstVersion.isBefore(entryIntoForce)
              ? entryIntoForce
              : firstVersion;
      return facts
          .appliesFrom()
          .from()
          .filter(inFull -> inFull.date() != null && inFull.date().isAfter(from))
          .map(inFull -> new DeferredApplicationPeriod(from, inFull));
    }
  }

  /**
   * On a day of the deferred application of the act, the act has a deferred application. It is in
   * part if the act applies in part on that day. For example, 2018/1862 on 1 August 2022.
   */
  @Kludgement(
      group = RuleGroup.THE_TEXT_AND_THE_LAW_ON_A_DAY,
      name = "the-deferred-application-of-a-day")
  static final class TheDeferredApplicationOfADay
      implements Rule<TheDeferredApplicationOfADay.Facts, Optional<DeferredApplication>> {

    /**
     * The facts that the rule reads.
     *
     * @param deferred the deferred application of the act, or null if it has none
     * @param day the day
     * @param state the state of the act on the day
     */
    @ValueObject
    record Facts(@Nullable DeferredApplicationPeriod deferred, LocalDate day, LegalState state) {}

    @Override
    public Optional<DeferredApplication> answer(TheDeferredApplicationOfADay.Facts facts) {
      var deferred = facts.deferred();
      var day = facts.day();
      if (deferred == null
          || day.isBefore(deferred.from())
          || !day.isBefore(day(deferred.inFull()))) {
        return Optional.empty();
      }
      return Optional.of(
          new DeferredApplication(deferred.inFull(), facts.state() instanceof LegalState.InPart));
    }
  }

  /**
   * The rule point "how the text differs from the law for an amending act as a whole". Each rule
   * that applies gives an answer.
   */
  @Kludgement(group = RuleGroup.THE_TEXT_AND_THE_LAW_ON_A_DAY, form = RuleForm.EACH)
  interface ActDivergenceRule extends Rule<ActDivergenceRule.Facts, Differs> {

    /**
     * The facts that the rules of the point read.
     *
     * @param aProvisionGivesAnAnswer whether a provision of the act gives an answer
     * @param appliesFrom from which day the whole act applies
     * @param firstIncluding the first version that includes the act, or null if none does
     * @param everyTextBuilt whether the viewer built the text of each version
     * @param dates the dates of the act
     */
    @ValueObject
    record Facts(
        boolean aProvisionGivesAnAnswer,
        WholeAct appliesFrom,
        @Nullable Version firstIncluding,
        boolean everyTextBuilt,
        List<ActDate> dates) {
      public Facts {
        dates = List.copyOf(dates);
      }
    }
  }

  /**
   * The viewer compares an act as a whole if no provision of the act gives an answer. It compares
   * the day from which the whole act applies with the first version that includes the act. If no
   * version includes it, the act is a pending amendment from that day.
   */
  @Kludgement(name = "an-act-compared-as-a-whole")
  @Order(10)
  static final class AnActComparedAsAWhole implements ActDivergenceRule {
    @Override
    public boolean supports(ActDivergenceRule.Facts facts) {
      var applies = facts.appliesFrom().from();
      if (facts.aProvisionGivesAnAnswer() || applies.isEmpty()) {
        return false;
      }
      var first = facts.firstIncluding();
      return first == null || day(applies.orElseThrow()).isBefore(first.date());
    }

    @Override
    public Differs answer(ActDivergenceRule.Facts facts) {
      var applies = facts.appliesFrom().from().orElseThrow();
      var first = facts.firstIncluding();
      return new Differs(
          Kind.PENDING, applies, first, day(applies), first == null ? null : first.date());
    }
  }

  /**
   * An act is an undated pending amendment from its entry into force if the act is in force, no
   * version includes it, and Cellar does not give the day from which it applies. The viewer can
   * tell this only after it builds the text of every version.
   */
  @Kludgement(name = "undated-pending-amendment")
  @Order(20)
  static final class UndatedPendingAmendment implements ActDivergenceRule {
    @Override
    public boolean supports(ActDivergenceRule.Facts facts) {
      return !facts.aProvisionGivesAnAnswer()
          && facts.appliesFrom().from().isEmpty()
          && facts.firstIncluding() == null
          && facts.everyTextBuilt()
          && entryIntoForce(facts).isPresent();
    }

    @Override
    public Differs answer(ActDivergenceRule.Facts facts) {
      var force = entryIntoForce(facts).orElseThrow();
      return new Differs(Kind.UNDATED, force, null, day(force), null);
    }

    private static Optional<ActDate> entryIntoForce(ActDivergenceRule.Facts facts) {
      return facts.dates().stream()
          .filter(each -> each.kind() == ActDate.Kind.ENTRY_INTO_FORCE && each.date() != null)
          .min(Comparator.comparing(TheTextAndTheLawOnADay::day));
    }
  }

  /**
   * The acts that made the text of a version in a language are the acts and corrigenda that the
   * Publications Office lists for the version, and that change its text in that language. An act
   * changes the text in a language unless each of its amendments is for other languages only. A
   * corrigendum counts only if the Publications Office publishes it in that language. For example,
   * the version of 2015/1998 of 12 April 2022 lists 2022/463, which changes only the German text:
   * in English no act made that text.
   *
   * <p>The answer is the acts, in the order of the Publications Office.
   */
  @Kludgement(
      group = RuleGroup.THE_TEXT_AND_THE_LAW_ON_A_DAY,
      name = "the-acts-that-made-a-text-in-the-language")
  static final class TheActsThatMadeATextInTheLanguage
      implements Rule<TheActsThatMadeATextInTheLanguage.Facts, List<ActIdentifier>> {

    /**
     * The facts that the rule reads.
     *
     * @param act the act
     * @param version the version of the text
     * @param language the language of the text
     */
    record Facts(Act act, Version version, Language language) {}

    @Override
    public List<ActIdentifier> answer(TheActsThatMadeATextInTheLanguage.Facts facts) {
      var act = facts.act();
      var language = facts.language();
      return facts.version().integrates().stream()
          .filter(each ->
              each.corrigendum()
                  ? act.publication(each).flatMap(p -> p.title(language)).isPresent()
                  : TheHistoryOfAnAct.inLanguage(act.amendments(), each, language))
          .toList();
    }
  }

  /**
   * The text of a day is not the law for the act itself, while its application is deferred, and for
   * each prospective and each pending amendment of the day, dated or undated. No other rule decides
   * this.
   */
  @Kludgement(
      group = RuleGroup.THE_TEXT_AND_THE_LAW_ON_A_DAY,
      name = "where-the-text-of-a-day-is-not-the-law")
  static final class WhereTheTextOfADayIsNotTheLaw
      implements Rule<WhereTheTextOfADayIsNotTheLaw.Facts, NotTheLaw> {

    /**
     * The facts that the rule reads.
     *
     * @param deferred the deferred application of the act on the day, or null if it has none
     * @param divergences each divergence of the act
     * @param day the day
     */
    @ValueObject
    record Facts(
        @Nullable DeferredApplication deferred, List<Divergence> divergences, LocalDate day) {
      Facts {
        divergences = List.copyOf(divergences);
      }
    }

    @Override
    public NotTheLaw answer(WhereTheTextOfADayIsNotTheLaw.Facts facts) {
      return new NotTheLaw(
          facts.deferred(),
          facts.divergences().stream().filter(each -> each.on(facts.day())).toList());
    }
  }

  /**
   * An amending act can make the text and the law different in a language if a version includes it
   * or Cellar lists an amendment of the act by it. The act itself is not such an act. An act whose
   * amendments are each for other languages only is not such an act. For example, 2017/837 corrects
   * only the Swedish and the Polish text of 2015/1998.
   *
   * <p>The answer is the acts, first those that the versions include, in their order.
   */
  @Kludgement(
      group = RuleGroup.THE_TEXT_AND_THE_LAW_ON_A_DAY,
      name = "the-acts-that-can-make-a-divergence")
  static final class TheActsThatCanMakeADivergence
      implements Rule<TheActsThatCanMakeADivergence.Facts, List<ActIdentifier>> {

    /**
     * The facts that the rule reads.
     *
     * @param act the act
     * @param versions the versions of the act in the language
     * @param language the language of the text
     */
    record Facts(Act act, List<Version> versions, Language language) {}

    @Override
    public List<ActIdentifier> answer(TheActsThatCanMakeADivergence.Facts facts) {
      var act = facts.act();
      var amending = new LinkedHashSet<ActIdentifier>();
      facts.versions().forEach(each -> amending.addAll(each.integrates()));
      act.amendments().forEach(each -> amending.add(each.act()));
      amending.remove(act.id());
      return amending.stream()
          .filter(each -> {
            var own = act.amendments().stream().filter(a -> a.act().equals(each)).toList();
            return own.isEmpty() || own.stream().anyMatch(a -> a.changes(facts.language()));
          })
          .toList();
    }
  }

  private static LocalDate day(ActDate date) {
    return Objects.requireNonNull(date.date());
  }
}
