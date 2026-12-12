// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web;

import static dev.groknull.kludgeworks.eu.legislation.viewer.site.HtmlParity.assertSameLegalText;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparison;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Differ;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView.Fold;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView.Lead;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView.Shown;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.RowFoldLinks;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.Decoder;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.Encoder;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.ComparisonRenderers;
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.LegalHtml;
import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.LegalRenderer;
import gg.jte.Content;
import gg.jte.output.StringOutput;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

/**
 * Tests that the comparison's pages get the same legal text from {@link LegalHtml} as from {@link
 * LegalRenderer}, on the pairs of versions among the converter's samples that the comparison's
 * tests compare. For each pair, it compares what each view writes with the legal-text renderer: the
 * Whole text ({@link WholeText} against {@link JteWholeText}), each difference as the Differences,
 * Synopsis, Sides, Place and Either views write it, each lead, each neighbour, and each row that a
 * folded-rows fragment writes.
 */
class LegalHtmlPagesTest {
  private static final TextId BEFORE = new TextId(1);
  private static final TextId AFTER = new TextId(2);
  private static final CompareAddress PAGE =
      CompareAddress.ofFragment(
          "/eli/reg_impl/2015/1998/eng/compare/differences",
          LocalDate.of(2026, 3, 22),
          LocalDate.of(2026, 10, 1),
          null,
          null);

  /** The pairs that {@code DifferSamplesTest} compares, earlier then later. */
  private static final List<List<String>> PAIRS =
      List.of(
          List.of("05.10/02006D0944-20101216.xml", "05.51/02006D0944-20131112.xml"),
          List.of("06.02.1/02017G0119-20220128.xml", "06.02.1/02017G0119-20260429.xml"),
          List.of("06.02.1/02018R2019-20250220.xml", "06.02.1/02018R2019-20250623.xml"),
          List.of("06.02.1/02022D2319-20241216.xml", "06.02.1/02022D2319-20250326.xml"),
          List.of("05.55/32015R1998.xml", "05.51/02015R1998-20160229.xml"),
          List.of("05.51/02015R1998-20160229.xml", "05.56/02015R1998-20200216.xml"),
          List.of("05.56/02015R1998-20200216.xml", "05.59/02015R1998-20211231.xml"),
          List.of("05.59/02015R1998-20211231.xml", "06.02.1/02015R1998-20260101.xml"),
          List.of("06.02.1/02015R1998-20260101.xml", "06.02.1/02015R1998-20260322.xml"),
          List.of("06.02.1/02015R1998-20260322.xml", "06.02.1/02015R1998-20261001.xml"),
          List.of("05.55/32015R1998.xml", "06.02.1/02015R1998-20261001.xml"),
          List.of("06.02.1/02015R1998-20261001.xml", "06.02.1/02015R1998-20260101.xml"));

  /**
   * The cases that the pairs have, as {@link #cases} names them. They have no deleted provision at
   * the end and no deleted provision with an image: {@link
   * #theWholeTextWritesADeletionAtTheEndAndADeletedImageAsJteDoes} makes them from a pair.
   */
  private static final List<String> CASES =
      List.of(
          "a changed provision with a changed occurrence in it",
          "an inserted provision",
          "a deleted provision before an occurrence",
          "a deleted provision after an occurrence",
          "deleted provisions at one occurrence",
          "words deleted in a provision",
          "folded rows of a changed table");

  @Test
  void eachViewWritesTheSameLegalTextOnEachPair() {
    var found = new HashMap<String, Integer>();
    assertAll(
        PAIRS.stream()
            .map(pair ->
                (Executable)
                    () -> {
                      var compared = Compared.of(pair.get(0), pair.get(1));
                      cases(compared).forEach(each -> found.merge(each, 1, Integer::sum));
                      assertAll(
                          String.join(" to ", pair),
                          Stream.concat(
                              Stream.of(() -> assertWholeTextParity(compared)),
                              compared.parts().stream()
                                  .map(part ->
                                      (Executable)
                                          () ->
                                              assertSameLegalText(
                                                  part.render(compared.compose()),
                                                  part.render(compared.jte())))));
                    }));
    System.out.printf("Cases in the %d pairs: %s%n", PAIRS.size(), found);
    assertThat(found.keySet()).as("the cases of the pairs").containsAll(CASES);
  }

  /**
   * Takes the deleted provisions of a pair and gives each an image of the earlier text, and puts
   * the first one at the end of the text. The pairs have neither case.
   */
  @Test
  void theWholeTextWritesADeletionAtTheEndAndADeletedImageAsJteDoes() {
    var pair = Compared.of("05.59/02015R1998-20211231.xml", "06.02.1/02015R1998-20260101.xml");
    var shown = new ArrayList<Shown>();
    var atTheEnd = false;
    for (var each : pair.shown()) {
      var difference = each.difference();
      if (difference.kind() != Kind.DELETED) {
        shown.add(each);
        continue;
      }
      var where = difference.where();
      var image =
          new Element(
              "p",
              Map.of(),
              List.of(new Element("img", Map.of("src", "deleted.tif"), List.of(), "")),
              "");
      var children = new ArrayList<>(difference.shown().children());
      children.add(image);
      var deleted =
          new Difference(
              difference.eId(),
              difference.kind(),
              difference.occurrence(),
              new Element(
                  difference.shown().name(),
                  difference.shown().attributes(),
                  children,
                  difference.shown().text()),
              difference.inserted(),
              difference.deleted(),
              atTheEnd
                  ? where
                  : new Difference.Where(where.parent(), where.list(), where.section(), null),
              difference.before(),
              difference.tags(),
              difference.whole(),
              difference.tables());
      atTheEnd = true;
      shown.add(new Shown(each.number(), deleted, each.label()));
    }
    var compared = pair.with(shown, Set.of("deleted.tif"));

    assertThat(cases(compared))
        .contains("a deleted provision at the end", "a deleted provision with an image");
    assertWholeTextParity(compared);
    assertThat(write(wholeText(compared))).contains("/images/1/deleted.tif?v=v1");
    for (var each : compared.shown()) {
      var deleted = each.kind().equals("deleted");
      assertSameLegalText(
          write(compared.compose().element(each.folded(PAGE), deleted)),
          write(compared.jte().element(each.folded(PAGE), deleted)));
    }
  }

  /**
   * Prints the time of the Whole text view of the largest pair with each renderer, the median of 20
   * after a warm-up. It measures; it does not pass or fail on time.
   */
  @Test
  void printsTheTimeOfTheWholeTextOfTheLargestPair() {
    var compared = Compared.of("05.55/32015R1998.xml", "06.02.1/02015R1998-20261001.xml");
    var jte = new long[20];
    var compose = new long[20];
    for (var round = 0; round < 30; round++) {
      var start = System.nanoTime();
      var unusedJte = write(jteWholeText(compared));
      var middle = System.nanoTime();
      var unusedCompose = write(wholeText(compared));
      var end = System.nanoTime();
      if (round >= 10) {
        jte[round - 10] = middle - start;
        compose[round - 10] = end - middle;
      }
    }
    System.out.printf(
        Locale.ROOT,
        "Whole text of %d differences, %,d characters: jte %.1f ms, LegalHtml %.1f ms (median of"
            + " 20)%n",
        compared.shown().size(),
        write(wholeText(compared)).length(),
        median(jte),
        median(compose));
  }

  private static void assertWholeTextParity(Compared compared) {
    var compose = write(wholeText(compared));
    assertThat(compose).doesNotContain("legal-text-hole");
    assertSameLegalText(compose, write(jteWholeText(compared)));
  }

  private static Content wholeText(Compared compared) {
    return WholeText.of(
        compared.later(), compared.shown(), compared.legalHtml(), occurrence(), edited());
  }

  private static Content jteWholeText(Compared compared) {
    return JteWholeText.of(
        compared.later(), compared.shown(), compared.legalRenderer(), occurrence(), edited());
  }

  /** The occurrence of a difference in the Whole text, as the controller gives it. */
  private static Function<Shown, Element> occurrence() {
    return each -> RowFoldLinks.of(each.difference().shown(), each.fragment(PAGE));
  }

  /** A stand-in for the difference's template: a wrapper with its number. */
  private static BiFunction<Shown, Content, Content> edited() {
    return (each, occurrence) ->
        out -> {
          out.writeContent("<article data-number=\"" + each.number() + "\">");
          occurrence.writeTo(out);
          out.writeContent("</article>");
        };
  }

  /** Returns the cases of {@link #CASES} that {@code compared} has. */
  private static Set<String> cases(Compared compared) {
    var cases = new HashSet<String>();
    var laterIds = new HashSet<String>();
    collectIds(compared.later(), laterIds);
    var anchors = new HashMap<String, Integer>();
    for (var each : compared.shown()) {
      var difference = each.difference();
      if (difference.kind() == Kind.INSERTED) {
        cases.add("an inserted provision");
      } else if (difference.kind() == Kind.CHANGED) {
        if (compared.shown().stream()
            .anyMatch(other ->
                other != each
                    && other.difference().kind() == Kind.CHANGED
                    && other.difference().eId().startsWith(difference.eId() + "/"))) {
          cases.add("a changed provision with a changed occurrence in it");
        }
        if (has(difference.shown(), "diff:del")) {
          cases.add("words deleted in a provision");
        }
      } else {
        var stands = difference.where().stands();
        if (stands == null || !laterIds.contains(stands.eId())) {
          cases.add("a deleted provision at the end");
        } else {
          cases.add(
              stands.after()
                  ? "a deleted provision after an occurrence"
                  : "a deleted provision before an occurrence");
          anchors.merge(stands.eId() + stands.after(), 1, Integer::sum);
        }
        if (has(difference.shown(), "img") || has(difference.shown(), "figure")) {
          cases.add("a deleted provision with an image");
        }
      }
      if (has(occurrence().apply(each), "diff:rows")) {
        cases.add("folded rows of a changed table");
      }
    }
    if (anchors.values().stream().anyMatch(count -> count > 1)) {
      cases.add("deleted provisions at one occurrence");
    }
    return cases;
  }

  private static boolean has(Element element, String name) {
    return element.name().equals(name)
        || element.children().stream().anyMatch(child -> has(child, name));
  }

  private static void collectIds(Element element, Set<String> eIds) {
    var eId = element.name().equals("occurrence") ? element.attribute("eId") : null;
    if (eId != null) {
      eIds.add(eId);
    }
    element.children().forEach(child -> collectIds(child, eIds));
  }

  private static String write(Content content) {
    var out = new StringOutput();
    content.writeTo(out);
    return out.toString();
  }

  private static double median(long[] nanos) {
    var sorted = nanos.clone();
    Arrays.sort(sorted);
    return (sorted[9] + sorted[10]) / 2_000_000.0;
  }

  private static Element text(String path) {
    return Decoder.element(Encoder.encode(LegalTexts.sample(path)));
  }

  private static Set<String> images(Element text) {
    var files = new HashSet<String>();
    collectImages(text, files);
    return Set.copyOf(files);
  }

  private static void collectImages(Element element, Set<String> files) {
    var src = element.attribute("src");
    if (src != null) {
      files.add(src);
    }
    element.children().forEach(child -> collectImages(child, files));
  }

  /** A part of a view that the legal-text renderer writes, with either renderer. */
  private interface Part {
    String render(Renderer renderer);
  }

  /** What a view asks of the renderer: an element, from the earlier text's side or not. */
  private interface Renderer {
    Content element(Element element, boolean deleted);
  }

  /** A pair of versions compared, with the two renderers bound to them. */
  private record Compared(
      Element later,
      DifferencesView view,
      List<Shown> shown,
      Set<String> earlierImages,
      Set<String> laterImages,
      LegalHtml legalHtml,
      LegalRenderer legalRenderer) {

    static Compared of(String earlierPath, String laterPath) {
      var earlier = text(earlierPath);
      var later = text(laterPath);
      var differences = Differ.differences(earlier, later);
      var view =
          DifferencesView.of(
              new Comparison(
                  BEFORE,
                  AFTER,
                  differences.differences(),
                  differences.closing(),
                  differences.withoutPreamble()));
      var shown =
          view.passages().stream().filter(Shown.class::isInstance).map(Shown.class::cast).toList();
      return bound(later, view, shown, images(earlier), images(later));
    }

    /** Returns the pair with the two renderers bound to the images of its texts. */
    static Compared bound(
        Element later,
        DifferencesView view,
        List<Shown> shown,
        Set<String> earlierImages,
        Set<String> laterImages) {
      return new Compared(
          later,
          view,
          shown,
          earlierImages,
          laterImages,
          ComparisonRenderers.compose(BEFORE, earlierImages, AFTER, laterImages),
          ComparisonRenderers.jte(BEFORE, earlierImages, AFTER, laterImages));
    }

    /**
     * Returns this pair with the differences {@code shown}, and more images of the earlier text.
     */
    Compared with(List<Shown> shown, Set<String> moreEarlierImages) {
      var earlier = new HashSet<>(earlierImages);
      earlier.addAll(moreEarlierImages);
      return bound(later, view, shown, Set.copyOf(earlier), laterImages);
    }

    Renderer compose() {
      return (element, deleted) -> (deleted ? legalHtml.deleted() : legalHtml).element(element);
    }

    Renderer jte() {
      return (element, deleted) ->
          (deleted ? legalRenderer.deleted() : legalRenderer).element(element);
    }

    /**
     * Returns what the views other than the Whole text ask of the renderer: each difference folded,
     * as Differences, Synopsis, Sides, Place and Either write it, each lead, each neighbour of a
     * fold, and each row of a changed table, as the folded-rows fragment writes it.
     */
    List<Part> parts() {
      var parts = new ArrayList<Part>();
      for (var passage : view.passages()) {
        switch (passage) {
          case Shown each -> {
            var deleted = each.kind().equals("deleted");
            parts.add(renderer -> write(renderer.element(each.folded(PAGE), deleted)));
            for (var row : rows(each.difference())) {
              parts.add(renderer -> "<table>" + write(renderer.element(row, deleted)) + "</table>");
            }
          }
          case Lead lead ->
              parts.add(renderer -> write(renderer.element(lead.occurrence(), false)));
          case Fold fold -> {
            for (var sibling : fold.occurrences()) {
              var neighbour = find(later, sibling.eId());
              if (neighbour != null) {
                parts.add(renderer -> write(renderer.element(neighbour, false)));
              }
            }
          }
        }
      }
      return parts;
    }

    /** Returns the rows of the tables of {@code difference}: what a folded-rows fragment writes. */
    private static List<Element> rows(Difference difference) {
      var rows = new ArrayList<Element>();
      collectRows(difference.shown(), rows);
      return rows;
    }

    private static void collectRows(Element element, List<Element> rows) {
      if (element.name().equals("table")) {
        element.children().stream()
            .filter(child -> Set.of("tr", "rowGroup", "diff:rows").contains(child.name()))
            .forEach(rows::add);
      }
      element.children().forEach(child -> collectRows(child, rows));
    }

    private static @Nullable Element find(Element element, String eId) {
      if (element.name().equals("occurrence") && eId.equals(element.attribute("eId"))) {
        return element;
      }
      for (var child : element.children()) {
        var found = find(child, eId);
        if (found != null) {
          return found;
        }
      }
      return null;
    }
  }
}
