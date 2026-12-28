// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.content;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.TheTagsOfAText;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import net.sf.saxon.s9api.SaxonApiException;
import net.sf.saxon.s9api.XPathSelector;
import net.sf.saxon.s9api.XdmAtomicValue;
import net.sf.saxon.s9api.XdmItem;
import net.sf.saxon.s9api.XdmNode;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** Checks how {@link Tagging} reads the tags of the converter's samples. */
class TaggingTest {
  private static final TheTagsOfAText TAGGING = ContentServices.get(TheTagsOfAText.class);

  /**
   * Each tag of a sample is in the part of the text that it is on, and in no other. An XPath over
   * the sample tells the part of each tag.
   */
  @ParameterizedTest
  @MethodSource("samples")
  void eachTagIsInOnePartOfTheText(String sample) throws SaxonApiException {
    var text = LegalTexts.sample(sample);

    var expected = new Parts();
    for (var item : select("//*[@amendingAct]", text)) {
      expected.add((XdmNode) item);
    }
    for (var item :
        select(
            "//*:deleted[.//*:occurrence[@eId]][not(ancestor::*:deleted[.//*:occurrence[@eId]])]",
            text)) {
      expected.keptDeletion((XdmNode) item);
    }

    var tagging = TAGGING.of(LegalTexts.element(text));
    assertThat(sets(tagging.occurrences()))
        .containsExactlyInAnyOrderEntriesOf(expected.occurrences);
    assertThat(sets(tagging.deletedOccurrences()))
        .containsExactlyInAnyOrderEntriesOf(expected.deletedOccurrences);
    assertThat(Set.copyOf(tagging.title())).hasSameElementsAs(expected.title);
    assertThat(Set.copyOf(tagging.elsewhere())).hasSameElementsAs(expected.elsewhere);
  }

  static Stream<String> samples() {
    return LegalTexts.samples();
  }

  /** The tags of a sample, by part, as an XPath over the sample tells them. */
  private static final class Parts {
    final Map<String, Set<Tag>> occurrences = new HashMap<>();
    final Map<String, Set<Tag>> deletedOccurrences = new HashMap<>();
    final Set<Tag> title = new HashSet<>();
    final Set<Tag> elsewhere = new HashSet<>();

    void add(XdmNode element) throws SaxonApiException {
      var parent = element.getParent();
      var deletion = one("(ancestor::*:deleted[.//*:occurrence[@eId]])[1]", element);
      if (deletion != null) {
        if (!(name(element).equals("tag") && deletion.equals(parent))) {
          elsewhere.add(tag(element, onAnOccurrence(element) ? Tag.On.WHOLE : Tag.On.PART));
        }
        return;
      }
      var occurrence = one("(ancestor::*:occurrence[@eId])[last()]", element);
      if (occurrence != null) {
        occurrences
            .computeIfAbsent(occurrence.attribute("eId"), _ -> new HashSet<>())
            .add(tag(element, on(element)));
      } else if (one("ancestor::*:preface", element) != null) {
        title.add(tag(element, on(element)));
      } else {
        elsewhere.add(tag(element, on(element)));
      }
    }

    /**
     * Adds the tags of a kept deletion that holds occurrences, and is in no other such deletion.
     */
    void keptDeletion(XdmNode deletion) throws SaxonApiException {
      var tags = new HashSet<Tag>();
      for (var item : select("*:tag[@amendingAct]", deletion)) {
        tags.add(tag((XdmNode) item, Tag.On.WHOLE));
      }
      var depth = depth(deletion);
      for (var item : select(".//*:occurrence[@eId]", deletion)) {
        var occurrence = (XdmNode) item;
        if (depth(occurrence) == depth) {
          deletedOccurrences.putIfAbsent(occurrence.attribute("eId"), Set.copyOf(tags));
        }
      }
    }

    /** Returns how many occurrences with an eId hold {@code node}. */
    private static int depth(XdmNode node) throws SaxonApiException {
      var selector = compile("count(ancestor::*:occurrence[@eId])");
      selector.setContextItem(node);
      return ((XdmAtomicValue) selector.evaluateSingle()).getDecimalValue().intValue();
    }

    /**
     * Returns the part of its occurrence that {@code element} is on. It is in a table of the
     * occurrence if it, or a part around it, is a tag, a group of rows or a row of a table, with no
     * occurrence between that part and {@code element}.
     */
    private static Tag.On on(XdmNode element) throws SaxonApiException {
      if (onAnOccurrence(element)) {
        return Tag.On.WHOLE;
      }
      var depth = depth(element);
      for (var item :
          select(
              "ancestor-or-self::*[self::*:tag or self::*:rowGroup or self::*:tr][parent::*:table]",
              element)) {
        if (depth((XdmNode) item) == depth) {
          return Tag.On.TABLE;
        }
      }
      return Tag.On.PART;
    }

    private static boolean onAnOccurrence(XdmNode element) {
      var parent = element.getParent();
      return name(element).equals("tag")
          && name(parent).equals("occurrence")
          && parent.attribute("eId") != null;
    }
  }

  private static Tag tag(XdmNode element, Tag.On on) {
    return new Tag(
        element.attribute("amendingAct"), Modification.of(element.attribute("modification")), on);
  }

  private static String name(XdmNode element) {
    return element.getNodeName().getLocalName();
  }

  private static Map<String, Set<Tag>> sets(Map<String, List<Tag>> tags) {
    var sets = new HashMap<String, Set<Tag>>();
    tags.forEach((eId, each) -> sets.put(eId, Set.copyOf(each)));
    return sets;
  }

  private static List<XdmItem> select(String path, XdmNode context) throws SaxonApiException {
    var selector = compile(path);
    selector.setContextItem(context);
    return selector.stream().toList();
  }

  private static @Nullable XdmNode one(String path, XdmNode context) throws SaxonApiException {
    var selector = compile(path);
    selector.setContextItem(context);
    return (XdmNode) selector.evaluateSingle();
  }

  private static XPathSelector compile(String path) throws SaxonApiException {
    return LegalTexts.SAXON.newXPathCompiler().compile(path).load();
  }
}
