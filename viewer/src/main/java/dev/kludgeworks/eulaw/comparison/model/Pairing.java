// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.comparison.model;

import static dev.kludgeworks.eulaw.content.ElementName.NUM;

import dev.kludgeworks.eulaw.comparison.Replaced;
import dev.kludgeworks.eulaw.comparison.model.HowTwoTextsPair.Pair;
import dev.kludgeworks.eulaw.comparison.model.HowTwoTextsPair.Siblings;
import dev.kludgeworks.eulaw.comparison.model.MovedOccurrence.LocalNumberRefersToItsProvision.Around;
import dev.kludgeworks.eulaw.comparison.model.MovedOccurrence.Moved;
import dev.kludgeworks.eulaw.comparison.model.MovedOccurrence.ReadOccurrence;
import dev.kludgeworks.eulaw.comparison.model.Occurrences.Occurrence;
import dev.kludgeworks.eulaw.content.AttributeValues.ListKind;
import dev.kludgeworks.eulaw.content.AttributeValues.OccurrenceKind;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * The pairing of two texts: which occurrence of the later text is which occurrence of the earlier
 * text. {@link #of} applies the rules of {@link HowTwoTextsPair}, which {@link PairsOfTwoTexts}
 * asks, in three stages. Each stage is a function of the two texts and the pairs so far, and gives
 * the pairs that it finds. A stage pairs only occurrences that pair with none yet.
 *
 * <p>Before the stages, an occurrence of the earlier text can pair with a kept deletion of the
 * later text ({@link HowTwoTextsPair.KeptDeletionPairsFirst}). A kept deletion is not an
 * occurrence, so that occurrence pairs with none, and no stage pairs it.
 *
 * <ol>
 *   <li><b>Among siblings.</b> The occurrences in two occurrences that pair, then the occurrences
 *       in each of those pairs, to the innermost. Among siblings, the renumbered occurrences pair
 *       first, then each other occurrence by its eId.
 *   <li><b>Moved into the occurrence before it, or out of it.</b> For each pair of stage 1 or 3:
 *       the occurrences in one of the two pair with the occurrences that stand right after the
 *       other. Then the occurrences in the earlier occurrence right after it can pair with those in
 *       the later one ({@link MovedOccurrence.LevelMergedIntoTheOneBefore}).
 *   <li><b>Moved further.</b> Each occurrence that still pairs with none, in the order of the later
 *       text.
 * </ol>
 *
 * <p>The occurrences in a pair of stage 2 or 3 pair with none yet. Thus {@link #of} does the stages
 * again for them, until no stage finds a pair.
 */
final class Pairing {
  private final PairsOfTwoTexts rules;
  private final Map<String, Occurrence> earlierOf;
  private final Map<String, Occurrence> laterOf;
  private final Set<String> withKeptDeletions;
  private final Map<Occurrence, String> nums;
  private final Set<Replaced> replaced;

  private Pairing(
      PairsOfTwoTexts rules,
      Map<String, Occurrence> earlierOf,
      Map<String, Occurrence> laterOf,
      Set<String> withKeptDeletions,
      Map<Occurrence, String> nums,
      Set<Replaced> replaced) {
    this.rules = rules;
    this.earlierOf = earlierOf;
    this.laterOf = laterOf;
    this.withKeptDeletions = withKeptDeletions;
    this.nums = nums;
    this.replaced = replaced;
  }

  /**
   * Pairs the occurrences of {@code after}, the later text, with the occurrences of {@code before},
   * with the rules that {@code rules} asks.
   */
  static Pairing of(
      PairsOfTwoTexts rules, Occurrences before, Occurrences after, Set<Replaced> replaced) {
    var none =
        new Pairing(
            rules,
            Map.of(),
            Map.of(),
            rules.keptDeletionPairsFirst(before, after),
            new IdentityHashMap<>(),
            Set.copyOf(replaced));
    var pairing = settled(before, after, none, none.amongSiblings(before, after, null));
    while (true) {
      var further = movedFurther(before, after, pairing);
      if (further.isEmpty()) {
        further = movedByWords(before, after, pairing);
      }
      if (further.isEmpty()) {
        break;
      }
      var paired = pairing.with(further);
      var open = paired.among(before, after, further);
      open.addAll(paired.within(before, after, further));
      pairing = settled(before, after, paired, open);
    }
    return pairing;
  }

  /**
   * Returns each of {@code pairs}, which this pairing holds, among its siblings, for stage 2. A
   * sibling that pairs ends the siblings after a pair.
   */
  private List<Among> among(Occurrences before, Occurrences after, List<Pair> pairs) {
    var found = new ArrayList<Among>();
    for (var pair : pairs) {
      var was = pair.was();
      var is = pair.is();
      found.add(
          new Among(
              pair,
              after(siblings(before, was), was, this::paired),
              after(siblings(after, is), is, later -> was(later) != null)));
    }
    return found;
  }

  /** Returns the occurrences of {@code text} that {@code occurrence} is among, itself included. */
  private static List<Occurrence> siblings(Occurrences text, Occurrence occurrence) {
    return text.in(occurrence.parent()).stream().map(text::get).filter(Objects::nonNull).toList();
  }

  /**
   * Returns {@code pairing} with {@code pairs}, the pairs that stage 1 found, and with each pair
   * that stages 2 and 1 then find in turn, until stage 2 finds none.
   */
  private static Pairing settled(
      Occurrences before, Occurrences after, Pairing pairing, List<Among> pairs) {
    var found = pairing.with(pairs.stream().map(Among::pair).toList());
    var open = pairs;
    while (!open.isEmpty()) {
      var moved = movedIntoOrOutOf(before, after, found, open);
      open = found.within(before, after, moved);
      found = found.with(moved).with(open.stream().map(Among::pair).toList());
    }
    return found;
  }

  /** Returns what stage 1 finds in each of {@code pairs}. */
  private List<Among> within(Occurrences before, Occurrences after, List<Pair> pairs) {
    var found = new ArrayList<Among>();
    for (var pair : pairs) {
      amongSiblings(before, after, pair, found);
    }
    return found;
  }

  private Pairing with(List<Pair> pairs) {
    if (pairs.isEmpty()) {
      return this;
    }
    var earlier = new HashMap<>(earlierOf);
    var later = new HashMap<>(laterOf);
    for (var pair : pairs) {
      earlier.put(pair.is().eId(), pair.was());
      later.put(pair.was().eId(), pair.is());
    }
    return new Pairing(rules, earlier, later, withKeptDeletions, nums, replaced);
  }

  /**
   * Returns the earlier occurrence that {@code later} pairs with. Returns null if it pairs with
   * none.
   */
  @Nullable Occurrence was(Occurrence later) {
    return earlierOf.get(later.eId());
  }

  /**
   * Returns the later occurrence that {@code earlier} pairs with. Returns null if it pairs with
   * none.
   */
  @Nullable Occurrence is(Occurrence earlier) {
    return laterOf.get(earlier.eId());
  }

  /**
   * Two occurrences that pair, among their siblings.
   *
   * @param earlierAfter the siblings that stand right after the earlier one and pair with none
   *     among their siblings: up to the next sibling that pairs
   */
  @ValueObject
  private record Among(Pair pair, List<Occurrence> earlierAfter, List<Occurrence> laterAfter) {
    Among {
      earlierAfter = List.copyOf(earlierAfter);
      laterAfter = List.copyOf(laterAfter);
    }
  }

  /** The pairs that one stage found so far, and this pairing before the stage. */
  private final class Found {
    private final List<Pair> pairs = new ArrayList<>();
    private final Set<String> earlier = new HashSet<>();
    private final Set<String> later = new HashSet<>();

    void add(Pair pair) {
      pairs.add(pair);
      earlier.add(pair.was().eId());
      later.add(pair.is().eId());
    }

    /**
     * Returns whether {@code occurrence} of the earlier text pairs, with an occurrence or with a
     * kept deletion.
     */
    boolean pairsEarlier(Occurrence occurrence) {
      return paired(occurrence) || earlier.contains(occurrence.eId());
    }

    /** Returns whether {@code occurrence} of the later text pairs. */
    boolean pairsLater(Occurrence occurrence) {
      return was(occurrence) != null || later.contains(occurrence.eId());
    }
  }

  /**
   * Returns whether {@code earlier}, an occurrence of the earlier text, pairs with an occurrence or
   * with a kept deletion.
   */
  private boolean paired(Occurrence earlier) {
    return is(earlier) != null || withKeptDeletions.contains(earlier.eId());
  }

  /**
   * Stage 1. Pairs the occurrences in the two occurrences of {@code within}, and the occurrences in
   * each pair in turn. If {@code within} is null, pairs the outermost occurrences of the two texts.
   * None of these occurrences pairs yet. An occurrence of the earlier text that pairs with a kept
   * deletion is not among them. Returns the pairs, the innermost first.
   */
  private List<Among> amongSiblings(Occurrences before, Occurrences after, @Nullable Pair within) {
    var found = new ArrayList<Among>();
    amongSiblings(before, after, within, found);
    return found;
  }

  private void amongSiblings(
      Occurrences before, Occurrences after, @Nullable Pair within, List<Among> found) {
    var was = within == null ? null : within.was();
    var is = within == null ? null : within.is();
    var earlierSiblings = in(before, was).stream().filter(each -> !paired(each)).toList();
    var laterSiblings = in(after, is).stream().filter(each -> was(each) == null).toList();
    var siblings =
        new Siblings(
            earlierSiblings,
            laterSiblings,
            was == null ? null : was.eId(),
            is == null ? null : is.eId(),
            () -> words(earlierSiblings),
            () -> words(laterSiblings));
    var pairs = rules.amongSiblings(siblings);
    var earlier = pairs.stream().map(pair -> pair.was().eId()).collect(Collectors.toSet());
    var later = pairs.stream().map(pair -> pair.is().eId()).collect(Collectors.toSet());
    var here = new ArrayList<Among>();
    for (var pair : pairs) {
      amongSiblings(before, after, pair, found);
      here.add(
          new Among(
              pair,
              after(siblings.earlier(), pair.was(), each -> earlier.contains(each.eId())),
              after(siblings.later(), pair.is(), each -> later.contains(each.eId()))));
    }
    found.addAll(here);
  }

  /**
   * Returns the occurrences of {@code siblings} that stand right after {@code occurrence} and pair
   * with none: up to the next sibling that pairs. {@code paired} tells whether a sibling pairs.
   */
  private static List<Occurrence> after(
      List<Occurrence> siblings, Occurrence occurrence, Predicate<Occurrence> paired) {
    var found = new ArrayList<Occurrence>();
    for (var i = siblings.indexOf(occurrence) + 1; i < siblings.size(); i++) {
      var each = siblings.get(i);
      if (paired.test(each)) {
        break;
      }
      found.add(each);
    }
    return found;
  }

  /**
   * Stage 2. For each of {@code pairs}, pairs the occurrences that moved into the later occurrence
   * or out of the earlier one, and then the occurrences in the earlier sibling right after it that
   * merged into it. {@code pairing} holds the pairs so far. Returns the pairs that it finds.
   */
  private static List<Pair> movedIntoOrOutOf(
      Occurrences before, Occurrences after, Pairing pairing, List<Among> pairs) {
    var found = pairing.new Found();
    for (var among : pairs) {
      // Moved in: the occurrences stood after the earlier occurrence, and are in the later one.
      pairing.moved(among.earlierAfter(), in(after, among.pair().is()), found);
      // Moved out: the occurrences were in the earlier occurrence, and stand after the later one.
      pairing.moved(in(before, among.pair().was()), among.laterAfter(), found);
      // Merged: the earlier occurrence right after the pair is now part of the later one.
      pairing.merged(before, after, among.pair(), found);
    }
    return found.pairs;
  }

  private void merged(Occurrences before, Occurrences after, Pair pair, Found found) {
    var siblings = siblings(before, pair.was());
    var next = siblings.indexOf(pair.was()) + 1;
    if (next >= siblings.size() || found.pairsEarlier(siblings.get(next))) {
      return;
    }
    var candidate = siblings.get(next);
    var from = in(before, candidate).stream().filter(each -> !found.pairsEarlier(each)).toList();
    var to = in(after, pair.is()).stream().filter(each -> !found.pairsLater(each)).toList();
    if (from.isEmpty() || to.isEmpty()) {
      return;
    }
    var kind = candidate.element().attribute(OccurrenceKind.KIND_KEY);
    rules
        .moved(
            new MovedOccurrence.MergedIntoTheOneBefore(
                kind,
                num(candidate),
                from.stream().map(this::read).toList(),
                to.stream().map(this::read).toList()))
        .forEach(found::add);
  }

  private void moved(List<Occurrence> earlier, List<Occurrence> later, Found found) {
    var from = earlier.stream().filter(occurrence -> !found.pairsEarlier(occurrence)).toList();
    var to = later.stream().filter(occurrence -> !found.pairsLater(occurrence)).toList();
    if (from.isEmpty() || to.isEmpty()) {
      return;
    }
    rules
        .moved(
            new MovedOccurrence.IntoOrOutOf(
                from.stream().map(this::read).toList(), to.stream().map(this::read).toList()))
        .forEach(found::add);
  }

  /** Returns {@code occurrence} as the comparison reads it: its num and its words. */
  private ReadOccurrence read(Occurrence occurrence) {
    return new ReadOccurrence(
        occurrence, num(occurrence), rules.words(HowTwoTextsPair.substantive(occurrence)));
  }

  /**
   * Returns how often each word occurs in what each of {@code occurrences} says, without its num
   * and its headings.
   */
  private List<Map<String, Integer>> words(List<Occurrence> occurrences) {
    return occurrences.stream()
        .map(each -> rules.words(HowTwoTextsPair.substantive(each)))
        .toList();
  }

  /** Returns what the num of {@code occurrence} says, as the comparison reads it, or "". */
  private String num(Occurrence occurrence) {
    return nums.computeIfAbsent(
        occurrence,
        each ->
            each.blocks().stream()
                .filter(block -> block.name() == NUM)
                .findFirst()
                .map(rules::num)
                .orElse(""));
  }

  /**
   * Stage 3. Pairs the occurrences that pair with none and moved further. {@code pairing} holds the
   * pairs so far. The moved rules look in the groups by what an occurrence moves by. Then the rule
   * replaced-occurrence-pairs looks in the groups by the last part of the eId. Returns the pairs.
   */
  private static List<Pair> movedFurther(Occurrences before, Occurrences after, Pairing pairing) {
    var found = pairing.new Found();
    pairing.further(
        found,
        before,
        after,
        pairing.alone(before, true, pairing::movesBy),
        pairing.alone(after, false, pairing::movesBy),
        pairing.rules::moved);
    pairing.further(
        found,
        before,
        after,
        pairing.alone(before, true, Pairing::lastPart),
        pairing.alone(after, false, Pairing::lastPart),
        pairing.rules::replaced);
    return found.pairs;
  }

  /** Returns what {@code occurrence} moves by (the rule unnumbered-occurrence-moves-by-its-eid). */
  private String movesBy(Occurrence occurrence) {
    return rules.movesBy(num(occurrence), occurrence.eId());
  }

  /**
   * Returns the last part of the eId of {@code occurrence}. The rule replaced-occurrence-pairs
   * pairs only occurrences with the same last part.
   */
  private static String lastPart(Occurrence occurrence) {
    return occurrence.eId().substring(occurrence.eId().lastIndexOf('/') + 1);
  }

  /**
   * Adds to {@code found} the pairs that {@code rule} finds in each group of the occurrences that
   * pair with none. {@code earlier} and {@code later} hold the groups, by the same keys.
   */
  private void further(
      Found found,
      Occurrences before,
      Occurrences after,
      Map<String, List<Occurrence>> earlier,
      Map<String, List<Occurrence>> later,
      Function<MovedOccurrence.Further, List<Pair>> rule) {
    for (var segment : later.entrySet()) {
      var from = earlier.getOrDefault(segment.getKey(), List.of());
      for (var is : segment.getValue()) {
        var isNum = num(is);
        for (var was : from) {
          if (found.pairsEarlier(was) || found.pairsLater(is)) {
            continue;
          }
          var wasNum = num(was);
          var eachAroundPairs = inPaired(was, before, true) && inPaired(is, after, false);
          var further =
              new MovedOccurrence.Further(
                  was,
                  is,
                  wasNum,
                  isNum,
                  eachAroundPairs,
                  wasNum.equals(isNum) && sameCitation(before, after, was, is, isNum),
                  () -> alone(before, after, was, is, from, segment.getValue()),
                  () -> HowTwoTextsPair.words(was, is, rules::words),
                  replaced.stream()
                      .filter(each ->
                          each.places().contains(was.eId()) || each.places().contains(is.eId()))
                      .toList());
          var pairs = rule.apply(further);
          if (!pairs.isEmpty()) {
            found.add(pairs.getFirst());
            break;
          }
        }
      }
    }
  }

  private static List<Pair> movedByWords(Occurrences before, Occurrences after, Pairing pairing) {
    var earlier =
        byWords(before.byEId().values().stream().filter(each -> !pairing.paired(each)).toList());
    var later =
        byWords(after.byEId().values().stream().filter(each -> pairing.was(each) == null).toList());
    var pairs = new ArrayList<Pair>();
    later.forEach((words, occurrences) -> {
      var from = earlier.getOrDefault(words, List.of());
      if (!from.isEmpty()) {
        var was = from.getFirst();
        var is = occurrences.getFirst();
        var wasHolder = pairing.numberedHolder(before, was);
        var isHolder = pairing.numberedHolder(after, is);
        pairs.addAll(
            pairing.rules.moved(
                new Moved.SameWords(
                    was,
                    is,
                    words.length(),
                    from.size(),
                    occurrences.size(),
                    pairing.place(was, wasHolder),
                    pairing.place(is, isHolder),
                    wasHolder != null && isHolder != null && isHolder.equals(pairing.is(wasHolder)),
                    pairing.sameCitation(before, after, was, is, pairing.num(is)),
                    was.element().attribute(OccurrenceKind.KIND_KEY)
                        == is.element().attribute(OccurrenceKind.KIND_KEY))));
      }
    });
    return pairs;
  }

  /** Returns where {@code occurrence} is in {@code holder}, its nearest numbered holder. */
  private Moved.Place place(Occurrence occurrence, @Nullable Occurrence holder) {
    var list = occurrence.list();
    return new Moved.Place(
        num(occurrence),
        list == null ? null : list.attribute(ListKind.KIND_KEY),
        holder == null ? null : num(holder),
        holder == null ? -1 : holder.occurrences().indexOf(occurrence.eId()));
  }

  private static Map<String, List<Occurrence>> byWords(List<Occurrence> occurrences) {
    return occurrences.stream()
        .collect(
            Collectors.groupingBy(
                HowTwoTextsPair::substantive, LinkedHashMap::new, Collectors.toList()));
  }

  /**
   * Returns whether the num {@code num} of {@code is} cites the provision that the num of {@code
   * was} cites: the rule local-number-refers-to-its-provision.
   */
  private boolean sameCitation(
      Occurrences before, Occurrences after, Occurrence was, Occurrence is, String num) {
    var definition = is.element().attribute(OccurrenceKind.KIND_KEY) == OccurrenceKind.DEFINITION;
    return rules.sameCitation(num, definition, () -> around(before, after, was, is));
  }

  /**
   * Returns the numbered occurrences around {@code was} and {@code is}, the nearest first, up to
   * the step where one of the two has none ({@link Around}).
   */
  private List<Around> around(
      Occurrences before, Occurrences after, Occurrence was, Occurrence is) {
    var found = new ArrayList<Around>();
    var earlier = numberedHolder(before, was);
    var later = numberedHolder(after, is);
    while (earlier != null && later != null) {
      found.add(new Around(num(earlier), num(later), Objects.equals(is(earlier), later)));
      earlier = numberedHolder(before, earlier);
      later = numberedHolder(after, later);
    }
    if (earlier != null || later != null) {
      found.add(
          new Around(
              earlier == null ? null : num(earlier), later == null ? null : num(later), false));
    }
    return found;
  }

  private @Nullable Occurrence numberedHolder(Occurrences text, Occurrence occurrence) {
    for (var holder = text.around(occurrence.eId(), occurrence.parent());
        holder != null;
        holder = text.around(holder.eId(), holder.parent())) {
      if (!num(holder).isEmpty()) {
        return holder;
      }
    }
    return null;
  }

  /**
   * Returns whether {@code was} and {@code is} are the only occurrences of {@code earlier} and
   * {@code later} in the two occurrences that hold them, the nearest that pair with each other.
   * {@code earlier} and {@code later} are the occurrences that pair with none and have their
   * segment.
   */
  private boolean alone(
      Occurrences before,
      Occurrences after,
      Occurrence was,
      Occurrence is,
      List<Occurrence> earlier,
      List<Occurrence> later) {
    var holder = after.get(Objects.requireNonNullElse(is.parent(), ""));
    while (holder != null) {
      var paired = was(holder);
      if (paired != null && holds(before, paired, was)) {
        break;
      }
      holder = after.get(Objects.requireNonNullElse(holder.parent(), ""));
    }
    var earlierHolder = holder == null ? null : was(holder);
    var at = holder;
    return earlier.stream().filter(each -> holds(before, earlierHolder, each)).limit(2).count() == 1
        && later.stream().filter(each -> holds(after, at, each)).limit(2).count() == 1;
  }

  /**
   * Returns the occurrences of {@code occurrences} that pair with none, grouped by {@code by}, in
   * document order. {@code earlier} tells whether they are the occurrences of the earlier text.
   */
  private Map<String, List<Occurrence>> alone(
      Occurrences occurrences, boolean earlier, Function<Occurrence, String> by) {
    var found = new LinkedHashMap<String, List<Occurrence>>();
    for (var occurrence : occurrences.byEId().values()) {
      if (earlier ? !paired(occurrence) : was(occurrence) == null) {
        var key = by.apply(occurrence);
        found.computeIfAbsent(key, each -> new ArrayList<>()).add(occurrence);
      }
    }
    return found;
  }

  /**
   * Returns whether {@code holder} of {@code occurrences} holds {@code occurrence}. The whole text,
   * a null {@code holder}, holds each occurrence.
   */
  private static boolean holds(
      Occurrences occurrences, @Nullable Occurrence holder, Occurrence occurrence) {
    if (holder == null) {
      return true;
    }
    var at = occurrence.parent();
    while (at != null) {
      if (at.equals(holder.eId())) {
        return true;
      }
      at = parentOf(occurrences, at);
    }
    return false;
  }

  /** Returns the eId of what holds the occurrence {@code eId}, or null. */
  private static @Nullable String parentOf(Occurrences occurrences, String eId) {
    var occurrence = occurrences.get(eId);
    return occurrence == null ? null : occurrence.parent();
  }

  /**
   * Returns whether each occurrence that {@code occurrence} of {@code occurrences} is in pairs.
   * {@code earlier} tells whether they are the occurrences of the earlier text.
   */
  private boolean inPaired(Occurrence occurrence, Occurrences occurrences, boolean earlier) {
    var at = occurrence.parent();
    while (at != null) {
      var holder = occurrences.get(at);
      if (holder == null || (earlier ? is(holder) : was(holder)) == null) {
        return false;
      }
      at = holder.parent();
    }
    return true;
  }

  /**
   * Returns the occurrences directly in {@code occurrence} of {@code occurrences}, or its outermost
   * occurrences.
   */
  private static List<Occurrence> in(Occurrences occurrences, @Nullable Occurrence occurrence) {
    var found = new ArrayList<Occurrence>();
    for (var eId : occurrences.in(occurrence == null ? null : occurrence.eId())) {
      var each = occurrences.get(eId);
      if (each != null) {
        found.add(each);
      }
    }
    return found;
  }
}
