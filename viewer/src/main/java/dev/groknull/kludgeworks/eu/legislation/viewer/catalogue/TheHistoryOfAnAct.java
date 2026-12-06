// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import dev.groknull.kludgeworks.eu.legislation.rules.BusinessRule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Location.Found;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * The feature "The history of an act": one function for each of its rules, in the order of the
 * feature. A rule reads facts and gives one new fact: the act as Cellar has it, the texts that are
 * built, or a fact that an earlier rule gave. It does not call another rule: {@link ActOverTime#of}
 * applies the rules in order.
 */
public final class TheHistoryOfAnAct {

  private TheHistoryOfAnAct() {}

  /**
   * The two texts that show the changes of an amending act.
   *
   * @param first the first version that integrates the act. Null if no version does.
   * @param earlier the version before it. Null if there is none.
   */
  public record Shown(@Nullable Version first, @Nullable Version earlier) {

    /** Returns the first version that integrates the act, or empty if no version does. */
    public Optional<Version> integrating() {
      return Optional.ofNullable(first);
    }

    /** Returns the version before {@link #integrating}, or empty if there is none. */
    public Optional<Version> before() {
      return Optional.ofNullable(earlier);
    }
  }

  /**
   * The amending acts of an act: the acts that its versions in the language integrate, and the acts
   * whose amendments Cellar annotates. The act itself, the corrigenda, and an act that corrects
   * only other languages are left out.
   *
   * @return the amending acts, in no order
   */
  @BusinessRule(group = RuleGroup.THE_HISTORY_OF_AN_ACT, name = "the-amending-acts-of-an-act")
  public static List<ActIdentifier> amendingActs(Act act, Language language) {
    return named(act, language).stream()
        .filter(each ->
            !each.equals(act.id()) && !each.corrigendum() && inLanguage(act, each, language))
        .toList();
  }

  /**
   * An amending act is newer if its first day is later: its first dated date, else the first day of
   * the first version that integrates it. An act without either is last.
   *
   * @return the order of the amending acts of {@code act}: the newest is first
   */
  @BusinessRule(group = RuleGroup.THE_HISTORY_OF_AN_ACT, name = "the-order-of-the-amending-acts")
  public static Comparator<ActIdentifier> orderOfTheAmendingActs(Act act, Language language) {
    return Comparator.comparing(
            (ActIdentifier each) -> firstDay(act, each, language).orElse(null),
            Comparator.nullsFirst(Comparator.<LocalDate>naturalOrder()))
        .thenComparing(ActIdentifier::celex)
        .reversed();
  }

  /** Returns the first day of {@code amending}, by which the amending acts are in order. */
  public static Optional<LocalDate> firstDay(Act act, ActIdentifier amending, Language language) {
    return act.dates().datesOf(amending).stream()
        .map(ActDate::date)
        .filter(Objects::nonNull)
        .min(Comparator.naturalOrder())
        .or(() ->
            act.timeline(language).orElseGet(act::timeline).versions().stream()
                .filter(version -> version.integrates().contains(amending))
                .map(Version::date)
                .findFirst());
  }

  /**
   * The changes of an amending act are Cellar's amendments of it that change the text in the
   * language. They are in the order of the latest text that is built. While no text is built, they
   * are in the order of the data.
   *
   * @param latest the tags of the latest text that is built ({@link #latestBuiltText}). Null if no
   *     text is built.
   */
  @BusinessRule(group = RuleGroup.THE_HISTORY_OF_AN_ACT, name = "the-changes-of-an-amending-act")
  public static List<Amendment> changesOfAnAmendingAct(
      Act act, ActIdentifier amending, Language language, @Nullable TextTags latest) {
    var changes =
        act.amendments().stream()
            .filter(each -> each.act().equals(amending) && each.changes(language))
            .toList();
    if (latest == null) {
      return changes;
    }
    var eIds = latest.eIds();
    var occurrences = TextOccurrences.of(eIds);
    return changes.stream()
        .sorted(
            Comparator.comparing(change ->
                change
                    .location()
                    .in(occurrences)
                    .or(() -> change.location().around(occurrences))
                    .map(found -> eIds.indexOf(found.eIds().getFirst()))
                    .orElse(Integer.MAX_VALUE)))
        .toList();
  }

  /** Returns the tags of the latest text of {@code act} that is built, or empty if none is. */
  public static Optional<TextTags> latestBuiltText(
      Act act, Language language, Map<Version, TextTags> built) {
    return act.timeline(language).map(Timeline::versions).orElseGet(List::of).reversed().stream()
        .map(built::get)
        .filter(Objects::nonNull)
        .findFirst();
  }

  /**
   * The corrigenda of an act that change its text in the language, in the order of their numbers. A
   * corrigendum is published only in the languages that it corrects.
   */
  @BusinessRule(group = RuleGroup.THE_HISTORY_OF_AN_ACT, name = "the-corrigenda-of-an-act")
  public static List<ActIdentifier> corrigendaOfAnAct(
      Act act, ActIdentifier corrected, Language language) {
    return named(act, language).stream()
        .filter(each -> each.corrected().filter(corrected::equals).isPresent())
        .filter(each -> inLanguage(act, each, language))
        .filter(each ->
            act.publication(each)
                .map(publication -> publication.title(language).isPresent())
                .orElse(true))
        .sorted(Comparator.comparing(ActIdentifier::celex))
        .toList();
  }

  /**
   * Two texts show the changes of an amending act: the text of the first version that integrates
   * it, and the text of the version before that.
   */
  @BusinessRule(group = RuleGroup.THE_HISTORY_OF_AN_ACT, name = "the-two-texts-of-an-amending-act")
  public static Shown twoTextsOfAnAmendingAct(Act act, ActIdentifier amending, Language language) {
    var integrating =
        act.timeline(language).map(Timeline::versions).orElseGet(List::of).stream()
            .filter(version -> version.integrates().contains(amending))
            .findFirst();
    return new Shown(
        integrating.orElse(null),
        integrating
            .flatMap(later -> act.timeline(language).flatMap(each -> each.predecessor(later)))
            .orElse(null));
  }

  /**
   * The occurrences of a change are those of the later text: the place itself, or else the
   * occurrences that the place is in. Only if the later text does not have the place are they those
   * of the earlier text.
   *
   * @param later the occurrences of the later text
   * @param earlier the occurrences of the earlier text
   */
  @BusinessRule(group = RuleGroup.THE_HISTORY_OF_AN_ACT, name = "the-occurrences-of-a-change")
  public static List<String> occurrencesOfAChange(
      Amendment change, List<String> later, List<String> earlier) {
    return change
        .location()
        .in(later)
        .or(() -> change.location().in(earlier))
        .map(Location.Found::eIds)
        .orElseGet(List::of);
  }

  /**
   * For a change with no tag, the data does not say which act of the version made it: the amending
   * act, or one of the other acts that its first version integrates. Corrigenda do not count.
   *
   * @param texts the two texts of {@code amending}
   */
  @BusinessRule(group = RuleGroup.THE_HISTORY_OF_AN_ACT, name = "the-other-acts-of-its-version")
  public static List<ActIdentifier> otherActsOfItsVersion(ActIdentifier amending, Shown texts) {
    return texts.integrating().map(Version::integrates).orElseGet(List::of).stream()
        .filter(each -> !each.corrigendum() && !each.equals(amending))
        .toList();
  }

  /**
   * The acts that changed one provision: a provision of the text, a deleted provision that the text
   * keeps, or the title of the act. The newest act is first.
   *
   * <ul>
   *   <li>A provision of the text: the acts with a change at it, at a part of it that the text does
   *       not number, or at an occurrence that holds it, and the acts that the text tags it with.
   *       The tags of the provision are those that {@link
   *       dev.groknull.kludgeworks.eu.legislation.viewer.content.Tagging#tagsOf} gives it, as a
   *       comparison does: the tags on it and on its parts that the text does not number, words
   *       that an act deleted in it among them. A provision without tags of its own takes the tags
   *       on the nearest provision around it that an act replaced or inserted whole. A deleted
   *       provision that the text keeps is not a part of the provision around it. Its act did not
   *       change a provision with the same number ({@link #liveOccurrencesOfAChange}).
   *   <li>A deleted provision that the text keeps: {@link #historyOfADeletedProvision}.
   *   <li>The title of the act: {@link #historyOfTheTitle}.
   * </ul>
   *
   * @param provision the provision in {@code text}
   * @param text the tags of the text that the reader reads
   * @param newestFirst the order of the amending acts
   */
  @BusinessRule(
      group = RuleGroup.THE_HISTORY_OF_AN_ACT,
      name = "the-history-of-a-provision",
      revision = 4)
  public static ProvisionHistory historyOfAProvision(
      Act act,
      Language language,
      ProvisionId provision,
      TextTags text,
      Comparator<ActIdentifier> newestFirst) {
    return switch (provision) {
      case ProvisionId.Occurrence(var occurrence) -> {
        var occurrences = TextOccurrences.of(text.eIds());
        var changes =
            act.amendments().stream()
                .filter(amendment -> amendment.changes(language))
                .filter(amendment ->
                    amendment
                        .location()
                        .in(occurrences)
                        .filter(found -> {
                          var live = liveOccurrencesOfAChange(amendment, found, text);
                          return live.contains(occurrence)
                              || (!found.within()
                                  && live.stream()
                                      .anyMatch(holder -> Amended.in(occurrence, holder)));
                        })
                        .isPresent())
                .sorted(Comparator.comparing(Amendment::act, newestFirst))
                .toList();
        yield new ProvisionHistory(
            provision,
            changes,
            tagging(act, text.tagsOf(occurrence), changes, newestFirst),
            List.of());
      }
      case ProvisionId.Deleted deleted ->
          historyOfADeletedProvision(act, language, deleted, text, newestFirst);
      case ProvisionId.Title title -> historyOfTheTitle(act, language, title, text, newestFirst);
    };
  }

  /**
   * The history of a deleted provision that the text keeps is its own history. It is not the
   * history of the provision around it, and not the history of a live provision with the same
   * number.
   *
   * <p>A change at the number of the deleted provision, or at a part of it that the text does not
   * number, is a change of the deleted provision if the text has no live provision at that number.
   * Where the text also has a live provision at that number, it is a change of the deleted
   * provision only if its act deleted that provision ({@link #liveOccurrencesOfAChange}). For
   * example, Cellar names a repeal of 2019/2072 at Article 2 of 2018/2019, and the text of 23 June
   * 2025 has only the deleted Article 2.
   *
   * <p>The text tags the deleted provision with the act that deleted it. Where Cellar has no change
   * of that act at the deleted provision, the act deleted it, as its tag says. The day of the
   * deletion is the day of the changes of that act at the provisions that hold the deleted
   * provision. For example, 810/2009 deleted point (b) of Article 4(1) of 767/2008. Cellar names an
   * amendment of 810/2009 at Article 4(1), from 5 April 2010, and no change at point (b).
   *
   * @param provision the deleted provision, as a kept deletion of {@code text}
   */
  @BusinessRule(
      group = RuleGroup.THE_HISTORY_OF_AN_ACT,
      name = "the-history-of-a-provision",
      revision = 4)
  public static ProvisionHistory historyOfADeletedProvision(
      Act act,
      Language language,
      ProvisionId.Deleted provision,
      TextTags text,
      Comparator<ActIdentifier> newestFirst) {
    var eId = provision.eId();
    var occurrences = TextOccurrences.of(text.eIds());
    var live = text.live(eId);
    var changes =
        act.amendments().stream()
            .filter(amendment -> amendment.changes(language))
            .filter(amendment ->
                amendment
                    .location()
                    .in(occurrences)
                    .filter(found ->
                        found.eIds().contains(eId)
                            && (!live
                                || !liveOccurrencesOfAChange(amendment, found, text).contains(eId)))
                    .isPresent())
            .sorted(Comparator.comparing(Amendment::act, newestFirst))
            .toList();
    var named = changes.stream().map(Amendment::act).collect(Collectors.toUnmodifiableSet());
    var deletions =
        text.deletedOccurrences().entrySet().stream()
            .filter(each -> each.getValue().contains(eId))
            .map(Map.Entry::getKey)
            .filter(each -> !each.equals(act.id()) && !named.contains(each))
            .sorted(newestFirst)
            .map(deleting ->
                new ProvisionHistory.Deletion(
                    deleting,
                    act.amendments().stream()
                        .filter(amendment ->
                            amendment.act().equals(deleting) && amendment.changes(language))
                        .filter(amendment ->
                            amendment
                                .location()
                                .in(occurrences)
                                .filter(found ->
                                    !found.within()
                                        && liveOccurrencesOfAChange(amendment, found, text).stream()
                                            .anyMatch(holder -> Amended.in(eId, holder)))
                                .isPresent())
                        .toList()))
            .toList();
    return new ProvisionHistory(provision, changes, List.of(), deletions);
  }

  /**
   * The title of the act has a history: the changes that Cellar names at the title, and the acts
   * that the text tags in the title. Cellar names the title by the code {@code TIT} alone ({@link
   * Location#isTheTitle}). For example, 2019/2034 replaced the title of Directive 2013/36, from 25
   * December 2019.
   *
   * @param title the title of the act of {@code text}
   */
  @BusinessRule(
      group = RuleGroup.THE_HISTORY_OF_AN_ACT,
      name = "the-history-of-a-provision",
      revision = 4)
  public static ProvisionHistory historyOfTheTitle(
      Act act,
      Language language,
      ProvisionId.Title title,
      TextTags text,
      Comparator<ActIdentifier> newestFirst) {
    var changes =
        act.amendments().stream()
            .filter(amendment -> amendment.changes(language) && amendment.location().isTheTitle())
            .sorted(Comparator.comparing(Amendment::act, newestFirst))
            .toList();
    return new ProvisionHistory(
        title, changes, tagging(act, text.title(), changes, newestFirst), List.of());
  }

  /**
   * Returns the acts of {@code tags} that have no change in {@code changes}, newest first. The act
   * itself is left out.
   */
  private static List<ActIdentifier> tagging(
      Act act,
      Collection<ActIdentifier> tags,
      List<Amendment> changes,
      Comparator<ActIdentifier> newestFirst) {
    var named = changes.stream().map(Amendment::act).collect(Collectors.toUnmodifiableSet());
    return tags.stream()
        .filter(each -> !each.equals(act.id()) && !named.contains(each))
        .sorted(newestFirst)
        .toList();
  }

  /**
   * A number can be the number of a deleted provision that the text keeps, and of a live provision
   * after it. The text tags the live provision: an act inserted it after the deletion. If the act
   * of a change deleted the provision that the text keeps at the place of the change, the change is
   * a change of the deleted provision. It is not a change of the live provision with the same
   * number. For example, Cellar names a deletion of 2019/103 at point 6.1.3 of the annex of
   * 2015/1998. The text of 22 March 2026 keeps that point, deleted by 2019/103, before the point
   * 6.1.3 that 2022/1174 inserted.
   *
   * <p>Where the text has only the deleted provision at the number, the change stays at the number.
   * The text has no live provision there, and the change is a change of the deleted provision
   * ({@link #historyOfADeletedProvision}).
   *
   * @param found where the place of {@code change} is in {@code text}
   * @return the eIds of {@code found} without those where the change is a change of a deleted
   *     provision with the number of a live provision
   */
  @BusinessRule(
      group = RuleGroup.THE_HISTORY_OF_AN_ACT,
      name = "the-history-of-a-provision",
      revision = 4)
  @BusinessRule(
      group = RuleGroup.WHO_MADE_A_CHANGE,
      name = "amendments-around-and-inside",
      revision = 3)
  public static List<String> liveOccurrencesOfAChange(
      Amendment change, Found found, TextTags text) {
    var deleted = text.deletedOccurrencesOf(change.act());
    return found.eIds().stream()
        .filter(eId -> !deleted.contains(eId) || text.tagging(eId).isEmpty())
        .toList();
  }

  /**
   * The data names no act for an occurrence that is not in the act as published, if the text tags
   * no act at it, at an occurrence that holds it or at an occurrence in it, and Cellar annotates no
   * change at these occurrences. A deleted provision that the text keeps in the occurrence is an
   * occurrence in it, tagged with the act that deleted it.
   *
   * @param reading the version whose text the reader reads
   * @param built the tags of the texts that are built
   * @return the outer occurrences of the text for which the data names no act
   */
  @BusinessRule(
      group = RuleGroup.THE_HISTORY_OF_AN_ACT,
      name = "a-provision-the-data-names-no-act-for",
      revision = 2)
  public static List<String> aProvisionTheDataNamesNoActFor(
      Act act, Language language, Version reading, Map<Version, TextTags> built) {
    var first =
        act.timeline(language).map(Timeline::versions).orElseGet(List::of).stream().findFirst();
    var published = first.map(built::get).orElse(null);
    var text = built.get(reading);
    if (published == null
        || text == null
        || first.orElseThrow().kind() != Version.Kind.ORIGINAL
        || first.orElseThrow().equals(reading)) {
      return List.of();
    }
    var original = Set.copyOf(published.eIds());
    var said = new LinkedHashSet<>(changedOccurrences(act, text, language).keySet());
    text.occurrences().values().forEach(said::addAll);
    text.deletedOccurrences().values().forEach(said::addAll);
    var holders = new LinkedHashSet<String>();
    said.forEach(each -> holders.addAll(holding(each)));
    return text.eIds().stream()
        .filter(eId -> !original.contains(eId))
        .filter(eId -> holding(eId).stream().allMatch(original::contains))
        .filter(eId -> !said.contains(eId) && !holders.contains(eId))
        .filter(eId -> holding(eId).stream().noneMatch(said::contains))
        .toList();
  }

  /**
   * The first text that has an occurrence that the data names no act for.
   *
   * @param built the tags of the texts that are built
   */
  @BusinessRule(
      group = RuleGroup.THE_HISTORY_OF_AN_ACT,
      name = "a-provision-the-data-names-no-act-for",
      revision = 2)
  public static Optional<Version> firstTextWithTheProvision(
      Act act, Language language, String occurrence, Map<Version, TextTags> built) {
    return act.timeline(language).map(Timeline::versions).orElseGet(List::of).stream()
        .filter(version ->
            Optional.ofNullable(built.get(version)).stream()
                .anyMatch(tags -> tags.eIds().contains(occurrence)))
        .findFirst();
  }

  /**
   * The amending acts between two days are those that the text of the later day includes and the
   * text of the earlier day does not.
   *
   * @param earlier the version whose text a comparison shows for the earlier day, or null if that
   *     day is before the first version
   * @param later the version whose text a comparison shows for the later day, or null
   * @param amendingActs the amending acts of the act, newest first
   * @return the amending acts between the days, newest first. Empty if one of the days is before
   *     the first version of the act.
   */
  @BusinessRule(
      group = RuleGroup.THE_HISTORY_OF_AN_ACT,
      name = "the-amending-acts-between-two-days")
  public static Optional<List<ActIdentifier>> amendingActsBetweenTwoDays(
      Act act,
      @Nullable Version earlier,
      @Nullable Version later,
      List<ActIdentifier> amendingActs) {
    if (earlier == null || later == null) {
      return Optional.empty();
    }
    var between = act.integratedBetween(earlier, later);
    return Optional.of(amendingActs.stream().filter(between::contains).toList());
  }

  /**
   * The history of a provision between two days has the amending acts between these days.
   *
   * @param provision the history of the provision
   * @param between the amending acts between the two days
   */
  @BusinessRule(
      group = RuleGroup.THE_HISTORY_OF_AN_ACT,
      name = "the-amending-acts-between-two-days")
  public static List<ActIdentifier> actsOfAProvisionBetweenTwoDays(
      ProvisionHistory provision, Collection<ActIdentifier> between) {
    return provision.acts().stream().filter(between::contains).toList();
  }

  /**
   * An amending act changes the act on each day from which a part of it applies. An act that is
   * only in force has the day of its entry into force. An act whose day Cellar does not give has no
   * day.
   *
   * @param amendingActs the amending acts of the act, newest first, with when each applies
   */
  @BusinessRule(group = RuleGroup.THE_HISTORY_OF_AN_ACT, name = "the-days-of-change")
  public static SortedMap<LocalDate, List<ActIdentifier>> daysOfChange(
      List<ActOverTime.Amending> amendingActs) {
    var days = new TreeMap<LocalDate, List<ActIdentifier>>();
    for (var each : amendingActs.reversed()) {
      var own =
          Optional.ofNullable(each.applying())
              .map(applying ->
                  switch (applying) {
                    case Applying.From from -> List.of(from.day());
                    case Applying.FromMoreThanOneDay parts ->
                        parts.starts().stream()
                            .filter(start ->
                                !start.entryIntoForce() || start.day().equals(parts.first()))
                            .map(Applying.Start::day)
                            .toList();
                    case Applying.InForce inForce -> List.of(inForce.day());
                    case Applying.SetBy _ -> List.<LocalDate>of();
                  })
              .orElseGet(List::of);
      own.forEach(day -> days.computeIfAbsent(day, _ -> new ArrayList<>()).add(each.act()));
    }
    return days;
  }

  /**
   * Returns the changes that Cellar annotates at each live occurrence of {@code text} ({@link
   * #liveOccurrencesOfAChange}).
   */
  public static Map<String, List<Amendment>> changedOccurrences(
      Act act, TextTags text, Language language) {
    var byOccurrence = new LinkedHashMap<String, List<Amendment>>();
    var occurrences = TextOccurrences.of(text.eIds());
    for (var amendment : act.amendments()) {
      if (amendment.changes(language)) {
        amendment
            .location()
            .in(occurrences)
            .ifPresent(found ->
                liveOccurrencesOfAChange(amendment, found, text)
                    .forEach(eId ->
                        byOccurrence.computeIfAbsent(eId, _ -> new ArrayList<>()).add(amendment)));
      }
    }
    return byOccurrence;
  }

  private static List<String> holding(String eId) {
    var holders = new ArrayList<String>();
    for (var at = eId.lastIndexOf('/'); at > 0; at = eId.lastIndexOf('/', at - 1)) {
      holders.add(eId.substring(0, at));
    }
    return holders;
  }

  /** Returns the acts that the data names for {@code act}: in its versions, or in an amendment. */
  private static Set<ActIdentifier> named(Act act, Language language) {
    var found = new LinkedHashSet<ActIdentifier>();
    act.timeline(language)
        .orElseGet(act::timeline)
        .versions()
        .forEach(each -> found.addAll(each.integrates()));
    act.amendments().forEach(each -> found.add(each.act()));
    return found;
  }

  /** Returns whether {@code amending} can change the text in {@code language}. */
  static boolean inLanguage(Act act, ActIdentifier amending, Language language) {
    var own = act.amendments().stream().filter(each -> each.act().equals(amending)).toList();
    return own.isEmpty()
        || own.stream()
            .anyMatch(each -> each.languages().isEmpty() || each.languages().contains(language));
  }

  /**
   * An amendment counts if an act between the two texts made it, and if it changes the text in the
   * language. An amendment that applies only after the later text does not count. It is a later
   * part of the act, and the later text does not have that part. An amendment that applies before
   * the earlier text counts: a version can lag the law by weeks, so its date does not tell what the
   * version already contains.
   *
   * <p>An amendment that counts is on one of the two texts:
   *
   * <ul>
   *   <li>A deletion or a repeal is on the earlier text, else on the later text. The later text has
   *       the place of a deletion where it keeps the deleted occurrence, and the earlier text does
   *       not have it where it came before the occurrence. For example, 2021/255 repeals point
   *       6.8.5.5 of 2015/1998, which came in after the text of 15 November 2015: in the comparison
   *       of that text with the text of 15 March 2021, the repeal is at the later text's kept
   *       deletion.
   *   <li>An addition or a replacement is on the later text.
   * </ul>
   *
   * @param amendment the amendment
   * @param madeBetweenTheTexts whether a version after the earlier text, up to and including the
   *     later text, integrates the act of the amendment
   * @param language the language of the two texts
   * @param later the date of the later text
   * @param inTheEarlierText where the location of the amendment is in the earlier text. Null if
   *     that text does not have it.
   * @param inTheLaterText the same for the later text
   * @return the eIds of the occurrences that the amendment is at, or empty if it does not count. An
   *     amendment that counts and that neither text has is at no occurrence.
   */
  @BusinessRule(
      group = RuleGroup.THE_HISTORY_OF_AN_ACT,
      name = "cellars-amendments-that-count",
      revision = 2)
  public static Optional<List<String>> cellarsAmendmentsThatCount(
      Amendment amendment,
      boolean madeBetweenTheTexts,
      Language language,
      LocalDate later,
      @Nullable Found inTheEarlierText,
      @Nullable Found inTheLaterText) {
    var applies = amendment.from();
    if (!madeBetweenTheTexts
        || !amendment.changes(language)
        || (applies != null && applies.isAfter(later))) {
      return Optional.empty();
    }
    var found =
        amendment.role().removes() && inTheEarlierText != null ? inTheEarlierText : inTheLaterText;
    return Optional.of(found == null ? List.of() : found.eIds());
  }
}
