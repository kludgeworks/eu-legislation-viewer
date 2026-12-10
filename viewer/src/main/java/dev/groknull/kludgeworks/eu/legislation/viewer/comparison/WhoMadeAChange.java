// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import dev.groknull.kludgeworks.eu.legislation.rules.BusinessRule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amended;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Inclusions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Timeline;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Tag;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

/**
 * The feature "Who made a change": one function for each of its rules. A rule reads facts and gives
 * one new fact: the tags of an occurrence, Cellar's amendments of it, the acts that each text
 * includes, or a fact that an earlier rule gave. It does not call another rule.
 *
 * <ul>
 *   <li>{@link Attribution#of} applies the rules that tell who made a difference.
 *   <li>The differ applies the rules of the tags when it reads the two texts.
 * </ul>
 */
public final class WhoMadeAChange {

  private WhoMadeAChange() {}

  /**
   * A sidenote can name only the acts between the two texts: the acts that the texts after the
   * earlier text include, to the later text. A tag or an amendment can name an act that the earlier
   * text includes. The sidenote names that act only for a part of it that starts to apply between
   * the two texts ({@link #actNamedForAPart}).
   *
   * @param betweenTheTexts whether the act is between the two texts
   * @param namedForAPart whether the act is named for a part that applies between the two texts
   * @return whether a sidenote can name the act
   */
  @BusinessRule(group = RuleGroup.WHO_MADE_A_CHANGE, name = "only-acts-between-the-texts")
  public static boolean onlyActsBetweenTheTexts(boolean betweenTheTexts, boolean namedForAPart) {
    return betweenTheTexts || namedForAPart;
  }

  /**
   * The later text does not have a deleted occurrence, so the occurrence has no tags of its own
   * that tell which act deleted it. Other tags can tell it:
   *
   * <ul>
   *   <li>If the later text keeps the occurrence as a kept deletion, the act of that deletion
   *       deleted it.
   *   <li>If not, an act that replaced the whole occurrence around it deleted it with the rest: the
   *       nearest such occurrence.
   * </ul>
   *
   * <p>If neither applies, no tag names the act.
   *
   * @param ofTheKeptDeletion the tags of the kept deletion. Null if the later text does not keep
   *     the occurrence.
   * @param ofReplacementsAround the tags that say that an act replaced an occurrence around it
   *     whole, for each such occurrence, the nearest first
   */
  @BusinessRule(
      group = RuleGroup.WHO_MADE_A_CHANGE,
      name = "who-deleted-an-occurrence",
      revision = 2)
  public static List<Tag> whoDeletedAnOccurrence(
      @Nullable List<Tag> ofTheKeptDeletion, List<List<Tag>> ofReplacementsAround) {
    if (ofTheKeptDeletion != null) {
      return ofTheKeptDeletion;
    }
    return ofReplacementsAround.stream()
        .filter(tags -> !tags.isEmpty())
        .findFirst()
        .orElseGet(List::of);
  }

  /**
   * For each text, the tags decide which acts the sidenote names. Cellar names the acts of a text
   * only if no tag names an act of that text.
   *
   * @param byTags the acts that the tags name, each with its modification, in order
   * @param byCellar the acts that Cellar's amendments name, each with its modification, in order
   * @param textOf the first text that has each act, for each act that a text between the two texts
   *     has
   * @return the acts that the sidenote names: those of the tags, then those that only Cellar names
   */
  @BusinessRule(group = RuleGroup.WHO_MADE_A_CHANGE, name = "tags-else-cellar", revision = 2)
  public static Map<ActIdentifier, Modification> tagsElseCellar(
      Map<ActIdentifier, Modification> byTags,
      Map<ActIdentifier, Modification> byCellar,
      Map<ActIdentifier, Version> textOf) {
    var tagged = new LinkedHashSet<Version>();
    byTags.keySet().stream().map(textOf::get).filter(text -> text != null).forEach(tagged::add);
    var named = new LinkedHashMap<>(byTags);
    byCellar.forEach((act, modification) -> {
      var text = textOf.get(act);
      if (!named.containsKey(act) && (text == null || !tagged.contains(text))) {
        named.put(act, modification);
      }
    });
    return named;
  }

  /**
   * Acts whose tags say that they replaced the same occurrence changed it together. The occurrence
   * can be the occurrence itself or an occurrence around it. If one act replaced the occurrence
   * after the other, only its own tag would be there.
   *
   * @param tags the tags of the occurrence
   * @param between the acts between the two texts
   * @return the acts that changed the occurrence together. Each set has two or more acts.
   */
  @BusinessRule(group = RuleGroup.WHO_MADE_A_CHANGE, name = "acts-changed-together", revision = 2)
  public static List<Set<ActIdentifier>> actsChangedTogether(
      List<Tag> tags, Collection<ActIdentifier> between) {
    var byOccurrence = new LinkedHashMap<Optional<String>, Set<ActIdentifier>>();
    for (var tag : tags) {
      var each = new ActIdentifier(tag.act());
      if (tag.modification() == Modification.REPLACED && between.contains(each)) {
        byOccurrence
            .computeIfAbsent(Optional.ofNullable(tag.in()), in -> new LinkedHashSet<>())
            .add(each);
      }
    }
    return byOccurrence.values().stream().filter(acts -> acts.size() > 1).toList();
  }

  /**
   * If no tag and no amendment in Cellar names an act for a difference, the sidenote does not guess
   * the act. It names the acts of which one made the change if two or more acts that are not
   * corrigenda are between the two texts, and one text is the first text that includes each of
   * them.
   *
   * @param included the acts that each text includes
   * @param from the version of the earlier text
   * @param to the version of the later text
   * @return the acts of which one made the change, in the order of the text that first includes
   *     them. Empty if the conditions are not true: the sidenote then names no act, and names the
   *     first text that has the change ({@link #firstTextWithTheChange}).
   */
  @BusinessRule(group = RuleGroup.WHO_MADE_A_CHANGE, name = "no-act-named")
  public static List<ActIdentifier> noActNamed(Inclusions included, Version from, Version to) {
    var candidates =
        included.between(from, to).stream().filter(each -> !each.corrigendum()).toList();
    var texts =
        candidates.stream()
            .map(each -> Applicability.firstIncluding(included, from, to, each))
            .flatMap(Optional::stream)
            .distinct()
            .toList();
    if (candidates.size() < 2 || texts.size() != 1) {
      return List.of();
    }
    return included.of(texts.getFirst()).stream().filter(candidates::contains).toList();
  }

  /**
   * If the sidenote names no act for a difference ({@link #noActNamed}), it names the first text
   * that has the change. That text is the later text of the first pair of neighbouring texts, after
   * the earlier text and up to the later text, whose comparison has a difference with the same
   * identity: a deletion of the occurrence, or another change of the occurrence of the later text
   * ({@link DifferenceId}). A pair whose texts are not both built is passed over.
   *
   * @param timeline the versions of the act in the language
   * @param from the version of the earlier text
   * @param to the version of the later text
   * @param changes the identities of the differences of the changes
   * @param differing for a version, the identities of the differences between the text of the
   *     version before it and its own text, or empty if the two texts are not both built
   * @return the version whose text first has each change, by the identity of its difference. A
   *     change that no pair has is not in the result.
   */
  @BusinessRule(
      group = RuleGroup.WHO_MADE_A_CHANGE,
      name = "first-text-with-the-change",
      revision = 3)
  public static Map<DifferenceId, Version> firstTextWithTheChange(
      Timeline timeline,
      Version from,
      Version to,
      Set<DifferenceId> changes,
      Function<Version, Optional<Set<DifferenceId>>> differing) {
    var found = new HashMap<DifferenceId, Version>();
    if (changes.isEmpty()) {
      return found;
    }
    // The comparison itself is the only pair: each of its changes appears in the later text.
    if (timeline.predecessor(to).filter(from::equals).isPresent()) {
      changes.forEach(change -> found.put(change, to));
      return found;
    }
    for (var version : timeline.versions()) {
      if (!version.date().isAfter(from.date()) || version.date().isAfter(to.date())) {
        continue;
      }
      differing.apply(version).stream()
          .flatMap(Set::stream)
          .filter(changes::contains)
          .forEach(change -> found.putIfAbsent(change, version));
      if (found.size() == changes.size()) {
        break;
      }
    }
    return found;
  }

  /**
   * The amendments of an occurrence in Cellar include those of an occurrence around it. If the
   * comparison shows the whole occurrence as inserted or deleted, they also include those of the
   * occurrences in it. A point numbered under a point, which the text keeps beside it, counts as in
   * it ({@link Amended#of}). An amendment at the number of a deleted provision that a text keeps,
   * by the act that deleted it, is not an amendment of a live provision with the same number
   * ({@link dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act#amended}).
   *
   * <p>{@code amended} has the amendments by eId. A deletion is at the occurrence of the earlier
   * text, so the deletion of a kept provision is also at the eId of a live provision of the later
   * text with the same number. The live provision does not take it. For example, Cellar names a
   * deletion of 2019/103 at point 6.1.3 of the annex of 2015/1998. The text of 1 January 2026 keeps
   * that point, deleted by 2019/103, before the point 6.1.3 that 2022/1174 inserted.
   *
   * <p>At such a number, an act that came before the live provision did not change it ({@link
   * #liveProvisionStartsAtItsInsertion}).
   *
   * @param amended Cellar's amendments that count, by occurrence
   * @param difference the difference of the occurrence
   * @param later the tags of the later text
   * @param included the acts that each version includes
   * @param from the version of the earlier text
   * @param to the version of the later text
   */
  @BusinessRule(
      group = RuleGroup.WHO_MADE_A_CHANGE,
      name = "amendments-around-and-in-an-occurrence",
      revision = 3)
  public static List<Amendment> amendmentsAroundAndInside(
      Amended amended,
      Difference difference,
      TextTags later,
      Inclusions included,
      Version from,
      Version to) {
    var found = amended.of(difference.eId(), difference.kind() != Kind.CHANGED);
    if (difference.kind() == Kind.DELETED) {
      return found;
    }
    var atTheNumber = amended.byOccurrence().getOrDefault(difference.eId(), List.of());
    var texts =
        included.timeline().versions().stream()
            .filter(v -> v.date().isAfter(from.date()) && !v.date().isAfter(to.date()))
            .toList();
    Function<ActIdentifier, @Nullable LocalDate> firstIncluded =
        act ->
            texts.stream()
                .filter(v -> included.includes(v, act))
                .findFirst()
                .map(Version::date)
                .orElse(null);
    var keptDeletion =
        later.deletedOccurrences().values().stream()
            .anyMatch(eIds -> eIds.contains(difference.eId()));
    var inserted =
        keptDeletion
            ? later.insertedWhole(difference.eId()).stream()
                .map(firstIncluded)
                .filter(Objects::nonNull)
                .min(Comparator.naturalOrder())
                .orElse(null)
            : null;
    return found.stream()
        .filter(each ->
            !atTheNumber.contains(each)
                || !later.deletedOccurrencesOf(each.act()).contains(difference.eId()))
        .filter(
            each -> liveProvisionStartsAtItsInsertion(firstIncluded.apply(each.act()), inserted))
        .toList();
  }

  /**
   * A number can be the number of a deleted provision that the later text keeps, and of a live
   * provision after it. An act changes the live provision only from the act that inserted it. An
   * act that a text includes before the first text with the inserting act changed the deleted
   * provision, or the provisions around it, not the live provision. For example, the text of 1
   * January 2026 of 2015/1998 keeps point 6.1.3, deleted by 2019/103, before the point 6.1.3 that
   * 2022/1174 inserted. Cellar names 2019/413 at chapter 6, and the text of 15 March 2021 first
   * includes 2019/413. The text of 1 July 2022 first includes 2022/1174. So 2019/413 did not change
   * the live point 6.1.3.
   *
   * @param firstIncluded the date of the first text between the two texts that includes the act.
   *     Null if none does.
   * @param insertionFirstIncluded the same date for the act that inserted the live provision. Null
   *     if the later text keeps no deleted provision with its number, or if no text between the two
   *     texts includes an act that the tags of the provision name as inserting it.
   * @return whether the act can have changed the live provision
   */
  @BusinessRule(
      group = RuleGroup.WHO_MADE_A_CHANGE,
      name = "live-provision-starts-at-its-insertion")
  public static boolean liveProvisionStartsAtItsInsertion(
      @Nullable LocalDate firstIncluded, @Nullable LocalDate insertionFirstIncluded) {
    return insertionFirstIncluded == null
        || firstIncluded == null
        || !firstIncluded.isBefore(insertionFirstIncluded);
  }

  /**
   * A difference that only corrigenda made is a correction, not an amendment. A difference that an
   * amending act made, alone or together with a corrigendum, is not a correction. Nor is a
   * difference that no known act made.
   *
   * @param acts the acts that made the difference
   * @return whether the difference is a correction
   */
  @BusinessRule(group = RuleGroup.WHO_MADE_A_CHANGE, name = "corrigendum-corrects")
  public static boolean corrigendumCorrects(List<ActIdentifier> acts) {
    return !acts.isEmpty() && acts.stream().allMatch(ActIdentifier::corrigendum);
  }

  /**
   * The acts are in steps, one step for each text that first includes them, oldest first. Each step
   * has its acts in the order that its text lists them. An act that is named for a part and that
   * its text does not list comes after them.
   *
   * @param textsBetween the versions after the earlier text, up to the later text, in order
   * @param textOf the text of the step of each act
   * @param included the acts that each text includes
   * @param forPart the acts that are named for a part, in order
   * @return the steps: each text that has acts, with its acts
   */
  @BusinessRule(group = RuleGroup.WHO_MADE_A_CHANGE, name = "one-step-for-each-text", revision = 2)
  public static List<Map.Entry<Version, List<ActIdentifier>>> oneStepForEachText(
      List<Version> textsBetween,
      Map<ActIdentifier, Version> textOf,
      Inclusions included,
      List<ActIdentifier> forPart) {
    var steps = new ArrayList<Map.Entry<Version, List<ActIdentifier>>>();
    for (var version : textsBetween) {
      var step = new ArrayList<ActIdentifier>();
      included.of(version).stream()
          .filter(each -> version.equals(textOf.get(each)))
          .forEach(step::add);
      forPart.stream()
          .filter(each -> version.equals(textOf.get(each)) && !step.contains(each))
          .forEach(step::add);
      if (!step.isEmpty()) {
        steps.add(Map.entry(version, List.copyOf(step)));
      }
    }
    return steps;
  }

  /**
   * The act that the tags name was the last act to change the occurrence. So its step is in no text
   * before the texts of the acts that only Cellar names, even if an earlier text includes it. If it
   * changed the occurrence together with other acts, its step is in the first such text that has
   * all of them.
   *
   * @param act the act that the tags name
   * @param together the acts that changed the occurrence together with it, with the act itself
   * @param lastTextOfCellarsActs the date of the last text of the acts that only Cellar names. Null
   *     if Cellar names no other act.
   * @param textsBetween the versions after the earlier text, up to the later text, in order
   * @param included the acts that each text includes
   * @return the text of the step of the act, or empty if no text between the two texts has it
   */
  @BusinessRule(group = RuleGroup.WHO_MADE_A_CHANGE, name = "tagged-act-was-last")
  public static Optional<Version> taggedActWasLast(
      ActIdentifier act,
      Set<ActIdentifier> together,
      @Nullable LocalDate lastTextOfCellarsActs,
      List<Version> textsBetween,
      Inclusions included) {
    var after =
        textsBetween.stream()
            .filter(v -> lastTextOfCellarsActs == null || !v.date().isBefore(lastTextOfCellarsActs))
            .toList();
    return after.stream()
        .filter(v -> included.of(v).containsAll(together))
        .findFirst()
        .or(() -> after.stream().filter(v -> included.includes(v, act)).findFirst())
        .or(() -> textsBetween.stream().filter(v -> included.includes(v, act)).findFirst());
  }

  /**
   * A sidenote names each act with what the act did to the occurrence in its step. The first item
   * that applies to the step gives its modification:
   *
   * <ol>
   *   <li>corrected: the step of a corrigendum
   *   <li>inserted: the first step of an inserted occurrence
   *   <li>deleted: the last step of a deleted occurrence
   *   <li>replaced or renumbered: another step, as the act's tag says
   *   <li>amended: another step. The act inserted words in an occurrence that is still there, or
   *       deleted words from it.
   * </ol>
   *
   * @param kind the kind of the difference
   * @param first whether the step is the first step
   * @param last whether the step is the last step
   * @param act the first act of the step
   * @param tagged the modification that the act's tag, or Cellar, gives
   */
  @BusinessRule(
      group = RuleGroup.WHO_MADE_A_CHANGE,
      name = "modification-of-each-step",
      revision = 2)
  public static Modification modificationOfEachStep(
      Kind kind, boolean first, boolean last, ActIdentifier act, Modification tagged) {
    if (act.corrigendum()) {
      return Modification.CORRECTED;
    }
    if (first && kind == Kind.INSERTED) {
      return Modification.INSERTED;
    }
    if (last && kind == Kind.DELETED) {
      return Modification.DELETED;
    }
    return tagged == Modification.REPLACED || tagged == Modification.RENUMBERED
        ? tagged
        : Modification.AMENDED;
  }

  /**
   * If the data names no act for a difference, the modification tells what happened to the
   * occurrence: inserted, deleted, or amended for an occurrence in both texts with different words.
   *
   * @param kind the kind of the difference
   */
  @BusinessRule(
      group = RuleGroup.WHO_MADE_A_CHANGE,
      name = "modification-without-an-act",
      revision = 3)
  public static Modification modificationWithoutAnAct(Kind kind) {
    return switch (kind) {
      case INSERTED -> Modification.INSERTED;
      case DELETED -> Modification.DELETED;
      case CHANGED -> Modification.AMENDED;
    };
  }

  /**
   * An earlier text can include an act already. The act can change the text again when a later part
   * of the act starts to apply. The sidenote names the act for the change if the occurrence has the
   * tag of the act, and one of the dates of the act falls after the earlier day, up to and on the
   * later day. For example, 2024/1619 on 2013/36 from 17 January 2025 to 11 January 2026: the act
   * is included from July 2024, and a part of it applies from 11 January 2026.
   *
   * <p>A tag can also be new only because the earlier text has no tags. The date tells these apart.
   *
   * @param datesBetweenTheTexts the days of the dates of the act after the earlier day, up to and
   *     on the later day
   * @param textsBetween the versions after the earlier text, up to the later text, in order
   * @return the text that takes the part in: the first text from the first of those days. Empty if
   *     the act has no such date.
   */
  @BusinessRule(group = RuleGroup.WHO_MADE_A_CHANGE, name = "act-named-for-a-part")
  public static Optional<Version> actNamedForAPart(
      Set<LocalDate> datesBetweenTheTexts, List<Version> textsBetween) {
    return datesBetweenTheTexts.stream()
        .min(Comparator.naturalOrder())
        .flatMap(day -> textsBetween.stream().filter(v -> !v.date().isBefore(day)).findFirst());
  }

  /**
   * If the text has no tag for an act, Cellar gives the act's amendment of the occurrence a role.
   * The role tells what the act did: a replacement replaced, an addition inserted, a deletion or a
   * repeal deleted, an amendment amended.
   *
   * <p>A role that changes when the words apply, not the words (an extension, a suspension, a
   * deferral), or that Cellar does not type, gives no modification of the words. Such an amendment
   * never reaches a sidenote: only the amendments that change the words count.
   *
   * @param role the role of the amendment
   * @throws IllegalArgumentException for a role that does not change the words
   */
  @BusinessRule(
      group = RuleGroup.WHO_MADE_A_CHANGE,
      name = "modification-from-cellar",
      revision = 2)
  public static Modification modificationFromCellar(Amendment.Role role) {
    return switch (role) {
      case REPLACEMENT -> Modification.REPLACED;
      case DELETION, REPEAL -> Modification.DELETED;
      case AMENDMENT -> Modification.AMENDED;
      case ADDITION -> Modification.INSERTED;
      case EXTENSION, SUSPENSION, DEFERRAL, OTHER ->
          throw new IllegalArgumentException(
              "A "
                  + role
                  + " does not change the words, so it has no modification: only an amendment that"
                  + " changes the words reaches a sidenote");
    };
  }

  /**
   * An act can change an occurrence only while the law has the occurrence: up to the act that
   * deleted it, as Cellar records it. The law has it up to the first text that includes one of
   * Cellar's deletions or repeals of it. A consolidated text can still print it after that. An act
   * that a later text first includes changed the occurrence around it, or what took its place, not
   * the occurrence. If nothing takes it out, each act can have changed it.
   *
   * @param firstIncluded the date of the first text between the two texts that includes the act.
   *     Null if none does.
   * @param removalsFirstIncluded the same date for each act that took the occurrence out of the law
   * @return whether the act can have changed the occurrence
   */
  @BusinessRule(group = RuleGroup.WHO_MADE_A_CHANGE, name = "act-changes-only-what-the-law-has")
  public static boolean actChangesOnlyWhatTheLawHas(
      @Nullable LocalDate firstIncluded, List<LocalDate> removalsFirstIncluded) {
    var removed = removalsFirstIncluded.stream().min(Comparator.naturalOrder());
    return removed.isEmpty() || firstIncluded == null || !firstIncluded.isAfter(removed.get());
  }

  /**
   * The differing tables of one consecutive version step {@code from -> to}, keyed by occurrence
   * {@code eId}.
   */
  public record StepTables(
      Version from, Version to, Map<String, Difference.OccurrenceTables> byEId) {
    public StepTables {
      byEId = Map.copyOf(byEId);
    }
  }

  /** One consecutive step where a table cell or whole row changed, was inserted, or was deleted. */
  public record CellStep(
      Version from,
      Version to,
      Kind kind,
      List<Difference.Tag> tags,
      List<Difference.Tag> earlierTags) {
    public CellStep {
      tags = List.copyOf(tags);
      earlierTags = List.copyOf(earlierTags);
    }
  }

  /** Result of attributing one cell or whole row across its change steps. */
  public record CellAttributionResult(Attribution attribution, @Nullable Version appeared) {}

  /**
   * Returns the tags of a cell or a row of a table. A cell or a row without tags of its own takes
   * the tags of the nearest part around it that has some: its row, its table, and then the
   * occurrence that holds the table. The tags of that occurrence are those of its words outside its
   * tables, or else those of the nearest occurrence around it ({@link
   * dev.groknull.kludgeworks.eu.legislation.viewer.content.Tagging#tagsOf}).
   *
   * @param cell the tags in the cell
   * @param row the tags on its row
   * @param table the tags on its table
   * @param occurrence the tags of the occurrence that holds the table
   */
  @BusinessRule(
      group = RuleGroup.WHO_MADE_A_CHANGE,
      name = "tags-of-a-cell-and-a-row",
      revision = 2)
  public static List<Difference.Tag> tagsOfACell(
      List<Difference.Tag> cell,
      List<Difference.Tag> row,
      List<Difference.Tag> table,
      List<Difference.Tag> occurrence) {
    for (var tags : List.of(cell, row, table)) {
      if (!tags.isEmpty()) {
        return tags;
      }
    }
    return occurrence;
  }

  /**
   * Returns the own tags of a row of a table: the tags on the row, else the tags that each of its
   * tagged cells has, where they all have the same. Cells with different tags give the row no tags
   * of its own: each of them has its own line.
   */
  @BusinessRule(
      group = RuleGroup.WHO_MADE_A_CHANGE,
      name = "tags-of-a-cell-and-a-row",
      revision = 2)
  public static List<Difference.Tag> tagsOfARow(Difference.TableRow row) {
    if (!row.tags().isEmpty()) {
      return row.tags();
    }
    var shared = cellTagsOf(row);
    return shared.size() == 1 ? shared.getFirst() : List.of();
  }

  /** Returns the distinct tags of the tagged cells of {@code row}, in the order of the cells. */
  public static List<List<Difference.Tag>> cellTagsOf(Difference.TableRow row) {
    return row.cells().stream()
        .map(Difference.TableCell::tags)
        .filter(tags -> !tags.isEmpty())
        .distinct()
        .toList();
  }

  /**
   * Joins a cell's or whole row's position across consecutive steps using {@code (occurrence eId,
   * cell position)} in the shared intermediate texts. Because the later text of one step is the
   * earlier text of the next, an unchanged row or cell shifts only by insertions and deletions
   * before it. A cell keeps its column while the row has the same number of cells, also when the
   * words of the column change. An inserted column starts its chain at that step and carries no
   * history before it.
   *
   * @param eId the eId of the enclosing difference
   * @param tableIndex 0-based table index in the endpoint later text (or earlier text if deleted)
   * @param rowIndex 0-based row index in the endpoint later text (or earlier text if deleted)
   * @param cellIndex 0-based cell index in the endpoint later text (or earlier text if deleted), or
   *     {@code -1} when tracing a whole row coordinate
   * @param deleted whether the endpoint cell or row is absent from the endpoint later text
   * @param fallbackTags the tags of the endpoint cell or row ({@link #tagsOfACell}), used when no
   *     step tables are provided
   * @param fallbackEarlierTags the earlier tags of the endpoint cell or row
   * @param steps consecutive step table summaries in chronological order, or empty for a single
   *     endpoint comparison
   * @param from endpoint earlier version (used when {@code steps} is empty)
   * @param to endpoint later version (used when {@code steps} is empty)
   * @return chronological list of {@link CellStep}s where this cell or row changed
   */
  @BusinessRule(
      group = RuleGroup.WHO_MADE_A_CHANGE,
      name = "the-same-cell-in-each-text",
      revision = 2)
  public static List<CellStep> tableCellSteps(
      String eId,
      int tableIndex,
      int rowIndex,
      int cellIndex,
      boolean deleted,
      Kind endpointKind,
      List<Difference.Tag> fallbackTags,
      List<Difference.Tag> fallbackEarlierTags,
      List<StepTables> steps,
      Version from,
      Version to) {
    if (steps.isEmpty()) {
      return List.of(new CellStep(from, to, endpointKind, fallbackTags, fallbackEarlierTags));
    }
    return deleted
        ? traceForward(eId, tableIndex, rowIndex, cellIndex, steps)
        : traceBackward(eId, tableIndex, rowIndex, cellIndex, steps);
  }

  private static List<CellStep> traceBackward(
      String eId, int tableIdx, int rowIdx, int cellIdx, List<StepTables> steps) {
    var collected = new ArrayList<CellStep>();
    int curTable = tableIdx;
    int curRow = rowIdx;
    int curCell = cellIdx;

    for (int i = steps.size() - 1; i >= 0; i--) {
      var step = steps.get(i);
      var occ = step.byEId().get(eId);
      if (occ == null || occ.tables().isEmpty()) {
        continue;
      }
      var foundTable = findLaterTable(occ.tables(), curTable);
      if (foundTable == null) {
        curTable = shiftLaterTableBackward(occ.tables(), curTable);
        continue;
      }
      if (foundTable.index().earlier() == -1) {
        var row = findLaterRow(foundTable.rows(), curRow);
        var cell = row == null || curCell < 0 ? null : findLaterCell(row.cells(), curCell);
        collected.add(
            new CellStep(
                step.from(),
                step.to(),
                Kind.INSERTED,
                pickTags(cell, row, foundTable, occ),
                List.of()));
        break;
      }
      var foundRow = findLaterRow(foundTable.rows(), curRow);
      if (foundRow == null) {
        curRow = shiftLaterRowBackward(foundTable.rows(), curRow);
        curTable = foundTable.index().earlier();
        continue;
      }
      if (foundRow.kind() == Kind.INSERTED) {
        var cell = curCell < 0 ? null : findLaterCell(foundRow.cells(), curCell);
        collected.add(
            new CellStep(
                step.from(),
                step.to(),
                Kind.INSERTED,
                pickTags(cell, foundRow, foundTable, occ),
                List.of()));
        break;
      }
      if (curCell < 0) {
        collected.add(
            new CellStep(
                step.from(),
                step.to(),
                Kind.CHANGED,
                pickTags(null, foundRow, foundTable, occ),
                foundRow.earlierTags()));
        curRow = foundRow.index().earlier();
        curTable = foundTable.index().earlier();
        continue;
      }
      var foundCell = findLaterCell(foundRow.cells(), curCell);
      if (foundCell == null) {
        curCell = shiftLaterCellBackward(foundRow.cells(), curCell);
        curRow = foundRow.index().earlier();
        curTable = foundTable.index().earlier();
        continue;
      }
      collected.add(
          new CellStep(
              step.from(),
              step.to(),
              foundCell.kind(),
              pickTags(foundCell, foundRow, foundTable, occ),
              foundCell.earlierTags()));
      if (foundCell.kind() == Kind.INSERTED || foundCell.index().earlier() < 0) {
        break;
      }
      curCell = foundCell.index().earlier();
      curRow = foundRow.index().earlier();
      curTable = foundTable.index().earlier();
    }
    java.util.Collections.reverse(collected);
    return List.copyOf(collected);
  }

  private static List<CellStep> traceForward(
      String eId, int tableIdx, int rowIdx, int cellIdx, List<StepTables> steps) {
    var collected = new ArrayList<CellStep>();
    int curTable = tableIdx;
    int curRow = rowIdx;
    int curCell = cellIdx;

    for (var step : steps) {
      var occ = step.byEId().get(eId);
      if (occ == null || occ.tables().isEmpty()) {
        continue;
      }
      var foundTable = findEarlierTable(occ.tables(), curTable);
      if (foundTable == null) {
        curTable = shiftEarlierTableForward(occ.tables(), curTable);
        continue;
      }
      if (foundTable.index().later() == -1) {
        collected.add(
            new CellStep(
                step.from(), step.to(), Kind.DELETED, deletedTags(foundTable, occ), List.of()));
        break;
      }
      var foundRow = findEarlierRow(foundTable.rows(), curRow);
      if (foundRow == null) {
        curRow = shiftEarlierRowForward(foundTable.rows(), curRow);
        curTable = foundTable.index().later();
        continue;
      }
      if (foundRow.kind() == Kind.DELETED) {
        collected.add(
            new CellStep(
                step.from(), step.to(), Kind.DELETED, deletedTags(foundTable, occ), List.of()));
        break;
      }
      if (curCell < 0) {
        collected.add(
            new CellStep(
                step.from(),
                step.to(),
                Kind.CHANGED,
                pickTags(null, foundRow, foundTable, occ),
                foundRow.earlierTags()));
        curRow = foundRow.index().later();
        curTable = foundTable.index().later();
        continue;
      }
      var foundCell = findEarlierCell(foundRow.cells(), curCell);
      if (foundCell == null) {
        curCell = shiftEarlierCellForward(foundRow.cells(), curCell);
        curRow = foundRow.index().later();
        curTable = foundTable.index().later();
        continue;
      }
      collected.add(
          new CellStep(
              step.from(),
              step.to(),
              foundCell.kind(),
              // The earlier text tags a deleted cell with the acts that made it.
              foundCell.kind() == Kind.DELETED
                  ? deletedTags(foundTable, occ)
                  : pickTags(foundCell, foundRow, foundTable, occ),
              foundCell.earlierTags()));
      if (foundCell.kind() == Kind.DELETED || foundCell.index().later() < 0) {
        break;
      }
      curCell = foundCell.index().later();
      curRow = foundRow.index().later();
      curTable = foundTable.index().later();
    }
    return List.copyOf(collected);
  }

  /**
   * The tags that tell who deleted a cell or a row: those of its table in the later text, else
   * those of the occurrence. The tags of the earlier text name the acts that made it.
   */
  private static List<Difference.Tag> deletedTags(
      Difference.Table table, Difference.OccurrenceTables occurrence) {
    return tagsOfACell(
        List.of(),
        List.of(),
        table.index().later() < 0 ? List.of() : table.tags(),
        occurrence.tags());
  }

  private static List<Difference.Tag> pickTags(
      Difference.@Nullable TableCell cell,
      Difference.@Nullable TableRow row,
      Difference.Table table,
      Difference.OccurrenceTables occurrence) {
    return tagsOfACell(
        cell == null ? List.of() : cell.tags(),
        row == null ? List.of() : cell == null ? tagsOfARow(row) : row.tags(),
        table.tags(),
        occurrence.tags());
  }

  private static Difference.@Nullable Table findLaterTable(
      List<Difference.Table> tables, int laterIdx) {
    for (var t : tables) {
      if (t.index().later() == laterIdx) {
        return t;
      }
    }
    return null;
  }

  private static Difference.@Nullable Table findEarlierTable(
      List<Difference.Table> tables, int earlierIdx) {
    for (var t : tables) {
      if (t.index().earlier() == earlierIdx) {
        return t;
      }
    }
    return null;
  }

  private static int shiftLaterTableBackward(List<Difference.Table> tables, int laterIdx) {
    int ins = 0;
    int del = 0;
    for (var t : tables) {
      if (t.index().earlier() == -1 && t.index().later() < laterIdx) {
        ins++;
      } else if (t.index().later() == -1 && t.index().standingBefore() <= laterIdx) {
        del++;
      }
    }
    return laterIdx - ins + del;
  }

  private static int shiftEarlierTableForward(List<Difference.Table> tables, int earlierIdx) {
    int ins = 0;
    int del = 0;
    for (var t : tables) {
      if (t.index().later() == -1 && t.index().earlier() < earlierIdx) {
        del++;
      } else if (t.index().earlier() == -1 && t.index().later() <= earlierIdx + ins - del) {
        ins++;
      }
    }
    return earlierIdx + ins - del;
  }

  private static Difference.@Nullable TableRow findLaterRow(
      List<Difference.TableRow> rows, int laterRow) {
    for (var r : rows) {
      if (r.index().later() == laterRow) {
        return r;
      }
    }
    return null;
  }

  private static Difference.@Nullable TableRow findEarlierRow(
      List<Difference.TableRow> rows, int earlierRow) {
    for (var r : rows) {
      if (r.index().earlier() == earlierRow) {
        return r;
      }
    }
    return null;
  }

  private static int shiftLaterRowBackward(List<Difference.TableRow> rows, int laterRow) {
    int ins = 0;
    int del = 0;
    for (var r : rows) {
      if (r.kind() == Kind.INSERTED && r.index().later() < laterRow) {
        ins++;
      } else if (r.kind() == Kind.DELETED && r.index().standingBefore() <= laterRow) {
        del++;
      }
    }
    return laterRow - ins + del;
  }

  private static int shiftEarlierRowForward(List<Difference.TableRow> rows, int earlierRow) {
    int ins = 0;
    int del = 0;
    for (var r : rows) {
      if (r.kind() == Kind.DELETED && r.index().earlier() < earlierRow) {
        del++;
      } else if (r.kind() == Kind.INSERTED && r.index().later() <= earlierRow + ins - del) {
        ins++;
      }
    }
    return earlierRow + ins - del;
  }

  private static Difference.@Nullable TableCell findLaterCell(
      List<Difference.TableCell> cells, int laterCell) {
    for (var c : cells) {
      if (c.index().later() == laterCell) {
        return c;
      }
    }
    return null;
  }

  private static Difference.@Nullable TableCell findEarlierCell(
      List<Difference.TableCell> cells, int earlierCell) {
    for (var c : cells) {
      if (c.index().earlier() == earlierCell) {
        return c;
      }
    }
    return null;
  }

  private static int shiftLaterCellBackward(List<Difference.TableCell> cells, int laterCell) {
    int ins = 0;
    int del = 0;
    for (var c : cells) {
      if (c.kind() == Kind.INSERTED && c.index().later() < laterCell) {
        ins++;
      } else if (c.kind() == Kind.DELETED && c.index().standingBefore() <= laterCell) {
        del++;
      }
    }
    return laterCell - ins + del;
  }

  private static int shiftEarlierCellForward(List<Difference.TableCell> cells, int earlierCell) {
    int ins = 0;
    int del = 0;
    for (var c : cells) {
      if (c.kind() == Kind.DELETED && c.index().earlier() < earlierCell) {
        del++;
      } else if (c.kind() == Kind.INSERTED && c.index().later() <= earlierCell + ins - del) {
        ins++;
      }
    }
    return earlierCell + ins - del;
  }

  /**
   * Attributes one table cell or whole row from the consecutive steps where it changed. Each step
   * reads the tags of the cell ({@link #tagsOfACell}), as the steps of an occurrence read its tags.
   * Acts that tag the same cell in one step changed it together. If no step names an act, Cellar's
   * amendments of the occurrence name the acts of which one made the change: Cellar records an
   * amendment for an occurrence, never for a cell ({@link #tagsElseCellar}). Else the rule {@link
   * #noActNamed} applies, or the change first appears in the text of a step.
   *
   * @param from the earlier version of the comparison
   * @param to the later version of the comparison
   * @param amendments Cellar's amendments of the occurrence. Only the acts between the two texts
   *     count ({@link #onlyActsBetweenTheTexts}).
   */
  @BusinessRule(group = RuleGroup.WHO_MADE_A_CHANGE, name = "tags-else-cellar", revision = 2)
  public static CellAttributionResult actsOfATableCell(
      dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act act,
      Inclusions included,
      String eId,
      Version from,
      Version to,
      List<CellStep> steps,
      List<Amendment> amendments) {
    var namedSteps = new ArrayList<Attribution.Step>();
    List<ActIdentifier> candidates = List.of();
    @Nullable Version firstAppeared = null;

    for (var step : steps) {
      var synthetic =
          DifferenceBuilder.builder()
              .eId(eId)
              .kind(step.kind())
              .occurrence(new Difference.Sibling(eId, "point", ""))
              .shown(
                  new dev.groknull.kludgeworks.eu.legislation.viewer.content.Element(
                      "t", Map.of(), List.of(), ""))
              .inserted(0)
              .deleted(0)
              .where(Difference.Where.outermost())
              .before(Difference.Before.nothing())
              .tags(new Difference.Tags(step.tags(), step.earlierTags()))
              .tables(List.of())
              .build();
      var stepAttr =
          Attribution.of(act, included, step.from(), step.to(), synthetic, List.of(), List.of());
      if (!stepAttr.steps().isEmpty()) {
        namedSteps.addAll(stepAttr.steps());
      } else {
        if (firstAppeared == null) {
          firstAppeared = step.to();
        }
        if (steps.size() == 1 && !stepAttr.candidates().isEmpty()) {
          candidates = stepAttr.candidates();
          break;
        }
      }
    }
    if (!namedSteps.isEmpty()) {
      return new CellAttributionResult(Attribution.inSteps(namedSteps), null);
    }
    var between = included.between(from, to);
    var cellar =
        amendments.stream()
            .map(Amendment::act)
            .filter(each -> onlyActsBetweenTheTexts(between.contains(each), false))
            .distinct()
            .toList();
    if (!cellar.isEmpty()) {
      return new CellAttributionResult(Attribution.oneOf(cellar), null);
    }
    if (!candidates.isEmpty()) {
      return new CellAttributionResult(Attribution.oneOf(candidates), null);
    }
    return new CellAttributionResult(Attribution.NONE, firstAppeared);
  }
}
