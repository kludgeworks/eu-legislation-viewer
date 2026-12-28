// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ChangeOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CitedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Histories;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Laws;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.SampleTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.VersionsCompared;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.CatalogueApis;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attributed;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attributions;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparison;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ComparisonServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.Asking;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.TheChangesOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.WhenItApplies;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.WhoMadeIt;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Comparing;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Differ;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.NeighboursOfAText;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Wording;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.ComparisonViews;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.DifferenceViews;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView.Shown;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outline;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.ImageBindings;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jspecify.annotations.Nullable;

/**
 * A comparison of two sample texts of an act that Cellar's recorded answers hold, with who made
 * each difference, written in the views of the page from the same facts as the controller gives
 * them. It leaves out the steps of the tables and the text where a change that no act names first
 * appears. The images of the texts are spans. Today is 23 November 2026.
 *
 * @param page the address of the compare page of the act, for example {@code
 *     /eli/reg_impl/2015/1998/eng/compare}
 */
record RecordedComparison(
    String page,
    Act act,
    VersionsCompared versions,
    Element later,
    Attributions.Compared compared,
    CitedActs cited) {
  static final Words WORDS = Words.in(Locale.UK);
  static final String AVSEC = "/eli/reg_impl/2015/1998/eng/compare";

  private static final LocalDate TODAY = LocalDate.of(2026, 11, 23);
  private static final ImageBindings NO_IMAGES = new ImageBindings(null, null);
  private static final Differ DIFFER = ComparisonServices.get(Differ.class);
  private static final WhoMadeIt WHO = ComparisonServices.get(WhoMadeIt.class);
  private static final TheChangesOfAnAct CHANGES = ComparisonServices.get(TheChangesOfAnAct.class);
  private static final WhenItApplies WHEN = ComparisonServices.get(WhenItApplies.class);
  private static final NeighboursOfAText NEIGHBOURS =
      ComparisonServices.get(NeighboursOfAText.class);
  private static final Wording WORDING = ComparisonServices.get(Wording.class);
  private static final Histories HISTORIES = CatalogueApis.histories();
  private static final Laws LAWS = CatalogueApis.laws();
  private static final Map<String, RecordedComparison> MADE = new ConcurrentHashMap<>();

  /**
   * Returns the comparison of the texts of 2015/1998 of 22 March and of 1 October 2026: 2026/449
   * changed the points (c), (e) and (g) of 8.1.2.3 and of 9.1.2.3.
   */
  static RecordedComparison marchToOctober() {
    return of(AVSEC, "32015R1998", LocalDate.of(2026, 3, 22), LocalDate.of(2026, 10, 1));
  }

  /**
   * Returns the comparison of the texts of the act {@code celex} of {@code from} and of {@code to},
   * whose compare page is at {@code page}. It is made one time in a run.
   */
  static RecordedComparison of(String page, String celex, LocalDate from, LocalDate to) {
    return MADE.computeIfAbsent(
        String.join(" ", page, celex, from.toString(), to.toString()),
        key -> make(page, celex, from, to));
  }

  private static RecordedComparison make(
      String page, String celex, LocalDate fromDay, LocalDate toDay) {
    var act = RecordedActs.act(new ActIdentifier(celex));
    var versions =
        HISTORIES
            .versions(act, Language.ENG, fromDay, toDay, null, Map.of())
            .orElseThrow(() -> new AssertionError("No texts of " + fromDay + " and " + toDay));
    var from = versions.from();
    var to = versions.to();
    var included = versions.included();
    var earlier = LegalTexts.stored(from.celex());
    var later = LegalTexts.stored(to.celex());
    var differences = Comparing.differences(DIFFER, earlier, later);
    var comparison =
        new Comparison(
            new TextId(1),
            new TextId(2),
            differences.differences(),
            differences.closing(),
            differences.withoutPreamble());
    var laterTags = tags(later);
    var amended = HISTORIES.amended(act, from, to, tags(earlier), laterTags, Language.ENG);
    var between = Asking.between(included, from, to, List.of());
    var found = new ArrayList<Attributed>();
    var amendments = new ArrayList<List<Amendment>>();
    var asks = new HashSet<ChangeOfAnAct>();
    for (var difference : comparison.differences()) {
      var ofTheOccurrence = WHO.amendmentsOf(amended, difference, laterTags, included, from, to);
      var attributed =
          WHO.attributed(
              act,
              included,
              from,
              to,
              between,
              difference,
              ofTheOccurrence,
              WHO.atAndAround(amended, difference));
      amendments.add(ofTheOccurrence);
      found.add(attributed);
      asks.addAll(WHO.asks(act, from, to, attributed, ofTheOccurrence));
    }
    var applying = LAWS.applying(act, asks);
    var notApplying =
        LAWS.notApplyingYet(
            LAWS.of(act, Language.ENG, SampleTexts.of(act, null)),
            to,
            to.date(),
            comparison.differences().stream().map(Difference::eId).toList());
    var each = new ArrayList<Attributed>();
    for (var i = 0; i < found.size(); i++) {
      var placed = WHO.applied(act, included, from, to, found.get(i), amendments.get(i), applying);
      each.add(
          notApplying
              .at(placed.difference().eId())
              .map(prospective -> placed.notApplyingYet(prospective, notApplying.day()))
              .orElse(placed));
    }
    return new RecordedComparison(
        page,
        act,
        versions,
        later,
        new Attributions.Compared(
            comparison,
            new TextId(2),
            LegalTexts.outline(earlier),
            LegalTexts.outline(later),
            amended,
            each),
        HISTORIES.cited(act, Language.ENG, included.through(versions.timeline().latest())));
  }

  private static TextTags tags(Element text) {
    return TextTags.of(LegalTexts.outline(text), LegalTexts.tagging(text));
  }

  /** Returns the address of the fragments of the comparison, in {@code view}. */
  CompareAddress address(ComparisonView view) {
    return CompareAddress.ofFragment(page + "/differences", from(), to(), null, view.parameter());
  }

  private LocalDate from() {
    return versions.from().date();
  }

  private LocalDate to() {
    return versions.to().date();
  }

  /** Returns the differences as the Differences view shows them. */
  DifferencesView differences() {
    var comparison = compared.comparison();
    return DifferencesView.of(
        comparison,
        comparison.differences().stream()
            .map(each -> WHO.modificationWithoutAnAct(each.kind()))
            .toList());
  }

  /** Returns the differences that the views show, in their order. */
  List<Shown> shown() {
    return differences().passages().stream()
        .filter(Shown.class::isInstance)
        .map(Shown.class::cast)
        .toList();
  }

  /** Returns what the three views have in common, as {@code view} shows it. */
  ComparedView view(ComparisonView view) {
    var page = address(view);
    var shown = shown();
    var sidenotes = new HashMap<Integer, SidenoteView>();
    Function<ActIdentifier, String> cite = cited::cite;
    for (var each : shown) {
      sidenotes.put(
          each.number(),
          SidenoteView.of(act, compared.of(each.difference()), null, TODAY, Language.ENG, cite));
    }
    var inOrder = shown.stream().map(Shown::difference).toList();
    return new ComparedView(
        differences(),
        OutlineView.of(compared.outline(), inOrder, inOrder.stream().map(this::said).toList()),
        sidenotes,
        SidenotePieces.of(sidenotes.values()),
        page,
        ControlsView.views(page, view),
        ControlsView.legend(
            CHANGES.summary(inOrder.stream().map(compared::of).toList()), cited::plain));
  }

  /** Returns what the nums of {@code difference} say, for the label of its outline row. */
  private OutlineView.Said said(Difference difference) {
    if (difference.where().section() == null) {
      return new OutlineView.Said("", "");
    }
    var num = num(difference.shown());
    var lead = difference.before().lead();
    return new OutlineView.Said(num, num.isEmpty() && lead != null ? num(lead) : "");
  }

  private static String num(Element occurrence) {
    return occurrence.children().stream()
        .filter(child -> child.name().equals("num"))
        .findFirst()
        .map(WORDING::joined)
        .orElse("");
  }

  /** Returns the Differences view, as the page loads it. */
  Document differencesView() {
    return Jsoup.parse(
        ComparisonViews.differences(
            WORDS,
            view(ComparisonView.DIFFERENCES),
            "/content/" + compared.later() + "/occurrences",
            NO_IMAGES));
  }

  /** Returns the Whole text view, as the page loads it. */
  Document wholeView() {
    return Jsoup.parse(
        ComparisonViews.whole(
            WORDS, view(ComparisonView.WHOLE), WholeTextView.of(later, shown()), NO_IMAGES));
  }

  /**
   * Returns the Synopsis, as the page loads it: the occurrences beside the folds, each with what
   * last changed it.
   */
  Document synopsisView() {
    var same = new HashSet<String>();
    for (var passage : differences().passages()) {
      if (passage instanceof DifferencesView.Fold fold) {
        fold.beside().forEach(occurrence -> same.add(occurrence.eId()));
      }
    }
    var occurrences = new HashMap<String, Element>();
    var lastChanges = new HashMap<String, SidenoteView.History>();
    NEIGHBOURS
        .of(later, LegalTexts.tagging(later), same)
        .forEach((eId, neighbour) -> {
          occurrences.put(eId, neighbour.occurrence());
          var lastChange =
              Asking.lastChange(WHEN, act, versions.included(), versions.to(), neighbour.tags());
          lastChanges.put(eId, SidenoteView.history(act, lastChange, Language.ENG, cited::cite));
        });
    var page = address(ComparisonView.SYNOPSIS);
    return Jsoup.parse(
        ComparisonViews.synopsis(
            WORDS,
            view(ComparisonView.SYNOPSIS),
            new SynopsisLedger(
                occurrences, lastChanges, page.earlier(), page.later(), page.same(from(), to())),
            NO_IMAGES));
  }

  /**
   * Returns the differences at the occurrence {@code eId} as the place fragment writes them, with
   * the lead line of the act that a comparison of the changes of {@code only} names.
   */
  Document place(String eId, @Nullable ActIdentifier only) {
    var at =
        CHANGES
            .at(
                compared.comparison().differences(),
                List.of(eId),
                only,
                () -> Optional.of(compared.each()))
            .orElseThrow();
    var taggedBy = at.taggedBy();
    var lead =
        taggedBy == null ? null : Message.of("place.tagged").with("act", cited.plain(taggedBy));
    return Jsoup.parse(
        DifferenceViews.place(WORDS, alone(at.differences()), placeAddress(), lead, NO_IMAGES));
  }

  /** Returns the wording of the occurrence {@code eId} on the two days, side by side. */
  Document sides(String eId) {
    var at =
        CHANGES
            .at(compared.comparison().differences(), List.of(eId), null, Optional::empty)
            .orElseThrow();
    return Jsoup.parse(
        DifferenceViews.sides(WORDS, alone(at.differences()), placeAddress(), NO_IMAGES));
  }

  private CompareAddress placeAddress() {
    return CompareAddress.ofFragment(page + "/place", from(), to(), null, null);
  }

  private static List<Shown> alone(List<Difference> differences) {
    return differences.stream()
        .map(each -> Shown.alone(each, WHO.modificationWithoutAnAct(each.kind())))
        .toList();
  }

  /** Returns the outline of the occurrence {@code eId} of the later text, as its box loads it. */
  Document outlineOf(String eId) {
    var entry =
        find(compared.outline().entries(), eId)
            .orElseThrow(() -> new AssertionError("No occurrence " + eId));
    return Jsoup.parse(
        DifferenceViews.annexOutline(
            WORDS,
            entry.entries(),
            CompareAddress.ofFragment(page + "/difference", from(), to(), null, null)));
  }

  private static Optional<Outline.Entry> find(List<Outline.Entry> entries, String eId) {
    for (var entry : entries) {
      if (entry.eId().equals(eId)) {
        return Optional.of(entry);
      }
      var found = find(entry.entries(), eId);
      if (found.isPresent()) {
        return found;
      }
    }
    return Optional.empty();
  }
}
