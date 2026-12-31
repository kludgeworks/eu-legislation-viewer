// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.comparison.model;

import dev.kludgeworks.eulaw.comparison.ComparisonServices;
import dev.kludgeworks.eulaw.comparison.Difference;
import dev.kludgeworks.eulaw.content.AttributeName;
import dev.kludgeworks.eulaw.content.Element;
import dev.kludgeworks.eulaw.content.ElementName;
import dev.kludgeworks.eulaw.content.Elements;
import dev.kludgeworks.eulaw.content.Mark;
import dev.kludgeworks.eulaw.content.model.LegalTexts;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * The texts that the tests of the comparison's stages use: built by hand, or the converter's
 * samples as the content module reads them back. It also writes out an element with its edits as it
 * reads: inserted words show as [+so] and deleted words as [-so].
 */
final class BuiltTexts {
  private static final String RENUMBERED = "renumbered";

  /** The consolidations of 2015/1998 of 1 January, 22 March and 1 October 2026. */
  static final Element JANUARY = text("02015R1998-20260101");

  static final Element MARCH = text("02015R1998-20260322");
  static final Element OCTOBER = text("02015R1998-20261001");

  private BuiltTexts() {}

  /**
   * A point {@code eId} with the words {@code words} and the occurrences {@code occurrences}. The
   * act {@code act} replaced it.
   */
  static Element point(String eId, String words, String act, Element... occurrences) {
    var children = new ArrayList<Element>();
    children.add(
        Elements.element(
            "tag", Map.of("amendingAct", act, "modification", "replaced"), List.of(), ""));
    children.add(block("p", words));
    children.addAll(List.of(occurrences));
    return Elements.element("occurrence", Map.of("eId", eId, "kind", "point"), children, "");
  }

  /**
   * A point {@code eId} with the number {@code num}, the words {@code words}, amending act {@code
   * act}, modification {@code modification}, and child occurrences {@code occurrences}.
   */
  static Element pointWithNum(
      String eId,
      String num,
      String words,
      String act,
      String modification,
      Element... occurrences) {
    return pointWithNum(eId, num, words, act, "", modification, occurrences);
  }

  /**
   * A point {@code eId} with the number {@code num}, the words {@code words}, amending act {@code
   * act}, tag id {@code tagId}, modification {@code modification}, and child occurrences {@code
   * occurrences}.
   */
  static Element pointWithNum(
      String eId,
      String num,
      String words,
      String act,
      String tagId,
      String modification,
      Element... occurrences) {
    var children = new ArrayList<Element>();
    if (!act.isEmpty() && !modification.isEmpty() && !RENUMBERED.equals(modification)) {
      var attrs = new HashMap<String, String>();
      attrs.put("amendingAct", act);
      attrs.put("modification", modification);
      if (!tagId.isEmpty()) {
        attrs.put("tagId", tagId);
      }
      children.add(Elements.element("tag", attrs, List.of(), ""));
    }
    Element numBlock;
    if (RENUMBERED.equals(modification)) {
      var attrs = new HashMap<String, String>();
      attrs.put("modification", RENUMBERED);
      attrs.put("amendingAct", act);
      if (!tagId.isEmpty()) {
        attrs.put("tagId", tagId);
      }
      var changed =
          Elements.element(
              "changed",
              attrs,
              List.of(Elements.element("t", Map.of("v", num), List.of(), "")),
              "");
      numBlock = Elements.element("num", Map.of(), List.of(changed), "");
    } else {
      numBlock = block("num", num);
    }
    children.add(numBlock);
    children.add(block("p", words));
    children.addAll(List.of(occurrences));
    return Elements.element("occurrence", Map.of("eId", eId, "kind", "point"), children, "");
  }

  /** An article with replaced tag and renumbered num. */
  static Element articleWithReplacedAndRenumbered(
      String eId,
      String num,
      String words,
      String replacedAct,
      String renumberedAct,
      Element... occurrences) {
    var children = new ArrayList<Element>();
    if (!replacedAct.isEmpty()) {
      children.add(
          Elements.element(
              "tag",
              Map.of("amendingAct", replacedAct, "modification", "replaced"),
              List.of(),
              ""));
    }
    Element numBlock;
    if (renumberedAct.isEmpty()) {
      numBlock = block("num", num);
    } else {
      var changed =
          Elements.element(
              "changed",
              Map.of("modification", RENUMBERED, "amendingAct", renumberedAct),
              List.of(Elements.element("t", Map.of("v", num), List.of(), "")),
              "");
      numBlock = Elements.element("num", Map.of(), List.of(changed), "");
    }
    children.add(numBlock);
    if (!words.isEmpty()) {
      children.add(block("p", words));
    }
    children.addAll(List.of(occurrences));
    return Elements.element("occurrence", Map.of("eId", eId, "kind", "article"), children, "");
  }

  /** A paragraph {@code eId} with number {@code num} and words {@code words}. */
  static Element paragraph(String eId, String num, String words, Element... occurrences) {
    var children = new ArrayList<Element>();
    children.add(block("num", num));
    if (!words.isEmpty()) {
      children.add(block("p", words));
    }
    children.addAll(List.of(occurrences));
    return Elements.element("occurrence", Map.of("eId", eId, "kind", "paragraph"), children, "");
  }

  static Element block(String name, String words) {
    return Elements.element(
        name, Map.of(), List.of(Elements.element("t", Map.of("v", words), List.of(), "")), "");
  }

  static Element text(Element... occurrences) {
    return Elements.element("body", Map.of(), List.of(occurrences), "");
  }

  static Element text(String celex) {
    return text("06.02.1", celex);
  }

  /** Returns the sample text {@code celex} of the Formex version {@code version}. */
  static Element text(String version, String celex) {
    return LegalTexts.stored(LegalTexts.sample(version + "/" + celex + ".xml"));
  }

  /** Articles 5 and 6. Article 5(1) has a point (a). */
  static Element articlesWithPoint() {
    return text(
        articleWithReplacedAndRenumbered(
            "art_5",
            "Article 5",
            "General rules and framework on transport safety across the Union.",
            "ActA",
            "",
            paragraph(
                "art_5/par_1",
                "1.",
                "Scope.",
                pointWithNum(
                    "art_5/par_1/pnt_a",
                    "(a)",
                    "Deleted point on inspection requirements.",
                    "ActA",
                    "replaced"))),
        articleWithReplacedAndRenumbered(
            "art_6",
            "Article 6",
            "Special security standards and oversight for international ports.",
            "ActA",
            "",
            paragraph("art_6/par_1", "1.", "Security provisions.")));
  }

  /**
   * The articles of {@link #articlesWithPoint}, as Articles 6 and 7. ActX replaced the first,
   * without the point (a), and {@code renumberedBy} renumbered it.
   */
  static Element articlesRenumbered(String renumberedBy) {
    return text(
        articleWithReplacedAndRenumbered(
            "art_6",
            "Article 6",
            "General rules and framework on transport safety across the Union.",
            "ActX",
            renumberedBy,
            paragraph("art_6/par_1", "1.", "Scope.")),
        articleWithReplacedAndRenumbered(
            "art_7",
            "Article 7",
            "Special security standards and oversight for international ports.",
            "WrongAct",
            "ActX",
            paragraph("art_7/par_1", "1.", "Security provisions.")));
  }

  static Element footnote(String eId, String words) {
    return Elements.element(
        "footnote",
        Map.of("eId", eId, "marker", eId.substring(eId.indexOf('_') + 1), "kind", "footnote"),
        List.of(block("p", words)),
        "");
  }

  static Element occurrence(String eId, Element... blocks) {
    return Elements.element(
        "occurrence", Map.of("eId", eId, "kind", "article"), List.of(blocks), "");
  }

  static Element table(Element... rows) {
    return Elements.element("table", Map.of(), List.of(rows), "");
  }

  static Element row(String... cells) {
    var tds = new ArrayList<Element>();
    for (var cell : cells) {
      tds.add(Elements.element("td", Map.of(), List.of(block("p", cell)), ""));
    }
    return Elements.element("tr", Map.of(), tds, "");
  }

  static Difference find(List<Difference> differences, String eId) {
    return differences.stream().filter(d -> d.eId().equals(eId)).findFirst().orElseThrow();
  }

  /** The compared occurrence {@code eId}, of only the earlier text if {@code earlier}. */
  static ComparedOccurrence find(List<ComparedOccurrence> compared, String eId, boolean earlier) {
    return compared.stream()
        .filter(each -> each.occurrence().eId().equals(eId) && each.earlier() == earlier)
        .findFirst()
        .orElseThrow();
  }

  /** What {@code element} says, with its edits written out as [+inserted] and [-deleted]. */
  static String said(Element element) {
    var out = new StringBuilder();
    say(element, out);
    return out.toString();
  }

  private static void say(Element element, StringBuilder out) {
    switch (element.name()) {
      case ElementName.T -> out.append(element.attribute(AttributeName.V));
      case Mark.INS -> {
        out.append("[+");
        element.children().forEach(child -> say(child, out));
        out.append(']');
      }
      case Mark.DEL -> {
        out.append("[-");
        element.children().forEach(child -> say(child, out));
        out.append(']');
      }
      default -> element.children().forEach(child -> say(child, out));
    }
  }

  static List<Element> descendants(Element element) {
    return element.children().stream()
        .flatMap(child -> Stream.concat(Stream.of(child), descendants(child).stream()))
        .toList();
  }

  /** The occurrences of {@code earlier} and {@code later}, compared, each with those in it. */
  static List<ComparedOccurrence> compared(Element earlier, Element later) {
    return compared(comparer(earlier, later));
  }

  /** The occurrences that {@code comparer} compares, each with those in it. */
  static List<ComparedOccurrence> compared(Comparer comparer) {
    var all = new ArrayList<ComparedOccurrence>();
    add(comparer.occurrences(null, null), all);
    return all;
  }

  /** The comparer of {@code earlier} and {@code later}, with the services of the rule books. */
  static Comparer comparer(Element earlier, Element later) {
    var before = Comparing.occurrences(earlier);
    var after = Comparing.occurrences(later);
    return new Comparer(
        ComparisonServices.get(EditsOfAnOccurrence.class),
        ComparisonServices.get(Edits.class),
        ComparisonServices.get(TagsOfAnOccurrence.class),
        ComparisonServices.get(Wording.class),
        before,
        after,
        ComparisonServices.get(PairsOfTwoTexts.class).pairing(before, after, Set.of()));
  }

  private static void add(List<ComparedOccurrence> occurrences, List<ComparedOccurrence> all) {
    for (var each : occurrences) {
      all.add(each);
      add(each.occurrences(), all);
    }
  }
}
