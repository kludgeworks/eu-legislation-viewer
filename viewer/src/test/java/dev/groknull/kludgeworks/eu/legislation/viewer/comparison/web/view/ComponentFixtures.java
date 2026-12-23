// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.RuleBooks;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.Citations;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.Fixture;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Applicability;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attributed;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attribution;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparison;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Sibling;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.MadeBy;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.WhoMadeIt;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Comparing;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Differ;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.AnnexComponents;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.ControlsComponents;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.SidenoteComponents;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.Decoder;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.Encoder;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

/**
 * The fixtures of the components of the comparison: the controls, the sidenote and the fold of an
 * annex that an act inserted whole. The act is 2015/1998, from the recorded answers of Cellar
 * ({@link RecordedActs}), and the texts are its consolidations of 22 March and 1 October 2026.
 * Today is 23 November 2026 for each fixture.
 */
final class ComponentFixtures {
  private static final Differ DIFFER = RuleBooks.comparison(Differ.class);

  private static final String MODULE = "comparison";
  private static final String SIDENOTE = "sidenote";
  private static final LocalDate TODAY = LocalDate.of(2026, 11, 23);
  private static final Act AVSEC = RecordedActs.act(new ActIdentifier("32015R1998"));
  private static final Citations CITATIONS = RuleBooks.catalogue(Citations.class);
  private static final Function<ActIdentifier, String> CITE = each -> CITATIONS.cited(AVSEC, each);
  private static final ActIdentifier A2026_449 = new ActIdentifier("32026R0449");
  private static final CompareAddress PAGE =
      CompareAddress.ofFragment(
          "/eli/reg_impl/2015/1998/eng/compare/differences",
          LocalDate.of(2026, 3, 22),
          LocalDate.of(2026, 10, 1),
          null,
          null);

  private static final WhoMadeIt WHO = RuleBooks.comparison(WhoMadeIt.class);

  private ComponentFixtures() {}

  /** Returns the Differences view of {@code comparison}. */
  static DifferencesView view(Comparison comparison) {
    return DifferencesView.of(
        comparison,
        comparison.differences().stream()
            .map(each -> WHO.modificationWithoutAnAct(each.kind()))
            .toList());
  }

  /** Returns what happened to {@code difference}, as its label says it. */
  static Message label(Difference difference) {
    return DifferencesView.label(WHO.modificationWithoutAnAct(difference.kind()));
  }

  /** Returns {@code difference} as it shows without the others. */
  static DifferencesView.Shown alone(Difference difference) {
    return DifferencesView.Shown.alone(difference, WHO.modificationWithoutAnAct(difference.kind()));
  }

  /** Returns the fixtures, in the order of a review. */
  static List<Fixture> all() {
    var differences = view(comparison("02015R1998-20260322", "02015R1998-20261001"));
    var replaced = step(Modification.REPLACED);
    var applies = from(LocalDate.of(2026, 3, 22));
    var annex = alone(annex());
    return List.of(
        controls(
            "The Differences view, where one act made every difference",
            differences,
            ComparisonView.DIFFERENCES,
            new ControlsView.Legend(true, true, false, "2026/449")),
        controls(
            "The Synopsis, with a corrigendum in the legend",
            differences,
            ComparisonView.SYNOPSIS,
            new ControlsView.Legend(true, true, true, null)),
        controls(
            "A comparison with no edits to show",
            new DifferencesView(view(same()).count(), List.of(), List.of()),
            ComparisonView.WHOLE,
            new ControlsView.Legend(false, false, false, null)),
        sidenote(
            "A change that one act made, with the date that it applies from",
            attributed(Kind.CHANGED, replaced, applies),
            true),
        sidenote(
            "An insertion", attributed(Kind.INSERTED, step(Modification.INSERTED), applies), true),
        sidenote("A deletion", attributed(Kind.DELETED, step(Modification.DELETED), applies), true),
        sidenote(
            "A change that did not apply on the later day yet",
            attributed(Kind.CHANGED, replaced, from(LocalDate.of(2027, 1, 1)))
                .notApplyingYet(A2026_449, LocalDate.of(2026, 10, 1)),
            true),
        sidenote(
            "A change that the data names no act for",
            new Attributed(
                difference(Kind.CHANGED),
                Attributed.Made.by(new MadeBy.NotSaid(Modification.AMENDED)),
                List.of()),
            true),
        sidenote(
            "In the Synopsis, which names the occurrence in its own column",
            attributed(Kind.CHANGED, replaced, applies),
            false),
        sidenote(
            "A table difference with per-cell and whole-row lines", tableAttributed(false), true),
        sidenote("Prose and table changes together", tableAttributed(true), true),
        new Fixture(
            MODULE,
            "annexFold",
            "An annex that an act inserted whole",
            Map.of("shown", annex, "page", PAGE),
            words -> AnnexComponents.annexFold(words, annex, PAGE)));
  }

  private static Attributed tableAttributed(boolean withProse) {
    var step = step(Modification.REPLACED);
    var applies = from(LocalDate.of(2026, 3, 22));
    var diff =
        new Difference(
            "anx/pnt_8.1.2.3",
            Kind.CHANGED,
            new Sibling("anx/pnt_8.1.2.3", "point", "8.1.2.3"),
            withProse
                ? new Element(
                    "occurrence",
                    Map.of("eId", "anx/pnt_8.1.2.3"),
                    List.of(
                        new Element(
                            "p",
                            Map.of(),
                            List.of(
                                new Element(
                                    "diff:ins",
                                    Map.of(),
                                    List.of(
                                        new Element(
                                            "t", Map.of("v", "Changed intro"), List.of(), "")),
                                    "")),
                            "")),
                    "")
                : new Element("occurrence", Map.of("eId", "anx/pnt_8.1.2.3"), List.of(), ""),
            withProse ? 2 : 0,
            0,
            Difference.Where.outermost(),
            Difference.Before.nothing(),
            Difference.Tags.none(),
            null,
            List.of());
    return new Attributed(
        diff,
        Attributed.Made.by(
            new MadeBy.BySteps(Attribution.inSteps(List.of(step)), List.of(applies))),
        List.of(
            new Attributed.CellAttribution(
                "t0-r2",
                "t0-r2-c1",
                "Ethephon",
                Difference.CellChange.CELL,
                Kind.CHANGED,
                Attributed.Made.by(
                    new MadeBy.BySteps(Attribution.inSteps(List.of(step)), List.of(applies)))),
            new Attributed.CellAttribution(
                "t0-r3",
                "t0-r3",
                null,
                Difference.CellChange.WHOLE_ROW,
                Kind.INSERTED,
                Attributed.Made.by(
                    new MadeBy.BySteps(Attribution.inSteps(List.of(step)), List.of())))),
        !withProse);
  }

  private static Fixture controls(
      String name, DifferencesView differences, ComparisonView shown, ControlsView.Legend legend) {
    var views = ControlsView.views(PAGE, shown);
    return new Fixture(
        MODULE,
        "controls",
        name,
        Map.of("differences", differences, "views", views, "legend", legend),
        words -> ControlsComponents.controls(words, differences, views, legend));
  }

  private static Fixture sidenote(String name, Attributed attributed, boolean named) {
    var input = new HashMap<String, @Nullable Object>();
    var difference = attributed.difference();
    var shown = new DifferencesView.Shown(3, difference, label(difference));
    var view = SidenoteView.of(AVSEC, attributed, null, TODAY, Language.ENG, CITE);
    input.put("shown", shown);
    input.put("sidenote", view);
    input.put("named", named);
    return new Fixture(
        MODULE,
        SIDENOTE,
        name,
        input,
        words -> SidenoteComponents.sidenote(words, shown, view, null, named));
  }

  private static Attributed attributed(Kind kind, Attribution.Step step, Applicability applies) {
    return new Attributed(
        difference(kind),
        Attributed.Made.by(
            new MadeBy.BySteps(Attribution.inSteps(List.of(step)), List.of(applies))),
        List.of());
  }

  private static Attribution.Step step(Modification modification) {
    return new Attribution.Step(
        version("02015R1998-20260322"), List.of(A2026_449), modification, Set.of());
  }

  /** Returns that 2026/449 applies from {@code day}, as Article 2 of it sets. */
  private static Applicability from(LocalDate day) {
    return new Applicability.Applies(
        A2026_449,
        new Applying.From(day, true, List.of()),
        List.of(new ActDate.Provision(ActDate.Provision.Type.ARTICLE, "2")),
        List.of(),
        List.of());
  }

  private static Difference difference(Kind kind) {
    var eId = "anx/pnt_8.1.2.3";
    return difference(eId, kind, new Sibling(eId, "point", "8.1.2.3"));
  }

  /** Returns a difference of point 8.1.2.3 of the annex whose occurrence holds {@code words}. */
  static Difference difference(Kind kind, String words) {
    var eId = "anx/pnt_8.1.2.3";
    var text = new Element("t", Map.of("v", words), List.of(), "");
    var block = new Element("p", Map.of(), List.of(text), "");
    return difference(eId, kind, new Sibling(eId, "point", "8.1.2.3"), List.of(block));
  }

  private static Difference difference(String eId, Kind kind, Sibling occurrence) {
    return difference(eId, kind, occurrence, List.of());
  }

  private static Difference difference(
      String eId, Kind kind, Sibling occurrence, List<Element> children) {
    return new Difference(
        eId,
        kind,
        occurrence,
        new Element("occurrence", Map.of("eId", eId), children, ""),
        0,
        0,
        Difference.Where.outermost(),
        Difference.Before.nothing(),
        Difference.Tags.none(),
        null,
        List.of());
  }

  static Difference annex() {
    return difference("anx_II", Kind.INSERTED, new Sibling("anx_II", "annex", "ANNEX II"));
  }

  /**
   * Returns a difference of point 8.1.2.3 of the annex whose occurrence shows the image {@code
   * file}.
   */
  static Difference pictured(Kind kind, String file) {
    var eId = "anx/pnt_8.1.2.3";
    var image = new Element("img", Map.of("src", file), List.of(), "");
    var block = new Element("p", Map.of(), List.of(image), "");
    return difference(eId, kind, new Sibling(eId, "point", "8.1.2.3"), List.of(block));
  }

  private static Version version(String celex) {
    return AVSEC.timeline().versions().stream()
        .filter(each -> each.celex().equals(celex))
        .findFirst()
        .orElseThrow();
  }

  /** Returns the comparison of a text with itself: no provision differs. */
  private static Comparison same() {
    return comparison("02015R1998-20260322", "02015R1998-20260322");
  }

  private static Comparison comparison(String from, String to) {
    var compared = Comparing.differences(DIFFER, text(from), text(to));
    return new Comparison(
        new TextId(1),
        new TextId(1),
        compared.differences(),
        compared.closing(),
        compared.withoutPreamble());
  }

  private static Element text(String celex) {
    return Decoder.element(Encoder.encode(LegalTexts.sample("06.02.1/" + celex + ".xml")));
  }
}
