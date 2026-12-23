// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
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
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Rules of the feature "Who made a change" that are alone at their question, and the types that its
 * rules read. A rule reads facts and gives one new fact: the tags of an occurrence, Cellar's
 * amendments of it, the acts that each text includes, or a fact that an earlier rule gave. It does
 * not call another rule. {@link WhoMadeIt} asks the rules that tell who made a difference.
 */
public final class WhoMadeAChange {

  private WhoMadeAChange() {}

  /**
   * A sidenote can name only the acts between the two texts: the acts that the texts after the
   * earlier text include, to the later text. A tag or an amendment can name an act that the earlier
   * text includes. The sidenote names that act only for a part of it that starts to apply between
   * the two texts ({@link ActNamedForAPart}). The answer is whether a sidenote can name the act.
   */
  @Kludgement(group = RuleGroup.WHO_MADE_A_CHANGE, name = "only-acts-between-the-texts")
  static final class OnlyActsBetweenTheTexts
      implements Rule<OnlyActsBetweenTheTexts.Facts, Boolean> {

    /**
     * The facts that the rule reads.
     *
     * @param betweenTheTexts whether the act is between the two texts
     * @param namedForAPart whether the act is named for a part that applies between the two texts
     */
    record Facts(boolean betweenTheTexts, boolean namedForAPart) {}

    @Override
    public Boolean answer(OnlyActsBetweenTheTexts.Facts facts) {
      return facts.betweenTheTexts() || facts.namedForAPart();
    }
  }

  /**
   * Acts whose tags say that they replaced the same occurrence changed it together. The occurrence
   * can be the occurrence itself or an occurrence around it. If one act replaced the occurrence
   * after the other, only its own tag would be there.
   *
   * <p>The answer is, for each act of a tag, the acts that changed the occurrence with it, itself
   * included. An act that changed it alone has only itself.
   */
  @Kludgement(group = RuleGroup.WHO_MADE_A_CHANGE, name = "acts-changed-together")
  static final class ActsChangedTogether
      implements Rule<ActsChangedTogether.Facts, Map<ActIdentifier, Set<ActIdentifier>>> {

    /**
     * The facts that the rule reads.
     *
     * @param tags the tags of the occurrence
     * @param between the acts between the two texts
     */
    record Facts(List<Tag> tags, Collection<ActIdentifier> between) {
      Facts {
        tags = List.copyOf(tags);
        between = Set.copyOf(between);
      }
    }

    @Override
    public Map<ActIdentifier, Set<ActIdentifier>> answer(ActsChangedTogether.Facts facts) {
      var byOccurrence = new LinkedHashMap<Optional<String>, Set<ActIdentifier>>();
      for (var tag : facts.tags()) {
        var each = new ActIdentifier(tag.act());
        if (tag.modification() == Modification.REPLACED && facts.between().contains(each)) {
          byOccurrence
              .computeIfAbsent(Optional.ofNullable(tag.in()), in -> new LinkedHashSet<>())
              .add(each);
        }
      }
      var together = byOccurrence.values().stream().filter(acts -> acts.size() > 1).toList();
      var with = new HashMap<ActIdentifier, Set<ActIdentifier>>();
      for (var tag : facts.tags()) {
        var each = new ActIdentifier(tag.act());
        with.putIfAbsent(
            each,
            together.stream()
                .filter(acts -> acts.contains(each))
                .findFirst()
                .map(Set::copyOf)
                .orElseGet(() -> Set.of(each)));
      }
      return with;
    }
  }

  /**
   * If the sidenote names no act for a difference ({@link WhoMadeADifference.NoActNamed}), it names
   * the first text that has the change. That text is the later text of the first pair of
   * neighbouring texts, after the earlier text and up to the later text, whose comparison has a
   * difference with the same identity: a deletion of the occurrence, or another change of the
   * occurrence of the later text ({@link DifferenceId}). A pair whose texts are not both built is
   * passed over.
   *
   * <p>The answer is the version whose text first has each change, by the identity of its
   * difference, and the next version whose pair the rule must read. A change that no pair has is
   * not in the answer.
   */
  @Kludgement(group = RuleGroup.WHO_MADE_A_CHANGE, name = "first-text-with-the-change")
  static final class FirstTextWithTheChange
      implements Rule<FirstTextWithTheChange.Facts, FirstTextWithTheChange.Found> {

    /**
     * The facts that the rule reads.
     *
     * @param timeline the versions of the act in the language
     * @param from the version of the earlier text
     * @param to the version of the later text
     * @param changes the identities of the differences of the changes
     * @param first what the rule found from the pairs that it read before: the version whose text
     *     first has each change, by the identity of its difference
     * @param read the version whose pair the rule asked for last. Null if the rule asked for none.
     * @param differing the identities of the differences between the text of the version before
     *     {@code read} and its own text. Null if the two texts are not both built.
     */
    record Facts(
        Timeline timeline,
        Version from,
        Version to,
        Set<DifferenceId> changes,
        Map<DifferenceId, Version> first,
        @Nullable Version read,
        @Nullable Set<DifferenceId> differing) {
      Facts {
        changes = Set.copyOf(changes);
        first = Map.copyOf(first);
        differing = differing == null ? null : Set.copyOf(differing);
      }
    }

    /**
     * What the rule found from the pairs that it read.
     *
     * @param first the version whose text first has each change, by the identity of its difference
     * @param next the version whose pair the rule must read next. Null if the answer is complete.
     */
    record Found(Map<DifferenceId, Version> first, @Nullable Version next) {
      Found {
        first = Map.copyOf(first);
      }
    }

    @Override
    public Found answer(FirstTextWithTheChange.Facts facts) {
      var changes = facts.changes();
      if (changes.isEmpty()) {
        return new Found(Map.of(), null);
      }
      var timeline = facts.timeline();
      var read = facts.read();
      if (read == null) {
        var to = facts.to();
        // The comparison itself is the only pair: each of its changes appears in the later text.
        if (timeline.predecessor(to).equals(Optional.of(facts.from()))) {
          var found = new HashMap<DifferenceId, Version>();
          changes.forEach(change -> found.put(change, to));
          return new Found(found, null);
        }
        return next(facts, timeline.firstAfter(facts.from().date()).orElse(null), Map.of());
      }
      var found = new HashMap<>(facts.first());
      var differing = facts.differing();
      if (differing != null) {
        differing.stream()
            .filter(changes::contains)
            .forEach(change -> found.putIfAbsent(change, read));
      }
      if (found.size() == changes.size()) {
        return new Found(found, null);
      }
      return next(facts, timeline.successor(read).orElse(null), found);
    }

    /** Returns {@code found}, with {@code version} next if its text is up to the later text. */
    private static Found next(
        FirstTextWithTheChange.Facts facts,
        @Nullable Version version,
        Map<DifferenceId, Version> found) {
      return new Found(
          found, version == null || version.date().isAfter(facts.to().date()) ? null : version);
    }
  }

  /**
   * The amendments of an occurrence in Cellar include those of an occurrence around it. If the
   * comparison shows the whole occurrence as inserted or deleted, they also include those of the
   * occurrences in it. A point numbered under a point, which the text keeps beside it, counts as in
   * it ({@link Amended#of}). The answer is the amendments that can name an act for the occurrence.
   */
  @Kludgement(group = RuleGroup.WHO_MADE_A_CHANGE, name = "amendments-around-and-in-an-occurrence")
  static final class AmendmentsAroundAndInAnOccurrence
      implements Rule<AmendmentsAroundAndInAnOccurrence.Facts, List<Amendment>> {

    /**
     * The facts that the rule reads.
     *
     * @param amended Cellar's amendments that count, by occurrence
     * @param difference the difference of the occurrence
     */
    record Facts(Amended amended, Difference difference) {}

    @Override
    public List<Amendment> answer(AmendmentsAroundAndInAnOccurrence.Facts facts) {
      var difference = facts.difference();
      return facts.amended().of(difference.eId(), difference.kind() != Kind.CHANGED);
    }
  }

  /**
   * A difference that only corrigenda made is a correction, not an amendment. A difference that an
   * amending act made, alone or together with a corrigendum, is not a correction. Nor is a
   * difference that no known act made. The facts are the acts that made the difference. The answer
   * is whether the difference is a correction.
   */
  @Kludgement(group = RuleGroup.WHO_MADE_A_CHANGE, name = "corrigendum-corrects")
  static final class CorrigendumCorrects implements Rule<List<ActIdentifier>, Boolean> {
    @Override
    public Boolean answer(List<ActIdentifier> acts) {
      return !acts.isEmpty() && acts.stream().allMatch(ActIdentifier::corrigendum);
    }
  }

  /**
   * The acts are in steps, one step for each text that first includes them, oldest first. Each step
   * has its acts in the order that its text lists them. An act that is named for a part and that
   * its text does not list comes after them. The answer is the steps: each text that has acts, with
   * its acts.
   */
  @Kludgement(group = RuleGroup.WHO_MADE_A_CHANGE, name = "one-step-for-each-text")
  static final class OneStepForEachText
      implements Rule<OneStepForEachText.Facts, List<Map.Entry<Version, List<ActIdentifier>>>> {

    /**
     * The facts that the rule reads.
     *
     * @param textsBetween the versions after the earlier text, up to the later text, in order
     * @param textOf the text of the step of each act
     * @param included the acts that each text includes
     * @param forPart the acts that are named for a part, in order
     */
    record Facts(
        List<Version> textsBetween,
        Map<ActIdentifier, Version> textOf,
        Inclusions included,
        List<ActIdentifier> forPart) {
      Facts {
        textsBetween = List.copyOf(textsBetween);
        textOf = Map.copyOf(textOf);
        forPart = List.copyOf(forPart);
      }
    }

    @Override
    public List<Map.Entry<Version, List<ActIdentifier>>> answer(OneStepForEachText.Facts facts) {
      var steps = new ArrayList<Map.Entry<Version, List<ActIdentifier>>>();
      var textOf = facts.textOf();
      for (var version : facts.textsBetween()) {
        var step = new ArrayList<ActIdentifier>();
        facts.included().of(version).stream()
            .filter(each -> version.equals(textOf.get(each)))
            .forEach(step::add);
        facts.forPart().stream()
            .filter(each -> version.equals(textOf.get(each)) && !step.contains(each))
            .forEach(step::add);
        if (!step.isEmpty()) {
          steps.add(Map.entry(version, List.copyOf(step)));
        }
      }
      return steps;
    }
  }

  /**
   * If the data names no act for a difference, the modification tells what happened to the
   * occurrence: inserted, deleted, or amended for an occurrence in both texts with different words.
   * The facts are the kind of the difference.
   */
  @Kludgement(group = RuleGroup.WHO_MADE_A_CHANGE, name = "modification-without-an-act")
  static final class ModificationWithoutAnAct implements Rule<Kind, Modification> {
    @Override
    public Modification answer(Kind kind) {
      return switch (kind) {
        case INSERTED -> Modification.INSERTED;
        case DELETED -> Modification.DELETED;
        case CHANGED -> Modification.AMENDED;
      };
    }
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
   * <p>Only a tag names an act for a part, and only an act that the earlier text includes. The
   * answer is the text that takes the part in: the first text from the first of those days. It is
   * empty if the act has no such date.
   */
  @Kludgement(group = RuleGroup.WHO_MADE_A_CHANGE, name = "act-named-for-a-part")
  static final class ActNamedForAPart implements Rule<ActNamedForAPart.Facts, Optional<Version>> {

    /**
     * The facts that the rule reads.
     *
     * @param tagged whether a tag of the occurrence names the act
     * @param betweenTheTexts whether the act is between the two texts
     * @param datesBetweenTheTexts the days of the dates of the act after the earlier day, up to and
     *     on the later day
     * @param textsBetween the versions after the earlier text, up to the later text, in order
     */
    record Facts(
        boolean tagged,
        boolean betweenTheTexts,
        Set<LocalDate> datesBetweenTheTexts,
        List<Version> textsBetween) {
      Facts {
        datesBetweenTheTexts = Set.copyOf(datesBetweenTheTexts);
        textsBetween = List.copyOf(textsBetween);
      }
    }

    @Override
    public Optional<Version> answer(ActNamedForAPart.Facts facts) {
      if (!facts.tagged() || facts.betweenTheTexts()) {
        return Optional.empty();
      }
      return facts.datesBetweenTheTexts().stream()
          .min(Comparator.naturalOrder())
          .flatMap(day ->
              facts.textsBetween().stream().filter(v -> !v.date().isBefore(day)).findFirst());
    }
  }

  /**
   * If the text has no tag for an act, Cellar gives the act's amendment of the occurrence a role.
   * The role tells what the act did: a replacement replaced, an addition inserted, a deletion or a
   * repeal deleted, an amendment amended.
   *
   * <p>A role that changes when the words apply, not the words (an extension, a suspension, a
   * deferral), or that Cellar does not type, gives no modification of the words. Such an amendment
   * never reaches a sidenote: only the amendments that change the words count. The facts are the
   * role of the amendment. For a role that does not change the words, the rule throws {@link
   * IllegalArgumentException}.
   */
  @Kludgement(group = RuleGroup.WHO_MADE_A_CHANGE, name = "modification-from-cellar")
  static final class ModificationFromCellar implements Rule<Amendment.Role, Modification> {
    @Override
    public Modification answer(Amendment.Role role) {
      return switch (role) {
        case REPLACEMENT -> Modification.REPLACED;
        case DELETION, REPEAL -> Modification.DELETED;
        case AMENDMENT -> Modification.AMENDED;
        case ADDITION -> Modification.INSERTED;
        case EXTENSION, SUSPENSION, DEFERRAL, OTHER ->
            throw new IllegalArgumentException(
                "A "
                    + role
                    + " does not change the words, so it has no modification: only an amendment"
                    + " that changes the words reaches a sidenote");
      };
    }
  }

  /** What names an act as one that changed an occurrence. */
  public sealed interface NamedBy {

    /** A tag of the occurrence in the later text. */
    record Tagged() implements NamedBy {}

    /**
     * Cellar's amendment of the occurrence, of an occurrence around it or of one in it.
     *
     * @param role what the amendment did
     * @param laterKeepsADeletionWithItsNumber whether the later text keeps a deleted provision with
     *     the number of the occurrence
     * @param insertionsFirstIncluded the date of the first text between the two texts that includes
     *     each act that the later text tags as the act that inserted the occurrence whole
     * @param atTheNumber whether Cellar names the amendment at the number of the occurrence
     * @param deletedTheKeptProvision whether the later text tags the act as the act that deleted
     *     the kept provision with that number
     */
    record Cellar(
        Amendment.Role role,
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
   * Cellar's deletions or repeals of it, or of an occurrence around it. Only a deleted occurrence
   * has such a removal: the later text has a live one. A consolidated text can still print it after
   * that. An act that a later text first includes changed the occurrence around it, or what took
   * its place, not the occurrence. If nothing takes it out, each act can have changed it. This
   * applies to an act that a tag names and to an act that Cellar names.
   *
   * <p>Where the later text keeps a deleted provision with the number of a live provision, an act
   * changes the live provision only from the act that inserted it. The deletion of the kept
   * provision is not a change of the live provision. This applies only to an act that Cellar names:
   * Cellar names a change at a number, which can be that of the kept provision. A tag of the live
   * provision is on the live provision.
   *
   * <p>The answer is whether the act can have changed the occurrence.
   */
  @Kludgement(group = RuleGroup.WHO_MADE_A_CHANGE, name = "act-changes-only-what-the-law-has")
  static final class ActChangesOnlyWhatTheLawHas
      implements Rule<ActChangesOnlyWhatTheLawHas.Facts, Boolean> {

    /**
     * The facts that the rule reads.
     *
     * @param namedBy what names the act: a tag, or Cellar's amendment with the facts of the kept
     *     provision
     * @param firstIncluded the date of the first text between the two texts that includes the act.
     *     Null if none does.
     * @param atAndAround Cellar's amendments at the occurrence and at the occurrences around it
     * @param firstIncludedOf the same date for each act of {@code atAndAround}, if a text has it
     * @param kind the kind of the difference of the occurrence
     */
    record Facts(
        NamedBy namedBy,
        @Nullable LocalDate firstIncluded,
        List<Amendment> atAndAround,
        Map<ActIdentifier, LocalDate> firstIncludedOf,
        Kind kind) {
      Facts {
        atAndAround = List.copyOf(atAndAround);
        firstIncludedOf = Map.copyOf(firstIncludedOf);
      }
    }

    @Override
    public Boolean answer(ActChangesOnlyWhatTheLawHas.Facts facts) {
      var live = facts.kind() != Kind.DELETED;
      var inserted = Optional.<LocalDate>empty();
      if (facts.namedBy() instanceof NamedBy.Cellar cellar) {
        // Article 3 of 2020/466 shows the result because the insertion tag excludes the deleting
        // act. Only the test shaped like Article 11c of 329/2007 needs this check. A later
        // replacement hides the insertion tag in that test.
        if (live
            && cellar.role().removes()
            && cellar.atTheNumber()
            && cellar.deletedTheKeptProvision()) {
          return false;
        }
        if (live && cellar.laterKeepsADeletionWithItsNumber()) {
          inserted = cellar.insertionsFirstIncluded().stream().min(Comparator.naturalOrder());
        }
      }
      var firstIncluded = facts.firstIncluded();
      if (firstIncluded == null) {
        return true;
      }
      var removed =
          live
              ? Optional.<LocalDate>empty()
              : facts.atAndAround().stream()
                  .filter(each -> each.role().removes())
                  .map(each -> facts.firstIncludedOf().get(each.act()))
                  .filter(Objects::nonNull)
                  .min(Comparator.naturalOrder());
      return (removed.isEmpty() || !firstIncluded.isAfter(removed.orElseThrow()))
          && (inserted.isEmpty() || !firstIncluded.isBefore(inserted.orElseThrow()));
    }
  }

  /**
   * An occurrence can change only in the cells and the rows of its tables. Then its cells and rows
   * name the acts of the difference, and the difference has no line of its own. An occurrence that
   * the two texts have, whose own words changed, has a line of its own.
   *
   * <p>The acts of the difference are then the acts of the steps of its cells and rows, in one step
   * for each text, in the order that the text lists them. A step has the modification of its first
   * act. A step that inserted a cell or a row in the occurrence, or deleted one from it, amended
   * the occurrence. If no cell or row names an act in a step, the acts of which one made a cell or
   * a row are the acts of the difference. The first text with the change is the earliest of the
   * first texts of its cells and rows.
   *
   * <p>The answer is who made the difference, and its first text. It is empty if the difference has
   * a line of its own.
   */
  @Kludgement(group = RuleGroup.WHO_MADE_A_CHANGE, name = "cells-and-rows-name-the-acts")
  static final class CellsAndRowsNameTheActs
      implements Rule<CellsAndRowsNameTheActs.Facts, Optional<CellAttributionResult>> {

    /**
     * The facts that the rule reads.
     *
     * @param difference the difference
     * @param cells who made each cell and row of its tables
     * @param included the acts that each text includes
     */
    record Facts(
        Difference difference, List<Attributed.CellAttribution> cells, Inclusions included) {
      Facts {
        cells = List.copyOf(cells);
      }
    }

    @Override
    public Optional<CellAttributionResult> answer(CellsAndRowsNameTheActs.Facts facts) {
      var difference = facts.difference();
      if (difference.kind() != Kind.CHANGED
          || difference.tables().isEmpty()
          || difference.proseEdited()) {
        return Optional.empty();
      }
      var appeared =
          facts.cells().stream()
              .map(cell -> cell.made().appeared())
              .filter(Objects::nonNull)
              .map(MadeBy.Appeared::version)
              .min(Comparator.comparing(Version::date))
              .orElse(null);
      return Optional.of(new CellAttributionResult(ofTheCells(facts), appeared));
    }

    private static Attribution ofTheCells(CellsAndRowsNameTheActs.Facts facts) {
      var byVersion = new LinkedHashMap<Version, Set<ActIdentifier>>();
      var partsByVersion = new LinkedHashMap<Version, Set<ActIdentifier>>();
      var modsByVersion = new LinkedHashMap<Version, Map<ActIdentifier, Modification>>();
      var firstModByVersion = new LinkedHashMap<Version, Modification>();
      var candidates = new LinkedHashSet<ActIdentifier>();
      for (var cell : facts.cells()) {
        var a = cell.made().attribution();
        for (var step : a.steps()) {
          byVersion.computeIfAbsent(step.version(), _ -> new LinkedHashSet<>()).addAll(step.acts());
          partsByVersion
              .computeIfAbsent(step.version(), _ -> new LinkedHashSet<>())
              .addAll(step.forPart());
          var modification = ofTheOccurrence(step.modification());
          firstModByVersion.putIfAbsent(step.version(), modification);
          var ofEachAct = modsByVersion.computeIfAbsent(step.version(), _ -> new LinkedHashMap<>());
          step.acts().stream()
              .findFirst()
              .ifPresent(act -> ofEachAct.putIfAbsent(act, modification));
        }
        candidates.addAll(a.candidates());
      }
      if (!byVersion.isEmpty()) {
        var merged = new ArrayList<Attribution.Step>();
        byVersion.entrySet().stream()
            .sorted(Map.Entry.comparingByKey(Comparator.comparing(Version::date)))
            .forEach(entry -> {
              var version = entry.getKey();
              var acts = inTheOrderOf(facts.included().of(version), entry.getValue());
              var first = firstModByVersion.get(version);
              var modification =
                  acts.isEmpty()
                      ? first
                      : modsByVersion
                          .getOrDefault(version, Map.of())
                          .getOrDefault(acts.getFirst(), first);
              merged.add(
                  new Attribution.Step(
                      version,
                      acts,
                      Objects.requireNonNull(modification),
                      Set.copyOf(partsByVersion.getOrDefault(version, Set.of()))));
            });
        return Attribution.inSteps(merged);
      }
      if (!candidates.isEmpty()) {
        return Attribution.oneOf(List.copyOf(candidates));
      }
      return Attribution.NONE;
    }

    /** Returns what a step did to the occurrence, from what it did to a cell or a row of it. */
    private static Modification ofTheOccurrence(Modification ofAPart) {
      return ofAPart == Modification.INSERTED || ofAPart == Modification.DELETED
          ? Modification.AMENDED
          : ofAPart;
    }

    /** Returns {@code acts} in the order of {@code listed}, then the others as they come. */
    private static List<ActIdentifier> inTheOrderOf(
        List<ActIdentifier> listed, Set<ActIdentifier> acts) {
      var ordered = new ArrayList<ActIdentifier>(acts.size());
      listed.stream().filter(acts::contains).forEach(ordered::add);
      acts.stream().filter(each -> !ordered.contains(each)).forEach(ordered::add);
      return List.copyOf(ordered);
    }
  }

  /**
   * A row that the later text inserted whole has a line. A cell of the row has a line of its own if
   * the cell has tags of its own, and the acts that made the cell are not the acts that made the
   * row. The answer is whether the cell has a line of its own.
   */
  @Kludgement(group = RuleGroup.WHO_MADE_A_CHANGE, name = "a-line-for-a-cell-of-an-inserted-row")
  static final class ALineForACellOfAnInsertedRow
      implements Rule<ALineForACellOfAnInsertedRow.Facts, Boolean> {

    /**
     * The facts that the rule reads.
     *
     * @param ownTags the tags in the cell
     * @param cell who made the cell
     * @param row who made the row
     */
    record Facts(List<Tag> ownTags, Attribution cell, Attribution row) {
      Facts {
        ownTags = List.copyOf(ownTags);
      }
    }

    @Override
    public Boolean answer(ALineForACellOfAnInsertedRow.Facts facts) {
      return !facts.ownTags().isEmpty() && !facts.cell().equals(facts.row());
    }
  }

  /**
   * The sidenote names the first text that has a change ({@link FirstTextWithTheChange}) only if it
   * names no act for the change: no act in a step, and no acts of which one made it. The answer is
   * whether the sidenote can name the first text.
   */
  @Kludgement(group = RuleGroup.WHO_MADE_A_CHANGE, name = "the-acts-before-the-first-text")
  static final class TheActsBeforeTheFirstText implements Rule<Attribution, Boolean> {
    @Override
    public Boolean answer(Attribution attribution) {
      return attribution.unattributed();
    }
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

  /**
   * Who made a cell, a row, or the cells and the rows of a difference, and the first text with the
   * change.
   */
  public record CellAttributionResult(Attribution attribution, @Nullable Version appeared) {}

  /**
   * The cells of two rows pair by column while the two rows have the same number of cells. Else
   * they pair by likeness. The answer is whether the cells of the two rows pair by column.
   */
  @Kludgement(group = RuleGroup.WHO_MADE_A_CHANGE, name = "the-same-cell-in-each-text")
  public static final class TheSameCellInEachText
      implements Rule<TheSameCellInEachText.Facts, Boolean> {

    /**
     * The facts that the rule reads.
     *
     * @param earlierCells how many cells the row of the earlier text has
     * @param laterCells how many cells the row of the later text has
     */
    public record Facts(int earlierCells, int laterCells) {}

    @Override
    public Boolean answer(TheSameCellInEachText.Facts facts) {
      return facts.earlierCells() == facts.laterCells();
    }
  }

  /**
   * A cell or a row of a table to follow through each step from a text to the next text, between
   * the two texts of a comparison.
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
   */
  record CellTrace(
      String eId,
      int tableIndex,
      int rowIndex,
      int cellIndex,
      boolean deleted,
      List<StepTables> steps,
      CellInAStep inTheComparison) {
    CellTrace {
      steps = List.copyOf(steps);
    }
  }

  /**
   * Returns the steps that changed, inserted or deleted the cell or the row of {@code trace},
   * oldest first. Each step pairs the cells of a row as {@link TheSameCellInEachText} says, and the
   * indexes of each step follow that pairing. If the two texts have no text between them, the
   * answer is one step: the comparison.
   */
  static List<CellInAStep> stepsOf(CellTrace trace) {
    if (trace.steps().isEmpty()) {
      return List.of(trace.inTheComparison());
    }
    return trace.deleted()
        ? traceForward(
            trace.eId(), trace.tableIndex(), trace.rowIndex(), trace.cellIndex(), trace.steps())
        : traceBackward(
            trace.eId(), trace.tableIndex(), trace.rowIndex(), trace.cellIndex(), trace.steps());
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
    Collections.reverse(collected);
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
}
