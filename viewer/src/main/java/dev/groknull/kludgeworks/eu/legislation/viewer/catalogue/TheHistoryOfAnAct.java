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
import java.util.HashSet;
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
   * A text that shows changes of an amending act, with the text before it.
   *
   * @param later a version that includes the act
   * @param earlier the version before it. Null if there is none.
   */
  public record Step(Version later, @Nullable Version earlier) {

    /** Returns the version before {@link #later}, or empty if there is none. */
    public Optional<Version> before() {
      return Optional.ofNullable(earlier);
    }
  }

  /**
   * The amending acts of an act: the acts that its versions in the language integrate, and the acts
   * whose amendments Cellar annotates. If no version is in the language, all its versions count.
   * For example, no version of 692/2008 is in Irish, and its versions integrate 519/2013, which
   * Cellar annotates no amendment of. The act itself, the corrigenda, and an act that corrects only
   * other languages are left out.
   *
   * @param act the act itself
   * @param inTheLanguage the versions of the act in the language ({@link Act#versions}). Empty if
   *     no version is in the language.
   * @param versions all the versions of the act
   * @param amendments Cellar's amendments of the act, with the languages of each
   * @param language the language of the text
   * @return the amending acts, in no order
   */
  @BusinessRule(
      group = RuleGroup.THE_HISTORY_OF_AN_ACT,
      name = "the-amending-acts-of-an-act",
      revision = 2)
  public static List<ActIdentifier> amendingActs(
      ActIdentifier act,
      List<Version> inTheLanguage,
      List<Version> versions,
      List<Amendment> amendments,
      Language language) {
    var named = new LinkedHashSet<ActIdentifier>();
    (inTheLanguage.isEmpty() ? versions : inTheLanguage)
        .forEach(each -> named.addAll(each.integrates()));
    amendments.forEach(each -> named.add(each.act()));
    return named.stream()
        .filter(each ->
            !each.equals(act) && !each.corrigendum() && inLanguage(amendments, each, language))
        .toList();
  }

  /**
   * The amending acts are in the sequence of their publication in the Official Journal, as the
   * consolidated text lists them. The oldest is first. Two acts of one day are in the sequence of
   * their CELEX numbers. An act for which Cellar gives no day of publication is last.
   *
   * @return the order of the amending acts of {@code act}: the oldest is first
   */
  @BusinessRule(group = RuleGroup.THE_HISTORY_OF_AN_ACT, name = "the-order-of-the-amending-acts")
  public static Comparator<ActIdentifier> orderOfTheAmendingActs(Act act) {
    return Comparator.comparing(
            (ActIdentifier each) -> published(act, each).orElse(null),
            Comparator.nullsLast(Comparator.<LocalDate>naturalOrder()))
        .thenComparing(ActIdentifier::celex);
  }

  /** Returns the day on which the Official Journal published {@code amending}. */
  public static Optional<LocalDate> published(Act act, ActIdentifier amending) {
    return act.publication(amending).map(Publication::journal).map(Publication.Journal::published);
  }

  /**
   * The changes of an amending act are Cellar's amendments of it that change the text in the
   * language. They are in the order of the latest text that is built: a change has the position of
   * its place in that text. A place that the text does not have has the position of the occurrence
   * that holds it. A change with neither is after the others. While no text is built, the changes
   * are in the order of the data.
   *
   * @param amendments Cellar's amendments of the act, in the order of the data
   * @param amending the amending act
   * @param language the language of the text
   * @param latest the eIds of the latest text that is built, in their order. Empty if no text is
   *     built.
   * @param places the place in that text of each change that it has ({@link Act#place})
   * @param holders the occurrence of that text that holds the place of each change, where the text
   *     does not have the place ({@link Places#aPlaceTheTextDoesNotHave})
   */
  @BusinessRule(group = RuleGroup.THE_HISTORY_OF_AN_ACT, name = "the-changes-of-an-amending-act")
  public static List<Amendment> changesOfAnAmendingAct(
      List<Amendment> amendments,
      ActIdentifier amending,
      Language language,
      List<String> latest,
      Map<Amendment, Found> places,
      Map<Amendment, Found> holders) {
    return amendments.stream()
        .filter(each -> each.act().equals(amending) && each.changes(language))
        .sorted(
            Comparator.comparing(change ->
                Optional.ofNullable(places.get(change))
                    .or(() -> Optional.ofNullable(holders.get(change)))
                    .map(found -> latest.indexOf(found.eIds().getFirst()))
                    .orElse(Integer.MAX_VALUE)))
        .toList();
  }

  /** Returns the tags of the latest text of {@code act} that is built, or empty if none is. */
  public static Optional<TextTags> latestBuiltText(
      Act act, Language language, Map<Version, TextTags> built) {
    return act.versions(language).reversed().stream()
        .map(built::get)
        .filter(Objects::nonNull)
        .findFirst();
  }

  /**
   * The corrigenda of an act that change its text in the language, in the order of their numbers. A
   * corrigendum is published only in the languages that it corrects.
   *
   * @param corrected the act that the corrigenda correct: the act itself or an amending act
   * @param named the acts that Cellar names for the act in the language: the acts that its versions
   *     in the language integrate, and the act of each amendment
   * @param amendments Cellar's amendments of the act, with the languages of each
   * @param publications how each act that Cellar names was published, with its titles
   * @param language the language of the text
   */
  @BusinessRule(group = RuleGroup.THE_HISTORY_OF_AN_ACT, name = "the-corrigenda-of-an-act")
  public static List<ActIdentifier> corrigendaOfAnAct(
      ActIdentifier corrected,
      Collection<ActIdentifier> named,
      List<Amendment> amendments,
      Map<ActIdentifier, Publication> publications,
      Language language) {
    return named.stream()
        .filter(each -> each.corrected().filter(corrected::equals).isPresent())
        .filter(each -> inLanguage(amendments, each, language))
        .filter(each ->
            Optional.ofNullable(publications.get(each))
                .map(publication -> publication.title(language).isPresent())
                .orElse(true))
        .sorted(Comparator.comparing(ActIdentifier::celex))
        .toList();
  }

  /**
   * Each text that includes an amending act shows changes of the act, together with the text before
   * it. An act with parts that apply from different days has more than one such text.
   *
   * @param amending the amending act
   * @param versions the versions of the act in the language, the oldest first ({@link
   *     Act#versions})
   * @return one step for each version that includes {@code amending}, the oldest first
   */
  @BusinessRule(group = RuleGroup.THE_HISTORY_OF_AN_ACT, name = "the-texts-of-an-amending-act")
  public static List<Step> textsOfAnAmendingAct(ActIdentifier amending, List<Version> versions) {
    var steps = new ArrayList<Step>();
    for (var i = 0; i < versions.size(); i++) {
      var later = versions.get(i);
      if (later.integrates().contains(amending)) {
        steps.add(new Step(later, i > 0 ? versions.get(i - 1) : null));
      }
    }
    return List.copyOf(steps);
  }

  /**
   * The occurrences of a change are those of the later text: the place itself, or else the
   * occurrences that the place is in. Only if the later text does not have the place are they those
   * of the earlier text.
   *
   * @param inTheLaterText the place of the change in the later text ({@link Act#place}). Null if
   *     that text does not have it.
   * @param inTheEarlierText the same for the earlier text
   */
  @BusinessRule(group = RuleGroup.THE_HISTORY_OF_AN_ACT, name = "the-occurrences-of-a-change")
  public static List<String> occurrencesOfAChange(
      @Nullable Found inTheLaterText, @Nullable Found inTheEarlierText) {
    var found = inTheLaterText != null ? inTheLaterText : inTheEarlierText;
    return found == null ? List.of() : found.eIds();
  }

  /**
   * For a change with no tag, the data does not say which act of the version made it: the amending
   * act, or one of the other acts that its first version integrates. Corrigenda do not count.
   *
   * @param texts the texts of {@code amending}
   */
  @BusinessRule(group = RuleGroup.THE_HISTORY_OF_AN_ACT, name = "the-other-acts-of-its-version")
  public static List<ActIdentifier> otherActsOfItsVersion(
      ActIdentifier amending, List<Step> texts) {
    return texts.stream()
        .findFirst()
        .map(Step::later)
        .map(Version::integrates)
        .orElseGet(List::of)
        .stream()
        .filter(each -> !each.corrigendum() && !each.equals(amending))
        .toList();
  }

  /**
   * The acts that changed one provision of the text: the acts with a change at it, at a part of it
   * that the text does not number, or at an occurrence that holds it, and the acts that the text
   * tags it with. The place of a change is its place by the rules of places ({@link Act#places}): a
   * change whose place is a deleted provision that the text keeps is not a change of a live
   * provision with the same number. The history names only acts that the text includes. Each act
   * counts once. The newest act is first.
   *
   * @param act the act itself. It is not in its own history.
   * @param provision the provision of the text
   * @param places the place of each change in the text ({@link Act#places})
   * @param tags the acts of the tags of the provision ({@link TextTags#tagsOf})
   * @param included the acts that the text includes
   * @param order the order of the amending acts, the oldest first ({@link #orderOfTheAmendingActs})
   */
  @BusinessRule(
      group = RuleGroup.THE_HISTORY_OF_AN_ACT,
      name = "the-history-of-a-provision",
      revision = 6)
  public static ProvisionHistory historyOfAProvision(
      ActIdentifier act,
      Language language,
      ProvisionId.Occurrence provision,
      List<PlacedChange> places,
      Set<ActIdentifier> tags,
      Set<ActIdentifier> included,
      Comparator<ActIdentifier> order) {
    var newestFirst = order.reversed();
    var occurrence = provision.eId();
    var changes =
        places.stream()
            .filter(
                each -> included.contains(each.change().act()) && each.change().changes(language))
            .filter(each -> {
              var live = each.place().live();
              return live.contains(occurrence)
                  || (!each.place().within()
                      && live.stream().anyMatch(holder -> Amended.in(occurrence, holder)));
            })
            .map(PlacedChange::change)
            .sorted(Comparator.comparing(Amendment::act, newestFirst))
            .toList();
    var tagging = tagging(act, tags, changes, newestFirst);
    return new ProvisionHistory(
        provision, historyActs(changes, tagging, newestFirst), changes, tagging, List.of());
  }

  /**
   * The history of a deleted provision that the text keeps is its own history: the changes whose
   * place is the deleted provision ({@link Act#places}). Where the text has no live provision at
   * its number, each change at that number is a change of the deleted provision. For example, the
   * text of 2015/1998 of 22 March 2026 has only the deleted point 6.8.1.7, which 2026/449 deleted,
   * and its history also has the changes of 2021/255 and 2020/910 at that point. The history names
   * only acts that the text includes. The newest act is first.
   *
   * <p>The text tags the deleted provision with the act that deleted it. Where Cellar has no change
   * of that act at the deleted provision, the act deleted it, as its tag says. The day of the
   * deletion is the day of the changes of that act at the provisions that hold the deleted
   * provision. For example, 810/2009 deleted point (b) of Article 4(1) of 767/2008. Cellar names an
   * amendment of 810/2009 at Article 4(1), from 5 April 2010, and no change at point (b).
   *
   * @param act the act itself. It is not in its own history.
   * @param provision the deleted provision, as a kept deletion of {@code text}
   * @param places the place of each change in the text ({@link Act#places})
   * @param text the tags of the text
   * @param included the acts that the text includes
   * @param order the order of the amending acts, the oldest first ({@link #orderOfTheAmendingActs})
   */
  @BusinessRule(
      group = RuleGroup.THE_HISTORY_OF_AN_ACT,
      name = "the-history-of-a-deleted-provision",
      revision = 4)
  public static ProvisionHistory historyOfADeletedProvision(
      ActIdentifier act,
      Language language,
      ProvisionId.Deleted provision,
      List<PlacedChange> places,
      TextTags text,
      Set<ActIdentifier> included,
      Comparator<ActIdentifier> order) {
    var newestFirst = order.reversed();
    var eId = provision.eId();
    var live = text.live(eId);
    var changes =
        places.stream()
            .filter(
                each -> included.contains(each.change().act()) && each.change().changes(language))
            .filter(each ->
                each.place().eIds().contains(eId)
                    && (!live || each.place().keptDeletions().contains(eId)))
            .map(PlacedChange::change)
            .sorted(Comparator.comparing(Amendment::act, newestFirst))
            .toList();
    var named = changes.stream().map(Amendment::act).collect(Collectors.toUnmodifiableSet());
    var deletions =
        text.deletedOccurrences().entrySet().stream()
            .filter(each -> each.getValue().contains(eId))
            .map(Map.Entry::getKey)
            .filter(each -> !each.equals(act) && !named.contains(each))
            .sorted(newestFirst)
            .map(deleting ->
                new ProvisionHistory.Deletion(
                    deleting,
                    places.stream()
                        .filter(each ->
                            each.change().act().equals(deleting) && each.change().changes(language))
                        .filter(each ->
                            !each.place().within()
                                && each.place().live().stream()
                                    .anyMatch(holder -> Amended.in(eId, holder)))
                        .map(PlacedChange::change)
                        .toList()))
            .toList();
    return new ProvisionHistory(
        provision,
        historyActs(
            changes, deletions.stream().map(ProvisionHistory.Deletion::act).toList(), newestFirst),
        changes,
        List.of(),
        deletions);
  }

  /**
   * The title of the act has a history: the changes that Cellar names at the title, and the acts
   * that the text tags in the title. Cellar names the title by the code {@code TIT} alone ({@link
   * Location#isTheTitle}). For example, 2019/2034 replaced the title of Directive 2013/36, from 25
   * December 2019. The history names only acts that the text includes.
   *
   * @param act the act itself. It is not in its own history.
   * @param title the title of the act
   * @param amendments Cellar's amendments of the act
   * @param tags the acts that the text tags in the title
   * @param included the acts that the text includes
   * @param order the order of the amending acts, the oldest first ({@link #orderOfTheAmendingActs})
   */
  @BusinessRule(
      group = RuleGroup.THE_HISTORY_OF_AN_ACT,
      name = "the-history-of-the-title",
      revision = 2)
  public static ProvisionHistory historyOfTheTitle(
      ActIdentifier act,
      Language language,
      ProvisionId.Title title,
      List<Amendment> amendments,
      Set<ActIdentifier> tags,
      Set<ActIdentifier> included,
      Comparator<ActIdentifier> order) {
    var newestFirst = order.reversed();
    var changes =
        amendments.stream()
            .filter(amendment ->
                included.contains(amendment.act())
                    && amendment.changes(language)
                    && amendment.location().isTheTitle())
            .sorted(Comparator.comparing(Amendment::act, newestFirst))
            .toList();
    var tagging = tagging(act, tags, changes, newestFirst);
    return new ProvisionHistory(
        title, historyActs(changes, tagging, newestFirst), changes, tagging, List.of());
  }

  /**
   * Returns the acts of {@code tags} that have no change in {@code changes}, newest first. The act
   * itself is left out.
   */
  private static List<ActIdentifier> tagging(
      ActIdentifier act,
      Collection<ActIdentifier> tags,
      List<Amendment> changes,
      Comparator<ActIdentifier> newestFirst) {
    var named = changes.stream().map(Amendment::act).collect(Collectors.toUnmodifiableSet());
    return tags.stream()
        .filter(each -> !each.equals(act) && !named.contains(each))
        .sorted(newestFirst)
        .toList();
  }

  /** Returns the acts of the changes and tags, each one time, newest first. */
  private static List<ActIdentifier> historyActs(
      List<Amendment> changes, List<ActIdentifier> tags, Comparator<ActIdentifier> newestFirst) {
    var acts = new HashSet<>(tags);
    changes.forEach(change -> acts.add(change.act()));
    return acts.stream().sorted(newestFirst).toList();
  }

  /**
   * The amending acts between two days are those that the text of the later day includes and the
   * text of the earlier day does not, in the order of the amending acts. For one provision, they
   * are those of them that are in the history of the provision.
   *
   * @param included the acts that the versions after the version of the earlier day, up to and
   *     including the version of the later day, include. Null if one of the days is before the
   *     first version of the act: the act has no text on that day.
   * @param amendingActs the amending acts of the act, oldest first
   * @param provision the history of the one provision, or null for the whole act
   * @return the amending acts between the days, oldest first. Empty if one of the days is before
   *     the first version of the act.
   */
  @BusinessRule(
      group = RuleGroup.THE_HISTORY_OF_AN_ACT,
      name = "the-amending-acts-between-two-days")
  public static Optional<List<ActIdentifier>> amendingActsBetweenTwoDays(
      @Nullable Collection<ActIdentifier> included,
      List<ActIdentifier> amendingActs,
      @Nullable ProvisionHistory provision) {
    if (included == null) {
      return Optional.empty();
    }
    var changed = provision == null ? null : Set.copyOf(provision.acts());
    return Optional.of(
        amendingActs.stream()
            .filter(included::contains)
            .filter(each -> changed == null || changed.contains(each))
            .toList());
  }

  /**
   * An amending act changes the act on each day from which a part of it applies. An act that is
   * only in force has the day of its entry into force. An act whose day Cellar does not give has no
   * day.
   *
   * @param amendingActs the amending acts of the act, oldest first, with when each applies
   */
  @BusinessRule(group = RuleGroup.THE_HISTORY_OF_AN_ACT, name = "the-days-of-change")
  public static SortedMap<LocalDate, List<ActIdentifier>> daysOfChange(
      List<ActOverTime.Amending> amendingActs) {
    var days = new TreeMap<LocalDate, List<ActIdentifier>>();
    for (var each : amendingActs) {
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
   * Returns the changes that Cellar annotates at each occurrence of a text that change it in {@code
   * language}, by the eId of the occurrence. A change whose place is a deleted provision that the
   * text keeps is not at the live provision with the same eId ({@link Location.Found#live}).
   *
   * @param included the acts that the text includes
   * @param places the place of each change in the text ({@link Act#places})
   */
  public static Map<String, List<Amendment>> changedOccurrences(
      List<PlacedChange> places, Language language, Set<ActIdentifier> included) {
    var byOccurrence = new LinkedHashMap<String, List<Amendment>>();
    for (var each : places) {
      if (included.contains(each.change().act()) && each.change().changes(language)) {
        each.place()
            .live()
            .forEach(eId ->
                byOccurrence.computeIfAbsent(eId, _ -> new ArrayList<>()).add(each.change()));
      }
    }
    return byOccurrence;
  }

  /**
   * Returns whether {@code amending} can change the text in {@code language}.
   *
   * @param amendments Cellar's amendments of the act, with the languages of each
   */
  static boolean inLanguage(List<Amendment> amendments, ActIdentifier amending, Language language) {
    var own = amendments.stream().filter(each -> each.act().equals(amending)).toList();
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
