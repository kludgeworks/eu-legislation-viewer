// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amended;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Inclusions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.WhoMadeAChange.ActChangesOnlyWhatTheLawHas;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.WhoMadeAChange.ActNamedForAPart;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.WhoMadeAChange.AmendmentsAroundAndInAnOccurrence;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.WhoMadeAChange.ModificationFromCellar;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.WhoMadeAChange.NamedBy;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.WhoMadeAChange.OnlyActsBetweenTheTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.plugin.core.PluginRegistry;

/**
 * Asks the rules of who made a difference: which of Cellar's amendments can count, which acts can
 * count, and which acts the sidenote names. It finds the facts that the rules read and gives each
 * answer to the facts of the next rule. It decides nothing about the law.
 */
@Service
public class WhoMadeIt {

  private final TheVersions versions;
  private final AmendmentsAroundAndInAnOccurrence aroundAndIn;
  private final ActChangesOnlyWhatTheLawHas whileTheLawHasIt;
  private final OnlyActsBetweenTheTexts onlyBetween;
  private final ActNamedForAPart forAPart;
  private final ModificationFromCellar fromCellar;
  private final PluginRegistry<WhoMadeADifference, WhoMadeADifference.Facts> named;

  WhoMadeIt(
      TheVersions versions,
      AmendmentsAroundAndInAnOccurrence aroundAndIn,
      ActChangesOnlyWhatTheLawHas whileTheLawHasIt,
      OnlyActsBetweenTheTexts onlyBetween,
      ActNamedForAPart forAPart,
      ModificationFromCellar fromCellar,
      List<WhoMadeADifference> named) {
    this.versions = versions;
    this.aroundAndIn = aroundAndIn;
    this.whileTheLawHasIt = whileTheLawHasIt;
    this.onlyBetween = onlyBetween;
    this.forAPart = forAPart;
    this.fromCellar = fromCellar;
    this.named = PluginRegistry.of(named);
  }

  /**
   * What the rules name for a difference, with the facts that {@link Attribution#of} puts in steps.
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
    return aroundAndIn
        .answer(new AmendmentsAroundAndInAnOccurrence.Facts(amended, difference))
        .stream()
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
    var facts =
        new WhoMadeADifference.Facts(
            Map.of(),
            Map.of(),
            Map.of(),
            List.copyOf(versions.between(included, from, to)),
            included,
            from,
            to);
    return named.getRequiredPluginFor(facts).answer(facts).candidates();
  }

  /** Returns what an act did to an occurrence, from the role of Cellar's amendment of it. */
  public Modification modificationOf(Amendment.Role role) {
    return fromCellar.answer(role);
  }

  /**
   * Returns the acts of {@code amendments} that a sidenote can name: the acts between the two
   * texts, each one time, in order.
   */
  List<ActIdentifier> actsOfCellar(
      List<Amendment> amendments, Inclusions included, Version from, Version to) {
    var between = versions.between(included, from, to);
    return amendments.stream()
        .map(Amendment::act)
        .filter(each ->
            onlyBetween.answer(new OnlyActsBetweenTheTexts.Facts(between.contains(each), false)))
        .distinct()
        .toList();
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
      Difference.Kind kind,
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
      if (!between.contains(each) && !parts.containsKey(each)) {
        forAPart
            .answer(
                new ActNamedForAPart.Facts(Applicability.daysBetween(act, each, from, to), texts))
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
      // An act is named for a part only by its tag.
      if (onlyBetween.answer(new OnlyActsBetweenTheTexts.Facts(between.contains(each), false))
          && !byCellar.containsKey(each)) {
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
            byTags, byCellar, firstText, List.copyOf(between), included, from, to);
    return new Found(named.getRequiredPluginFor(facts).answer(facts), byTags, parts, between);
  }
}
