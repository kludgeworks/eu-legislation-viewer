// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amended;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Inclusions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Timeline;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attributed.CellAttribution;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.CellChange;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Table;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.TableCell;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.TableRow;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.WhoMadeAChange.ActChangesOnlyWhatTheLawHas;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.WhoMadeAChange.ActNamedForAPart;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.WhoMadeAChange.ActsChangedTogether;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.WhoMadeAChange.AmendmentsAroundAndInAnOccurrence;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.WhoMadeAChange.CellInAStep;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.WhoMadeAChange.CellsAndRowsNameTheActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.WhoMadeAChange.CorrigendumCorrects;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.WhoMadeAChange.FirstTextWithTheChange;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.WhoMadeAChange.ModificationFromCellar;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.WhoMadeAChange.ModificationWithoutAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.WhoMadeAChange.NamedBy;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.WhoMadeAChange.OneStepForEachText;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.WhoMadeAChange.OnlyActsBetweenTheTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.WhoMadeAChange.StepTables;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.WhoMadeAChange.TheActsBeforeTheFirstText;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.WhoMadeAChange.TheSameCellInEachText;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import java.time.LocalDate;
import java.util.ArrayList;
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
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.springframework.plugin.core.PluginRegistry;

/**
 * Asks the rules of who made a difference: which of Cellar's amendments can count, which acts can
 * count, which acts the sidenote names, the text of the step of each act, the modification of each
 * step, and who made each cell and row of a table. It finds the facts that the rules read and gives
 * each answer to the facts of the next rule. It decides nothing about the law.
 */
@Service
public class WhoMadeIt {

  private final TheVersions versions;
  private final WhenItApplies whenItApplies;
  private final AmendmentsAroundAndInAnOccurrence aroundAndIn;
  private final ActChangesOnlyWhatTheLawHas whileTheLawHasIt;
  private final OnlyActsBetweenTheTexts onlyBetween;
  private final ActNamedForAPart forAPart;
  private final ModificationFromCellar fromCellar;
  private final ModificationWithoutAnAct noActNamed;
  private final ActsChangedTogether together;
  private final OneStepForEachText oneStepForEachText;
  private final CorrigendumCorrects corrigendumCorrects;
  private final FirstTextWithTheChange firstTextWithTheChange;
  private final PluginRegistry<WhoMadeADifference, WhoMadeADifference.Facts> named;
  private final PluginRegistry<TaggedActWasLast, TaggedActWasLast.Facts> taggedActWasLast;
  private final PluginRegistry<ModificationOfEachStep, ModificationOfEachStep.Facts>
      modificationOfEachStep;
  private final TheSameCellInEachText sameCell;
  private final CellsAndRowsNameTheActs cellsAndRows;
  private final TheActsBeforeTheFirstText actsBeforeFirstText;
  private final PluginRegistry<WhoDeletedAnOccurrence, WhoDeletedAnOccurrence.Facts> deletedBy;
  private final PluginRegistry<TagsOfACellAndARow, TagsOfACellAndARow.Facts> tagsOfACellAndARow;
  private final PluginRegistry<TagsNameTheActsOfACell, TagsNameTheActsOfACell.Facts> actsOfACell;

  WhoMadeIt(
      TheVersions versions,
      WhenItApplies whenItApplies,
      AmendmentsAroundAndInAnOccurrence aroundAndIn,
      ActChangesOnlyWhatTheLawHas whileTheLawHasIt,
      OnlyActsBetweenTheTexts onlyBetween,
      ActNamedForAPart forAPart,
      ModificationFromCellar fromCellar,
      ModificationWithoutAnAct noActNamed,
      ActsChangedTogether together,
      OneStepForEachText oneStepForEachText,
      CorrigendumCorrects corrigendumCorrects,
      FirstTextWithTheChange firstTextWithTheChange,
      List<WhoMadeADifference> named,
      List<TaggedActWasLast> taggedActWasLast,
      List<ModificationOfEachStep> modificationOfEachStep,
      TheSameCellInEachText sameCell,
      CellsAndRowsNameTheActs cellsAndRows,
      TheActsBeforeTheFirstText actsBeforeFirstText,
      List<WhoDeletedAnOccurrence> deletedBy,
      List<TagsOfACellAndARow> tagsOfACellAndARow,
      List<TagsNameTheActsOfACell> actsOfACell) {
    this.versions = versions;
    this.whenItApplies = whenItApplies;
    this.aroundAndIn = aroundAndIn;
    this.whileTheLawHasIt = whileTheLawHasIt;
    this.onlyBetween = onlyBetween;
    this.forAPart = forAPart;
    this.fromCellar = fromCellar;
    this.noActNamed = noActNamed;
    this.together = together;
    this.oneStepForEachText = oneStepForEachText;
    this.corrigendumCorrects = corrigendumCorrects;
    this.firstTextWithTheChange = firstTextWithTheChange;
    this.named = PluginRegistry.of(named);
    this.taggedActWasLast = PluginRegistry.of(taggedActWasLast);
    this.modificationOfEachStep = PluginRegistry.of(modificationOfEachStep);
    this.sameCell = sameCell;
    this.cellsAndRows = cellsAndRows;
    this.actsBeforeFirstText = actsBeforeFirstText;
    this.deletedBy = PluginRegistry.of(deletedBy);
    this.tagsOfACellAndARow = PluginRegistry.of(tagsOfACellAndARow);
    this.actsOfACell = PluginRegistry.of(actsOfACell);
  }

  /**
   * What the rules name for a difference, with the facts that {@link #of} puts in steps.
   *
   * @param named the acts that made the difference, else the acts of which one made it
   * @param byTags the acts that the tags name and that can count, each with its modification
   * @param parts the acts that are named for a part, each with the text that takes the part in, in
   *     the order of the tags
   * @param between the acts between the two texts
   */
  record Found(
      WhoMadeADifference.Named named,
      Map<ActIdentifier, Modification> byTags,
      Map<ActIdentifier, Version> parts,
      Set<ActIdentifier> between) {
    Found {
      byTags = Collections.unmodifiableMap(new LinkedHashMap<>(byTags));
      parts = Collections.unmodifiableMap(new LinkedHashMap<>(parts));
      between = Set.copyOf(between);
    }
  }

  /**
   * Returns Cellar's amendments of the occurrence of {@code difference}: those around it and in it,
   * of the acts that can have changed it while the law had it. It gives the rule the facts of each
   * amendment: when the text first includes its act, Cellar's removals of the occurrence ({@link
   * Attribution#removalsOf}), and the kept provision with the number of the occurrence.
   *
   * @param amended Cellar's amendments that count, by occurrence ({@link
   *     dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheHistory#amended})
   * @param later the tags of the later text
   * @param included the acts that each version includes
   * @param from the version of the earlier text
   * @param to the version of the later text
   */
  public List<Amendment> amendmentsOf(
      Amended amended,
      Difference difference,
      TextTags later,
      Inclusions included,
      Version from,
      Version to) {
    var firstIncluded = Attribution.firstIncluded(included, from, to);
    var eId = difference.eId();
    var keepsADeletion = later.keeps(eId);
    var insertions = Attribution.datesOf(later.insertedWhole(eId), firstIncluded);
    var removed =
        Attribution.datesOf(
            Attribution.removalsOf(amended, difference).stream().map(Amendment::act).toList(),
            firstIncluded);
    var atTheNumber = amended.byOccurrence().getOrDefault(eId, List.of());
    return amendmentsAroundAndIn(amended, difference).stream()
        .filter(each ->
            whileTheLawHasIt.answer(
                new ActChangesOnlyWhatTheLawHas.Facts(
                    new NamedBy.Cellar(
                        each.role(),
                        keepsADeletion,
                        insertions,
                        atTheNumber.contains(each),
                        later.deletedOccurrencesOf(each.act()).contains(eId)),
                    firstIncluded.apply(each.act()).map(Version::date).orElse(null),
                    removed,
                    difference.kind())))
        .toList();
  }

  /**
   * Returns the acts of which one made a difference that no tag and no amendment names, in the
   * comparison of {@code from} with {@code to}. Empty if the sidenote names no act.
   *
   * @param included the acts that each version includes
   */
  public List<ActIdentifier> oneOf(Inclusions included, Version from, Version to) {
    var between = versions.between(included, from, to);
    return named(
            new WhoMadeADifference.Facts(
                Map.of(), Map.of(), Map.of(), List.copyOf(between), Map.of(), included),
            from,
            to)
        .candidates();
  }

  /**
   * Returns what happened to the occurrence, the cell or the row of a difference of {@code kind},
   * where the data names no act for it.
   */
  public Modification modificationWithoutAnAct(Kind kind) {
    return noActNamed.answer(kind);
  }

  /** Returns what an act did to an occurrence, from the role of Cellar's amendment of it. */
  public Modification modificationOf(Amendment.Role role) {
    return fromCellar.answer(role);
  }

  /**
   * Returns what the first act of a step did to the occurrence of a difference of {@code kind}.
   *
   * @param first whether the step is the first step
   * @param last whether the step is the last step
   * @param act the first act of the step
   * @param tagged the modification that the act's tag, or Cellar, gives
   */
  public Modification modificationOf(
      Kind kind, boolean first, boolean last, ActIdentifier act, Modification tagged) {
    var facts = new ModificationOfEachStep.Facts(kind, first, last, act, tagged);
    return modificationOfEachStep.getRequiredPluginFor(facts).answer(facts);
  }

  /** Returns {@code attribution}, with whether the difference is a correction. */
  public Attribution withCorrection(Attribution attribution) {
    return attribution.corrected(corrigendumCorrects.answer(attribution.acts()));
  }

  /**
   * Returns the version whose text first has each change of a difference that no act is named for,
   * by the identity of its difference. A change that no pair of texts has is not in the result.
   *
   * @param timeline the versions of the act in the language
   * @param from the version of the earlier text
   * @param to the version of the later text
   * @param changes the identities of the differences of the changes
   * @param differing for a version, the identities of the differences between the text of the
   *     version before it and its own text, or empty if the two texts are not both built
   */
  public Map<DifferenceId, Version> firstTexts(
      Timeline timeline,
      Version from,
      Version to,
      Set<DifferenceId> changes,
      Function<Version, Optional<Set<DifferenceId>>> differing) {
    var found =
        firstTextWithTheChange.answer(
            new FirstTextWithTheChange.Facts(timeline, from, to, changes, Map.of(), null, null));
    for (var next = found.next(); next != null; next = found.next()) {
      found =
          firstTextWithTheChange.answer(
              new FirstTextWithTheChange.Facts(
                  timeline,
                  from,
                  to,
                  changes,
                  found.first(),
                  next,
                  differing.apply(next).orElse(null)));
    }
    return found.first();
  }

  /**
   * Returns who made a difference, in the comparison of the version {@code from} of {@code act}
   * with the version {@code to}:
   *
   * <ol>
   *   <li>The acts that the rules name, or else the acts of which one made the difference.
   *   <li>The text of the step of each act, the steps, and the modification of each step.
   * </ol>
   *
   * @param included the acts that each version includes: Cellar's lists, and the acts that the
   *     built texts tag first
   * @param kind the kind of the difference
   * @param tags the tags of the occurrence, or of the cell or the row, in the later text
   * @param amendments Cellar's amendments of the occurrence, of the acts that can have changed it
   *     while the law had it ({@link #amendmentsOf})
   * @param removals Cellar's amendments that take the occurrence out of the text ({@link
   *     Attribution#removalsOf})
   */
  public Attribution of(
      Act act,
      Inclusions included,
      Version from,
      Version to,
      Kind kind,
      List<Difference.Tag> tags,
      List<Amendment> amendments,
      List<Amendment> removals) {
    var found = named(act, included, from, to, kind, tags, amendments, removals);
    var made = found.named().acts();
    if (made.isEmpty()) {
      return Attribution.oneOf(found.named().candidates());
    }
    var texts = Attribution.textsBetween(included, from, to);
    var firstWith = Attribution.firstIncluded(included, from, to);
    var parts = found.parts();
    var byTags = found.byTags();

    var changedTogether = together.answer(new ActsChangedTogether.Facts(tags, found.between()));
    var textOf = new HashMap<ActIdentifier, Version>();
    for (var each : made.keySet()) {
      if (!byTags.containsKey(each)) {
        firstWith.apply(each).ifPresent(version -> textOf.put(each, version));
      }
    }
    var lastOfCellar =
        textOf.values().stream().map(Version::date).max(Comparator.naturalOrder()).orElse(null);
    for (var each : byTags.keySet()) {
      var part = parts.get(each);
      if (part != null) {
        textOf.put(each, part);
        continue;
      }
      var with =
          changedTogether.stream()
              .filter(group -> group.contains(each))
              .findFirst()
              .orElseGet(() -> Set.of(each));
      var facts = new TaggedActWasLast.Facts(each, with, lastOfCellar, texts, included);
      taggedActWasLast
          .getRequiredPluginFor(facts)
          .answer(facts)
          .ifPresent(version -> textOf.put(each, version));
    }
    var placed =
        oneStepForEachText.answer(
            new OneStepForEachText.Facts(
                texts,
                textOf,
                included,
                parts.keySet().stream().filter(made::containsKey).toList()));
    var steps = new ArrayList<Attribution.Step>();
    for (var i = 0; i < placed.size(); i++) {
      var version = placed.get(i).getKey();
      var acts = placed.get(i).getValue();
      var first = acts.getFirst();
      steps.add(
          new Attribution.Step(
              version,
              acts,
              modificationOf(
                  kind,
                  i == 0,
                  i == placed.size() - 1,
                  first,
                  Objects.requireNonNull(made.get(first))),
              acts.stream().filter(parts::containsKey).collect(Collectors.toSet())));
    }
    return withCorrection(Attribution.inSteps(steps));
  }

  /**
   * Returns the acts of {@code amendments} that a sidenote can name: the acts between the two
   * texts, each one time, in order.
   */
  List<ActIdentifier> actsOfCellar(
      Act act, List<Amendment> amendments, Inclusions included, Version from, Version to) {
    var between = versions.between(included, from, to);
    var texts = Attribution.textsBetween(included, from, to);
    return amendments.stream()
        .map(Amendment::act)
        .filter(each ->
            onlyBetween.answer(
                new OnlyActsBetweenTheTexts.Facts(
                    between.contains(each),
                    forAPart(act, each, false, between, from, to, texts).isPresent())))
        .distinct()
        .toList();
  }

  /**
   * Returns the text that takes in the part of {@code each} that applies between the two texts, if
   * the act is named for a part ({@code act-named-for-a-part}).
   *
   * @param tagged whether a tag of the occurrence names the act
   * @param between the acts between the two texts
   * @param texts the versions after the earlier text, up to the later text, in order
   */
  private Optional<Version> forAPart(
      Act act,
      ActIdentifier each,
      boolean tagged,
      Set<ActIdentifier> between,
      Version from,
      Version to,
      List<Version> texts) {
    var betweenTheTexts = between.contains(each);
    Set<LocalDate> days =
        tagged && !betweenTheTexts ? whenItApplies.daysBetween(act, each, from, to) : Set.of();
    return forAPart.answer(new ActNamedForAPart.Facts(tagged, betweenTheTexts, days, texts));
  }

  /**
   * Returns the acts that the tags and Cellar name for a difference, in the comparison of the
   * version {@code from} of {@code act} with the version {@code to}: the acts that are named for a
   * part, the acts that the tags name, then the acts that Cellar names. Only acts between the two
   * texts count, and only acts that changed the occurrence while the law had it. If no act is
   * named, it gives the acts of which one made the difference.
   *
   * @param included the acts that each version includes
   * @param kind the kind of the difference
   * @param tags the tags of the occurrence, or of the cell or the row, in the later text
   * @param amendments Cellar's amendments of the occurrence that can count ({@link #amendmentsOf})
   * @param removals Cellar's amendments that take the occurrence out of the text
   */
  Found named(
      Act act,
      Inclusions included,
      Version from,
      Version to,
      Kind kind,
      List<Difference.Tag> tags,
      List<Amendment> amendments,
      List<Amendment> removals) {
    var between = versions.between(included, from, to);
    var texts = Attribution.textsBetween(included, from, to);
    var firstWith = Attribution.firstIncluded(included, from, to);
    var removed = Attribution.datesOf(removals.stream().map(Amendment::act).toList(), firstWith);
    Predicate<ActIdentifier> stands =
        each ->
            whileTheLawHasIt.answer(
                new ActChangesOnlyWhatTheLawHas.Facts(
                    new NamedBy.Tagged(),
                    firstWith.apply(each).map(Version::date).orElse(null),
                    removed,
                    kind));

    var parts = new LinkedHashMap<ActIdentifier, Version>();
    for (var tag : tags) {
      var each = new ActIdentifier(tag.act());
      if (!parts.containsKey(each)) {
        forAPart(act, each, true, between, from, to, texts)
            .ifPresent(version -> parts.put(each, version));
      }
    }

    var byTags = new LinkedHashMap<ActIdentifier, Modification>();
    for (var tag : tags) {
      var each = new ActIdentifier(tag.act());
      if (onlyBetween.answer(
              new OnlyActsBetweenTheTexts.Facts(between.contains(each), parts.containsKey(each)))
          && stands.test(each)) {
        byTags.putIfAbsent(each, tag.modification());
      }
    }
    var byCellar = new LinkedHashMap<ActIdentifier, Modification>();
    for (var amendment : amendments) {
      var each = amendment.act();
      if (!byCellar.containsKey(each)
          && onlyBetween.answer(
              new OnlyActsBetweenTheTexts.Facts(
                  between.contains(each),
                  forAPart(act, each, false, between, from, to, texts).isPresent()))) {
        byCellar.put(each, fromCellar.answer(amendment.role()));
      }
    }
    var firstText = new HashMap<ActIdentifier, Version>();
    byCellar.keySet().forEach(each -> firstWith.apply(each).ifPresent(v -> firstText.put(each, v)));
    for (var each : byTags.keySet()) {
      Optional<Version> text = Optional.ofNullable(parts.get(each)).or(() -> firstWith.apply(each));
      if (text.isPresent()) {
        firstText.put(each, text.orElseThrow());
      } else {
        firstText.remove(each);
      }
    }
    var facts =
        new WhoMadeADifference.Facts(
            byTags, byCellar, firstText, List.copyOf(between), Map.of(), included);
    return new Found(named(facts, from, to), byTags, parts, between);
  }

  /**
   * Asks the rule of who-made-a-difference that applies to {@code facts}. It finds the first text
   * that includes each act only for a rule that reads it.
   */
  private WhoMadeADifference.Named named(WhoMadeADifference.Facts facts, Version from, Version to) {
    var rule = named.getRequiredPluginFor(facts);
    if (!rule.readsFirstIncluding()) {
      return rule.answer(facts);
    }
    var between = Set.copyOf(facts.between());
    return rule.answer(
        new WhoMadeADifference.Facts(
            facts.byTags(),
            facts.byCellar(),
            facts.textOf(),
            facts.between(),
            firstIncluding(between, facts.included(), from, to),
            facts.included()));
  }

  /**
   * Returns, for each act of {@code between}, the first version after {@code from}, up to {@code
   * to}, that includes it.
   */
  private Map<ActIdentifier, Version> firstIncluding(
      Set<ActIdentifier> between, Inclusions included, Version from, Version to) {
    var first = new HashMap<ActIdentifier, Version>();
    for (var each : between) {
      whenItApplies
          .firstIncluding(included, from, to, each)
          .ifPresent(version -> first.put(each, version));
    }
    return first;
  }

  /**
   * Returns who made {@code difference} in the comparison of the version {@code from} of {@code
   * act} with the version {@code to}, and from when the change of each of its acts applies.
   *
   * @param included the acts that each version includes: Cellar's lists, and the acts that the
   *     built texts tag first
   * @param amendments Cellar's amendments of the occurrence, by the acts between the two versions
   *     ({@link WhoMadeIt#amendmentsOf})
   * @param removals Cellar's amendments that take the occurrence out of the text ({@link
   *     Attribution#removalsOf})
   */
  public Attributed attributed(
      Act act,
      Inclusions included,
      Version from,
      Version to,
      Difference difference,
      List<Amendment> amendments,
      List<Amendment> removals) {
    return attributed(act, included, from, to, difference, amendments, removals, List.of());
  }

  /**
   * Returns who made {@code difference} in the comparison of {@code from} with {@code to}, tracing
   * any differing tables step by step across {@code tableSteps} using {@code (difference eId, cell
   * position)}.
   */
  public Attributed attributed(
      Act act,
      Inclusions included,
      Version from,
      Version to,
      Difference difference,
      List<Amendment> amendments,
      List<Amendment> removals,
      List<StepTables> tableSteps) {
    var withoutAnAct = modificationWithoutAnAct(difference.kind());
    var cells =
        difference.tables().isEmpty()
            ? List.<CellAttribution>of()
            : resolveCells(
                new CellFacts(act, included, from, to, difference, amendments, tableSteps));

    if (!cellsAndRows.answer(difference)) {
      var attribution =
          of(
              act,
              included,
              from,
              to,
              difference.kind(),
              difference.tags().later(),
              amendments,
              removals);
      var applies = appliesFor(act, included, from, to, attribution, amendments);
      return new Attributed(
          difference,
          Attributed.Made.by(madeBy(attribution, applies, null, included, withoutAnAct)),
          cells);
    }

    var aggregated = withCorrection(aggregateCellAttribution(cells, included, difference.kind()));
    var applies = appliesFor(act, included, from, to, aggregated, List.of());
    var earliestAppeared =
        cells.stream()
            .map(cell -> cell.made().appeared())
            .filter(Objects::nonNull)
            .map(MadeBy.Appeared::version)
            .min(Comparator.comparing(Version::date))
            .orElse(null);
    return new Attributed(
        difference,
        Attributed.Made.by(madeBy(aggregated, applies, earliestAppeared, included, withoutAnAct)),
        cells,
        !cells.isEmpty());
  }

  /**
   * Returns who made a change, as the sidenote and the API say it. The text where the change first
   * appears tells it if the rule the-acts-before-the-first-text lets it. Else the steps tell it,
   * else the candidates. Else nothing tells it.
   *
   * @param appeared the version whose text first has the change. Null where nothing shows it.
   * @param withoutAnAct what happened to the occurrence, the cell or the row
   */
  public MadeBy madeBy(
      Attribution attribution,
      List<Applicability> applies,
      @Nullable Version appeared,
      Inclusions included,
      Modification withoutAnAct) {
    if (appeared != null && actsBeforeFirstText.answer(attribution)) {
      return new MadeBy.Appeared(appeared, included.of(appeared), withoutAnAct);
    }
    if (!attribution.steps().isEmpty()) {
      return new MadeBy.BySteps(attribution, applies);
    }
    if (!attribution.candidates().isEmpty()) {
      return new MadeBy.ByCandidates(attribution.candidates(), applies, withoutAnAct);
    }
    return new MadeBy.NotSaid(withoutAnAct);
  }

  /**
   * Returns whether the sidenote of {@code attributed} can name the first text that has its change
   * (the-acts-before-the-first-text).
   */
  public boolean namesNoAct(Attributed attributed) {
    return actsBeforeFirstText.answer(attributed.made().attribution());
  }

  /**
   * Returns {@code attributed} as first appearing in the text of {@code version}, if it names no
   * act ({@link #namesNoAct}). Returns {@code attributed} if it names an act.
   *
   * @param included the acts that each version includes
   */
  public Attributed appearedIn(Attributed attributed, Version version, Inclusions included) {
    if (!namesNoAct(attributed)) {
      return attributed;
    }
    var difference = attributed.difference();
    var made =
        madeBy(
            Attribution.NONE,
            List.of(),
            version,
            included,
            modificationWithoutAnAct(difference.kind()));
    return new Attributed(
        difference,
        new Attributed.Made(made, attributed.made().notApplying()),
        attributed.cells(),
        attributed.byCells());
  }

  /**
   * Returns Cellar's amendments around the occurrence of {@code difference} and in it, before the
   * rules choose those that can count ({@link #amendmentsOf}).
   *
   * @param amended Cellar's amendments that count, by occurrence
   */
  public List<Amendment> amendmentsAroundAndIn(Amended amended, Difference difference) {
    return aroundAndIn.answer(new AmendmentsAroundAndInAnOccurrence.Facts(amended, difference));
  }

  /**
   * Returns what a step did to an occurrence of {@code kind}, from what it did to a cell or a row
   * of it. A cell or a row that a step inserted in, or deleted from, an occurrence that is still
   * there amended the occurrence.
   */
  private static Modification ofTheOccurrence(Kind kind, Modification ofAPart) {
    return kind == Kind.CHANGED
            && (ofAPart == Modification.INSERTED || ofAPart == Modification.DELETED)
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

  private List<Applicability> appliesFor(
      Act act,
      Inclusions included,
      Version from,
      Version to,
      Attribution attribution,
      List<Amendment> amendments) {
    var applies = new ArrayList<Applicability>();
    if (attribution.steps().isEmpty()) {
      for (var each : attribution.candidates()) {
        whenItApplies.of(act, each, Set.of()).ifPresent(applies::add);
      }
    } else {
      for (var step : attribution.steps()) {
        for (var each : step.acts()) {
          whenItApplies
              .of(act, included, from, to, each, amendments, step.forPart().contains(each))
              .ifPresent(applies::add);
        }
      }
    }
    return applies;
  }

  /**
   * The facts that the cells of one difference share: the comparison, the occurrence, Cellar's
   * amendments of the occurrence and the steps of its tables.
   */
  private record CellFacts(
      Act act,
      Inclusions included,
      Version from,
      Version to,
      Difference difference,
      List<Amendment> amendments,
      List<StepTables> tableSteps) {}

  private List<CellAttribution> resolveCells(CellFacts facts) {
    var difference = facts.difference();
    var resolved = new ArrayList<CellAttribution>();
    for (var table : difference.tables()) {
      for (var row : table.rows()) {
        if (row.kind() == Kind.INSERTED || row.kind() == Kind.DELETED) {
          resolveWholeRow(facts, table, row, resolved);
        } else {
          for (var cell : row.cells()) {
            resolved.add(changedCell(facts, table, row, cell));
          }
        }
      }
    }
    return List.copyOf(resolved);
  }

  /** Who made a cell of a row that both texts have. */
  private CellAttribution changedCell(CellFacts facts, Table table, TableRow row, TableCell cell) {
    boolean deleted = cell.kind() == Kind.DELETED;
    var steps =
        stepsOf(
            facts,
            deleted ? table.index().earlier() : table.index().later(),
            deleted ? row.index().earlier() : row.index().later(),
            deleted ? cell.index().earlier() : cell.index().later(),
            deleted,
            new CellInAStep(
                facts.from(),
                facts.to(),
                cell.kind(),
                table,
                row,
                cell,
                occurrenceTables(facts.difference())));
    return cellAttribution(
        facts,
        table.rowId(row),
        table.cellId(row, cell),
        cell.column(),
        cell.change(),
        cell.kind(),
        steps);
  }

  /**
   * Who made a row that the later text inserted or deleted whole. If the cells of the row name
   * different acts, each cell with tags of its own gets a line of its own.
   */
  private void resolveWholeRow(
      CellFacts facts, Table table, TableRow row, List<CellAttribution> resolved) {
    boolean deleted = row.kind() == Kind.DELETED;
    int tableIdx = deleted ? table.index().earlier() : table.index().later();
    int rowIdx = deleted ? row.index().earlier() : row.index().later();
    var occurrence = occurrenceTables(facts.difference());
    var cellTags = deleted ? List.<List<Difference.Tag>>of() : cellTagsOf(row);
    var rowSteps =
        stepsOf(
            facts,
            tableIdx,
            rowIdx,
            -1,
            deleted,
            new CellInAStep(facts.from(), facts.to(), row.kind(), table, row, null, occurrence));
    var rowId = table.rowId(row);
    var whole =
        cellAttribution(facts, rowId, rowId, null, CellChange.WHOLE_ROW, row.kind(), rowSteps);
    resolved.add(whole);
    // A cell with tags of its own has a line where they are not those of its row. In the two
    // texts only, cells with the same tags are the row. With steps between the texts, an earlier
    // step can name different acts for cells that have the same tags now.
    boolean inSteps = !facts.tableSteps().isEmpty();
    if (cellTags.isEmpty() || (!inSteps && row.tags().isEmpty() && cellTags.size() < 2)) {
      return;
    }
    for (var cell : row.cells()) {
      if (cell.tags().isEmpty()) {
        continue;
      }
      var steps =
          stepsOf(
              facts,
              tableIdx,
              rowIdx,
              deleted ? cell.index().earlier() : cell.index().later(),
              deleted,
              new CellInAStep(facts.from(), facts.to(), row.kind(), table, row, cell, occurrence));
      var each =
          cellAttribution(
              facts,
              rowId,
              table.cellId(row, cell),
              cell.column(),
              CellChange.CELL,
              row.kind(),
              steps);
      if (!each.made().attribution().equals(whole.made().attribution())) {
        resolved.add(each);
      }
    }
  }

  /** Returns the occurrence of {@code difference} with its tables, in the later text. */
  private static Difference.OccurrenceTables occurrenceTables(Difference difference) {
    return new Difference.OccurrenceTables(
        difference.eId(), difference.kind(), difference.tags().later(), difference.tables());
  }

  /**
   * One step from a text to the next text where a cell or a row changed, with the tags of the cell
   * or the row in the later text of the step.
   */
  private record CellStep(Version from, Version to, Kind kind, List<Difference.Tag> tags) {
    CellStep {
      tags = List.copyOf(tags);
    }
  }

  /**
   * Returns the steps of a cell or a row ({@code the-same-cell-in-each-text}), each with the tags
   * of the cell or the row in that step.
   */
  private List<CellStep> stepsOf(
      CellFacts facts,
      int tableIndex,
      int rowIndex,
      int cellIndex,
      boolean deleted,
      CellInAStep inTheComparison) {
    return sameCell
        .answer(
            new TheSameCellInEachText.Facts(
                facts.difference().eId(),
                tableIndex,
                rowIndex,
                cellIndex,
                deleted,
                facts.tableSteps(),
                inTheComparison))
        .stream()
        .map(step -> new CellStep(step.from(), step.to(), step.kind(), tagsIn(step)))
        .toList();
  }

  /**
   * Returns the tags of a cell or a row in one step: of a deleted one, the tags that tell which act
   * deleted it ({@code who-deleted-an-occurrence}), else its own tags or the tags around it ({@link
   * #tagsOfACellOrARow}).
   */
  private List<Difference.Tag> tagsIn(CellInAStep step) {
    var table = step.table();
    if (step.kind() == Kind.DELETED) {
      var facts =
          new WhoDeletedAnOccurrence.Facts(
              null, List.of(), table.tags(), table.index().later() >= 0, step.occurrence().tags());
      return deletedBy.getRequiredPluginFor(facts).answer(facts);
    }
    return tagsOfACellOrARow(step.cell(), step.row(), table.tags(), step.occurrence().tags());
  }

  /**
   * Returns the tags of a cell or a row of a table that the later text has: its own tags, or those
   * of the nearest part around it that has some.
   *
   * @param cell the cell. Null for a row.
   * @param row its row
   * @param table the tags on its table
   * @param occurrence the tags of the occurrence that holds the table, outside its tables
   */
  public List<Difference.Tag> tagsOfACellOrARow(
      @Nullable TableCell cell,
      @Nullable TableRow row,
      List<Difference.Tag> table,
      List<Difference.Tag> occurrence) {
    var facts =
        new TagsOfACellAndARow.Facts(
            cell == null ? List.of() : cell.tags(),
            row == null ? List.of() : row.tags(),
            row == null || cell != null
                ? List.of()
                : row.cells().stream().map(TableCell::tags).toList(),
            table,
            occurrence);
    return tagsOfACellAndARow.getRequiredPluginFor(facts).answer(facts);
  }

  /**
   * Who made a cell or a row in its steps ({@code tags-name-the-acts-of-a-cell}). What the tags of
   * the cell name in each step comes from those tags alone ({@link WhoMadeIt#of}, with no amendment
   * of Cellar). Cellar's amendments of the occurrence count only for the acts between the two texts
   * ({@link WhoMadeIt#actsOfCellar}).
   */
  private CellAttribution cellAttribution(
      CellFacts facts,
      String rowId,
      String cellId,
      @Nullable String column,
      CellChange change,
      Kind kind,
      List<CellStep> steps) {
    var ofEachStep = new ArrayList<Map.Entry<Version, Attribution>>();
    for (var step : steps) {
      ofEachStep.add(
          Map.entry(
              step.to(),
              of(
                  facts.act(),
                  facts.included(),
                  step.from(),
                  step.to(),
                  step.kind(),
                  step.tags(),
                  List.of(),
                  List.of())));
    }
    var byCellar =
        actsOfCellar(facts.act(), facts.amendments(), facts.included(), facts.from(), facts.to());
    var cellFacts = new TagsNameTheActsOfACell.Facts(ofEachStep, byCellar);
    var result = actsOfACell.getRequiredPluginFor(cellFacts).answer(cellFacts);
    var attribution = withCorrection(result.attribution());
    var applies =
        appliesFor(facts.act(), facts.included(), facts.from(), facts.to(), attribution, List.of());
    return new CellAttribution(
        rowId,
        cellId,
        column,
        change,
        kind,
        Attributed.Made.by(
            madeBy(
                attribution,
                applies,
                result.appeared(),
                facts.included(),
                modificationWithoutAnAct(kind))));
  }

  /**
   * Returns who made a difference that changed only in its tables: the steps of its cells and rows,
   * one step for each version. The acts of a step are in the order that the version lists them. A
   * step says what it did to the occurrence (modification-of-each-step): a row that a step inserted
   * in an occurrence that is still there amended the occurrence.
   */
  private static Attribution aggregateCellAttribution(
      List<CellAttribution> cells, Inclusions included, Kind kind) {
    var byVersion = new LinkedHashMap<Version, Set<ActIdentifier>>();
    var partsByVersion = new LinkedHashMap<Version, Set<ActIdentifier>>();
    var modsByVersion = new LinkedHashMap<Version, Map<ActIdentifier, Modification>>();
    var firstModByVersion = new LinkedHashMap<Version, Modification>();
    var candidates = new LinkedHashSet<ActIdentifier>();
    for (var cell : cells) {
      var a = cell.made().attribution();
      for (var step : a.steps()) {
        byVersion.computeIfAbsent(step.version(), _ -> new LinkedHashSet<>()).addAll(step.acts());
        partsByVersion
            .computeIfAbsent(step.version(), _ -> new LinkedHashSet<>())
            .addAll(step.forPart());
        var modification = ofTheOccurrence(kind, step.modification());
        firstModByVersion.putIfAbsent(step.version(), modification);
        var ofEachAct = modsByVersion.computeIfAbsent(step.version(), _ -> new LinkedHashMap<>());
        // The modification of a step is that of its first act.
        step.acts().stream().findFirst().ifPresent(act -> ofEachAct.putIfAbsent(act, modification));
      }
      candidates.addAll(a.candidates());
    }
    if (!byVersion.isEmpty()) {
      var merged = new ArrayList<Attribution.Step>();
      byVersion.entrySet().stream()
          .sorted(Map.Entry.comparingByKey(Comparator.comparing(Version::date)))
          .forEach(entry -> {
            var version = entry.getKey();
            var acts = inTheOrderOf(included.of(version), entry.getValue());
            // The step says what its first act did, as the step of an occurrence does.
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

  /** Returns the distinct tags of the tagged cells of {@code row}, in the order of the cells. */
  private static List<List<Difference.Tag>> cellTagsOf(TableRow row) {
    return row.cells().stream()
        .map(TableCell::tags)
        .filter(tags -> !tags.isEmpty())
        .distinct()
        .toList();
  }
}
