// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import dev.groknull.kludgeworks.eu.legislation.rules.BusinessRule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amended;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Inclusions;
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
   *   <li>the tag of the kept deletion, if the later text keeps the occurrence
   *   <li>else the tag of an act that replaced the whole occurrence around it: the nearest such
   *       occurrence
   * </ul>
   *
   * <p>If none of the two applies, no tag names the act.
   *
   * <p>The same applies to a deleted row or cell of a table. The earlier text tags it with the acts
   * that made it, not with the act that deleted it. The tags of its table in the later text tell
   * which act deleted it, else the tags of the occurrence that holds the table.
   *
   * @param ofTheKeptDeletion the tags of the kept deletion. Null if the later text does not keep
   *     the occurrence.
   * @param ofReplacementsAround the tags that say that an act replaced an occurrence around it
   *     whole, for each such occurrence, the nearest first. Empty for a row or a cell.
   * @param ofTheTable for a row or a cell: the tags of its table in the later text. Empty for an
   *     occurrence, and for a table that the later text does not have.
   * @param ofTheOccurrence for a row or a cell: the tags of the occurrence that holds its table, in
   *     the later text. Empty for an occurrence.
   */
  @BusinessRule(
      group = RuleGroup.WHO_MADE_A_CHANGE,
      name = "who-deleted-an-occurrence",
      revision = 3)
  public static List<Tag> whoDeletedAnOccurrence(
      @Nullable List<Tag> ofTheKeptDeletion,
      List<List<Tag>> ofReplacementsAround,
      List<Tag> ofTheTable,
      List<Tag> ofTheOccurrence) {
    if (ofTheKeptDeletion != null) {
      return ofTheKeptDeletion;
    }
    for (var tags : ofReplacementsAround) {
      if (!tags.isEmpty()) {
        return tags;
      }
    }
    return ofTheTable.isEmpty() ? ofTheOccurrence : ofTheTable;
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
  @BusinessRule(group = RuleGroup.WHO_MADE_A_CHANGE, name = "tags-else-cellar", revision = 3)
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
   * @param between the acts between the two texts, in the order of the texts
   * @param included the acts that each text includes
   * @param from the version of the earlier text
   * @param to the version of the later text
   * @return the acts of which one made the change, in the order of the text that first includes
   *     them. Empty if the conditions are not true: the sidenote then names no act, and names the
   *     first text that has the change ({@link #firstTextWithTheChange}).
   */
  @BusinessRule(group = RuleGroup.WHO_MADE_A_CHANGE, name = "no-act-named")
  public static List<ActIdentifier> noActNamed(
      List<ActIdentifier> between, Inclusions included, Version from, Version to) {
    var candidates = between.stream().filter(each -> !each.corrigendum()).toList();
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
   * it ({@link Amended#of}).
   *
   * @param amended Cellar's amendments that count, by occurrence
   * @param difference the difference of the occurrence
   */
  @BusinessRule(
      group = RuleGroup.WHO_MADE_A_CHANGE,
      name = "amendments-around-and-in-an-occurrence",
      revision = 4)
  public static List<Amendment> amendmentsAroundAndInside(Amended amended, Difference difference) {
    return amended.of(difference.eId(), difference.kind() != Kind.CHANGED);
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

  /** What names an act as one that changed an occurrence. */
  public sealed interface NamedBy {

    /** A tag of the occurrence in the later text. */
    record Tagged() implements NamedBy {}

    /**
     * Cellar's amendment of the occurrence, of an occurrence around it or of one in it.
     *
     * @param laterKeepsADeletionWithItsNumber whether the later text keeps a deleted provision with
     *     the number of the occurrence
     * @param insertionsFirstIncluded the date of the first text between the two texts that includes
     *     each act that the later text tags as the act that inserted the occurrence whole
     * @param atTheNumber whether Cellar names the amendment at the number of the occurrence
     * @param deletedTheKeptProvision whether the later text tags the act as the act that deleted
     *     the kept provision with that number
     */
    record Cellar(
        boolean laterKeepsADeletionWithItsNumber,
        List<LocalDate> insertionsFirstIncluded,
        boolean atTheNumber,
        boolean deletedTheKeptProvision)
        implements NamedBy {
      public Cellar {
        insertionsFirstIncluded = List.copyOf(insertionsFirstIncluded);
      }
    }
  }

  /**
   * An act can change an occurrence only while the law has the occurrence: up to the act that
   * deleted it, as Cellar records it. The law has it up to the first text that includes one of
   * Cellar's deletions or repeals of it. A consolidated text can still print it after that. An act
   * that a later text first includes changed the occurrence around it, or what took its place, not
   * the occurrence. If nothing takes it out, each act can have changed it. This applies to an act
   * that a tag names and to an act that Cellar names.
   *
   * <p>Where the later text keeps a deleted provision with the number of a live provision, an act
   * changes the live provision only from the act that inserted it. The deletion of the kept
   * provision is not a change of the live provision. This applies only to an act that Cellar names:
   * Cellar names a change at a number, which can be that of the kept provision. A tag of the live
   * provision is on the live provision.
   *
   * @param namedBy what names the act: a tag, or Cellar's amendment with the facts of the kept
   *     provision
   * @param firstIncluded the date of the first text between the two texts that includes the act.
   *     Null if none does.
   * @param removalsFirstIncluded the same date for each act that took the occurrence out of the law
   * @param kind the kind of the difference of the occurrence
   * @return whether the act can have changed the occurrence
   */
  @BusinessRule(
      group = RuleGroup.WHO_MADE_A_CHANGE,
      name = "act-changes-only-what-the-law-has",
      revision = 3)
  public static boolean actChangesOnlyWhatTheLawHas(
      NamedBy namedBy,
      @Nullable LocalDate firstIncluded,
      List<LocalDate> removalsFirstIncluded,
      Kind kind) {
    var live = kind != Kind.DELETED;
    var inserted = Optional.<LocalDate>empty();
    if (namedBy instanceof NamedBy.Cellar cellar) {
      // An act can replace the live provision whole after its insertion. Then the later text does
      // not tag the insertion, and only this keeps the deletion from the live provision. For
      // example, 329/2007 from 5 March 2016 to 27 August 2017, Article 11c: 2016/841 deleted the
      // kept article, 2017/330 inserted the live one and 2017/1501 replaced it whole.
      if (live && cellar.atTheNumber() && cellar.deletedTheKeptProvision()) {
        return false;
      }
      if (live && cellar.laterKeepsADeletionWithItsNumber()) {
        inserted = cellar.insertionsFirstIncluded().stream().min(Comparator.naturalOrder());
      }
    }
    if (firstIncluded == null) {
      return true;
    }
    var removed = removalsFirstIncluded.stream().min(Comparator.naturalOrder());
    return (removed.isEmpty() || !firstIncluded.isAfter(removed.get()))
        && (inserted.isEmpty() || !firstIncluded.isBefore(inserted.get()));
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

  /**
   * A cell or a row of a table in one step from a text to the next text: the step changed, inserted
   * or deleted it.
   *
   * @param from the version of the earlier text of the step
   * @param to the version of the later text of the step
   * @param kind what the step did to the cell or the row
   * @param table the table that holds it
   * @param row its row. Null if the step inserted or deleted the whole table.
   * @param cell the cell. Null for a row, or if the step inserted or deleted the whole table.
   * @param occurrence the occurrence that holds the table
   */
  public record CellInAStep(
      Version from,
      Version to,
      Kind kind,
      Difference.Table table,
      Difference.@Nullable TableRow row,
      Difference.@Nullable TableCell cell,
      Difference.OccurrenceTables occurrence) {}

  /** Result of attributing one cell or whole row across its change steps. */
  public record CellAttributionResult(Attribution attribution, @Nullable Version appeared) {}

  /**
   * Returns the tags of a cell or a row of a table that the later text has. The own tags of a cell
   * are the tags in the cell. The own tags of a row are the tags on the row. A row without tags on
   * it, that has one cell with tags, gets the tags of that cell. A cell or a row without tags gets
   * those of the nearest part around it that has some: its row, its table, and then the occurrence
   * that holds the table. The tags of that occurrence are those of its words outside its tables.
   *
   * @param cell the tags in the cell. Empty for a row.
   * @param row the tags on the row
   * @param cells for a row: the tags in each of its cells, in order. Empty for a cell.
   * @param table the tags on its table
   * @param occurrence the tags of the occurrence that holds the table, outside its tables
   */
  @BusinessRule(
      group = RuleGroup.WHO_MADE_A_CHANGE,
      name = "tags-of-a-cell-and-a-row",
      revision = 3)
  public static List<Difference.Tag> tagsOfACellAndARow(
      List<Difference.Tag> cell,
      List<Difference.Tag> row,
      List<List<Difference.Tag>> cells,
      List<Difference.Tag> table,
      List<Difference.Tag> occurrence) {
    var tagged = cells.stream().filter(tags -> !tags.isEmpty()).toList();
    var ofTheOneTaggedCell = tagged.size() == 1 ? tagged.getFirst() : List.<Difference.Tag>of();
    for (var tags : List.of(cell, row, ofTheOneTaggedCell, table)) {
      if (!tags.isEmpty()) {
        return tags;
      }
    }
    return occurrence;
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
   * Finds the same cell or row of a table in each step from a text to the next text, between the
   * two texts of the comparison. A row keeps its place: the rows that a step inserted or deleted
   * before it do not count. A cell keeps its column while its row has the same number of cells,
   * also if the words of the column change. A cell that a step inserted in its row has no steps
   * before that step. If the two texts of the comparison have no text between them, the cell or the
   * row has one step: the comparison.
   *
   * @param eId the eId of the occurrence that holds the table
   * @param tableIndex the index of the table in the later text, or in the earlier text if deleted
   * @param rowIndex the index of the row in the later text, or in the earlier text if deleted
   * @param cellIndex the index of the cell in the later text, or in the earlier text if deleted.
   *     {@code -1} for a whole row.
   * @param deleted whether the later text of the comparison does not have the cell or the row
   * @param steps the differing tables of each step between texts with no text between them, oldest
   *     first. Empty if the two texts of the comparison have no text between them.
   * @param inTheComparison the cell or the row in the comparison of the two texts
   * @return the steps that changed, inserted or deleted the cell or the row, oldest first
   */
  @BusinessRule(
      group = RuleGroup.WHO_MADE_A_CHANGE,
      name = "the-same-cell-in-each-text",
      revision = 2)
  public static List<CellInAStep> tableCellSteps(
      String eId,
      int tableIndex,
      int rowIndex,
      int cellIndex,
      boolean deleted,
      List<StepTables> steps,
      CellInAStep inTheComparison) {
    if (steps.isEmpty()) {
      return List.of(inTheComparison);
    }
    return deleted
        ? traceForward(eId, tableIndex, rowIndex, cellIndex, steps)
        : traceBackward(eId, tableIndex, rowIndex, cellIndex, steps);
  }

  private static List<CellInAStep> traceBackward(
      String eId, int tableIdx, int rowIdx, int cellIdx, List<StepTables> steps) {
    var collected = new ArrayList<CellInAStep>();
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
            new CellInAStep(step.from(), step.to(), Kind.INSERTED, foundTable, row, cell, occ));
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
            new CellInAStep(
                step.from(), step.to(), Kind.INSERTED, foundTable, foundRow, cell, occ));
        break;
      }
      if (curCell < 0) {
        collected.add(
            new CellInAStep(step.from(), step.to(), Kind.CHANGED, foundTable, foundRow, null, occ));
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
          new CellInAStep(
              step.from(), step.to(), foundCell.kind(), foundTable, foundRow, foundCell, occ));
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

  private static List<CellInAStep> traceForward(
      String eId, int tableIdx, int rowIdx, int cellIdx, List<StepTables> steps) {
    var collected = new ArrayList<CellInAStep>();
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
            new CellInAStep(step.from(), step.to(), Kind.DELETED, foundTable, null, null, occ));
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
            new CellInAStep(step.from(), step.to(), Kind.DELETED, foundTable, foundRow, null, occ));
        break;
      }
      if (curCell < 0) {
        collected.add(
            new CellInAStep(step.from(), step.to(), Kind.CHANGED, foundTable, foundRow, null, occ));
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
          new CellInAStep(
              step.from(), step.to(), foundCell.kind(), foundTable, foundRow, foundCell, occ));
      if (foundCell.kind() == Kind.DELETED || foundCell.index().later() < 0) {
        break;
      }
      curCell = foundCell.index().later();
      curRow = foundRow.index().later();
      curTable = foundTable.index().later();
    }
    return List.copyOf(collected);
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
   * The tags of a cell or a row name the acts that made its change: in each step, the acts that its
   * tags in the later text of the step name. Cellar gives no act as the act that made the change of
   * a cell or a row: Cellar records an amendment for an occurrence, not for a cell. If no tag names
   * an act, Cellar's acts for the occurrence are the acts of which one made the change. If Cellar
   * names no act, and the cell changed in one step, the acts of which one made that step are those
   * of the cell. Else no act is named, and the change first appears in the text of the first step.
   *
   * @param ofEachStep what the tags of the cell or the row name in each step, by the version of the
   *     later text of the step, oldest first. These name no act from Cellar.
   * @param byCellar the acts that Cellar's amendments of the occurrence name, if they are between
   *     the two texts
   * @return who made the cell or the row, and the text where its change first appears if nothing
   *     names an act
   */
  @BusinessRule(group = RuleGroup.WHO_MADE_A_CHANGE, name = "tags-name-the-acts-of-a-cell")
  public static CellAttributionResult tagsNameTheActsOfACell(
      List<Map.Entry<Version, Attribution>> ofEachStep, List<ActIdentifier> byCellar) {
    var named = ofEachStep.stream().flatMap(step -> step.getValue().steps().stream()).toList();
    if (!named.isEmpty()) {
      return new CellAttributionResult(Attribution.inSteps(named), null);
    }
    if (!byCellar.isEmpty()) {
      return new CellAttributionResult(Attribution.oneOf(byCellar), null);
    }
    if (ofEachStep.size() == 1 && !ofEachStep.getFirst().getValue().candidates().isEmpty()) {
      return new CellAttributionResult(
          Attribution.oneOf(ofEachStep.getFirst().getValue().candidates()), null);
    }
    return new CellAttributionResult(
        Attribution.NONE, ofEachStep.isEmpty() ? null : ofEachStep.getFirst().getKey());
  }
}
