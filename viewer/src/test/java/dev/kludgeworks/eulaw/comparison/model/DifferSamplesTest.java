// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.comparison.model;

import static org.assertj.core.api.Assertions.assertThat;

import dev.kludgeworks.eulaw.comparison.ComparisonServices;
import dev.kludgeworks.eulaw.comparison.Difference;
import dev.kludgeworks.eulaw.comparison.Difference.Kind;
import dev.kludgeworks.eulaw.comparison.model.Occurrences.Occurrence;
import dev.kludgeworks.eulaw.content.AttributeName;
import dev.kludgeworks.eulaw.content.Element;
import dev.kludgeworks.eulaw.content.ElementName;
import dev.kludgeworks.eulaw.content.Elements;
import dev.kludgeworks.eulaw.content.Mark;
import dev.kludgeworks.eulaw.content.Written;
import dev.kludgeworks.eulaw.content.model.LegalTexts;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/**
 * Checks what {@link Differ} finds between the versions of the acts among the converter's samples
 * that have more than one.
 *
 * <ul>
 *   <li>Each comparison is pinned. It is written out whole, records by their components and maps by
 *       their keys in order, and pinned by its SHA-256. A change that only makes the comparison
 *       faster must keep every one.
 *   <li>Each difference shows what both texts say.
 * </ul>
 */
class DifferSamplesTest {
  private static final Differ DIFFER = ComparisonServices.get(Differ.class);
  private static final Wording WORDING = ComparisonServices.get(Wording.class);

  /** The pairs compared, earlier then later, by their paths below {@code expected/formex}. */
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

  /** The SHA-256 of each comparison of {@link #PAIRS} written out, in order. */
  private static final List<String> FOUND =
      List.of(
          "4d469a8e5659d5666e6debe175c9b169cc9239f67e4396e9ca9548aac2078ad8",
          "005e1eb50c7cf427e2a11261559d5462095e4cdb762cab93806e48e989ac8a63",
          "3cafd0003c1a67c03c779bfa2f5392dae34d11101f577dcbe1b64d6e00494ab9",
          "2a9edb3a64b90bf3d91c8a703dffeddd7324a93b7f56a61dfa28d6af83dbf254",
          "d88c6c74ed6e2f62ab354ccb652fc5a1f73799a2ef76a95d4fa4e6ccefcbb9be",
          "77038098035a9915a5e10bef653a013f4ead5de7bf7bdd7d04a49c9f062666a8",
          "d3880f08b7e5e9d158c1e94401a328210c0a05cce45bffccc36c30e767c8f03a",
          "ca6e4e1594667904cc7e9406b7ecfba3b309a71eb7580791f492ff3f6831c006",
          "b3d326b71612db42522121493d8e8907532f447d9a8f6146644eacb843c55b82",
          "2263f9c21db8bccdb4f8b22acf55d788e878a569ba74e830ea00e97555f5b70c",
          "75901ff0899bf4a641f7f6de2b46cdf7979ee1314ce0681a0d88b3eab1063b67",
          "878035456bbd058e1d2eb7e2730430dac453bee79dd3fe3ff0cd0daa7de8f6d5");

  @Test
  void findsWhatItFoundBefore() {
    var found = new ArrayList<String>();
    for (var pair : PAIRS) {
      var compared = Comparing.differences(DIFFER, text(pair.getFirst()), text(pair.get(1)));
      found.add(sha256(written(compared)));
    }
    assertThat(found).containsExactlyElementsOf(FOUND);
  }

  /**
   * Each difference shows both texts. Read without what it shows deleted, it says what the later
   * text says. Read without what it shows inserted, it says what the earlier text says. Thus no
   * word of either text is lost, and no word that only one text has shows unedited.
   *
   * <p>An occurrence is read by its own blocks. A difference that shows an occurrence whole is read
   * occurrence by occurrence, because a deleted occurrence shows beside an occurrence of the later
   * text, not always where it stood. The footnotes under an occurrence are not read.
   */
  @Test
  void showsWhatBothTextsSay() {
    var wrong = PAIRS.stream().flatMap(pair -> wrongIn(pair).stream()).toList();
    assertThat(wrong).isEmpty();
  }

  /** Returns where the differences of {@code pair} do not show what its texts say. */
  private static List<String> wrongIn(List<String> pair) {
    var wrong = new ArrayList<String>();
    var from = text(pair.getFirst());
    var to = text(pair.get(1));
    var before = Comparing.occurrences(from);
    var after = Comparing.occurrences(to);
    var pairs = ComparisonServices.get(PairsOfTwoTexts.class).pairing(before, after, Set.of());
    var was = new HashMap<String, Occurrence>();
    for (var occurrence : after.byEId().values()) {
      Optional.ofNullable(pairs.was(occurrence))
          .ifPresent(earlier -> was.put(occurrence.eId(), earlier));
    }
    for (var difference : Comparing.differences(DIFFER, from, to).differences()) {
      var later = new TreeMap<String, String>();
      var earlier = new TreeMap<String, String>();
      if (difference.kind() != Kind.DELETED) {
        said(after, difference, later);
      }
      if (difference.kind() == Kind.DELETED) {
        said(before, difference, earlier);
      } else if (difference.kind() == Kind.CHANGED) {
        saidBefore(before, was, difference, earlier);
      }
      if (!read(difference.shown(), Mark.DEL).equals(later)) {
        wrong.add(footnote(pair, difference, "later", read(difference.shown(), Mark.DEL), later));
      }
      if (!read(difference.shown(), Mark.INS).equals(earlier)) {
        wrong.add(
            footnote(pair, difference, "earlier", read(difference.shown(), Mark.INS), earlier));
      }
    }
    return wrong;
  }

  /** Returns where {@code difference}, read as one text, first says other than that text. */
  private static String footnote(
      List<String> pair,
      Difference difference,
      String text,
      Map<String, String> read,
      Map<String, String> said) {
    var occurrences = new TreeSet<>(read.keySet());
    occurrences.addAll(said.keySet());
    var occurrence =
        occurrences.stream()
            .filter(eId -> !read.getOrDefault(eId, "").equals(said.getOrDefault(eId, "")))
            .findFirst()
            .orElse("");
    return "%s -> %s, %s %s, read as the %s text, in %s: shows \"%s\" for \"%s\""
        .formatted(
            pair.getFirst(),
            pair.get(1),
            difference.kind(),
            difference.eId(),
            text,
            occurrence,
            read.getOrDefault(occurrence, ""),
            said.getOrDefault(occurrence, ""));
  }

  /**
   * Adds to {@code said} what each occurrence that {@code difference} shows says in {@code
   * occurrences}, by its eId: the occurrence of the difference, and the occurrences that it shows
   * in it.
   */
  private static void said(
      Occurrences occurrences, Difference difference, Map<String, String> said) {
    for (var eId : shown(difference)) {
      Optional.ofNullable(occurrences.get(eId)).ifPresent(occurrence -> put(said, eId, occurrence));
    }
  }

  /**
   * Adds to {@code said} what each occurrence that the changed {@code difference} shows said in the
   * earlier text, by the eId under which the difference shows it. An occurrence of both texts shows
   * under its later eId, and a deleted occurrence under its own.
   */
  private static void saidBefore(
      Occurrences before,
      Map<String, Occurrence> was,
      Difference difference,
      Map<String, String> said) {
    for (var eId : shown(difference)) {
      var paired = Optional.ofNullable(was.get(eId));
      paired
          .or(() -> deleted(difference.shown(), eId, before))
          .ifPresent(occurrence -> put(said, eId, occurrence));
    }
  }

  private static void put(Map<String, String> said, String eId, Occurrence occurrence) {
    var words = key(occurrence.blocks());
    if (!words.isEmpty()) {
      said.put(eId, words);
    }
  }

  /**
   * Returns the earlier occurrence {@code eId}, if {@code shown} shows every word of it deleted.
   */
  private static Optional<Occurrence> deleted(Element shown, String eId, Occurrences before) {
    var later = find(shown, eId).map(occurrence -> read(occurrence, Mark.DEL)).orElseGet(Map::of);
    return later.containsKey(eId) ? Optional.empty() : Optional.ofNullable(before.get(eId));
  }

  private static Optional<Element> find(Element element, String eId) {
    if (eId.equals(Occurrences.eId(element))) {
      return Optional.of(element);
    }
    return element.children().stream().flatMap(child -> find(child, eId).stream()).findFirst();
  }

  /** Returns the eIds of the occurrences that {@code difference} shows. A table is one block. */
  private static List<String> shown(Difference difference) {
    var eIds = new ArrayList<String>();
    eIds(difference.shown(), eIds);
    return eIds;
  }

  private static void eIds(Element element, List<String> eIds) {
    var eId = Occurrences.eId(element);
    if (eId != null) {
      eIds.add(eId);
    }
    if (!Occurrences.block(element)) {
      element.children().forEach(child -> eIds(child, eIds));
    }
  }

  /**
   * Returns what each occurrence in {@code shown} says in its own blocks, by its eId, read without
   * what is in the edit element {@code without}. An occurrence that then says nothing is left out.
   */
  private static Map<String, String> read(Element shown, Mark without) {
    var said = new TreeMap<String, StringBuilder>();
    read(shown, without, "", said);
    var read = new TreeMap<String, String>();
    said.forEach((eId, words) -> {
      if (!words.isEmpty()) {
        read.put(eId, words.toString());
      }
    });
    return read;
  }

  private static void read(
      Element element, Mark without, String occurrence, Map<String, StringBuilder> said) {
    var name = element.name();
    if (name == without
        || name == ElementName.FOOTNOTES
        || ComparisonServices.get(WordsOfAText.class).keptDeletion(element)) {
      return;
    }
    var eId = Occurrences.eId(element);
    var in = eId == null ? occurrence : eId;
    var words = said.computeIfAbsent(in, each -> new StringBuilder());
    if (Occurrences.block(element)) {
      words.append(WORDING.matched(without(element, without)));
      return;
    }
    // Wording reads a quote as its opening mark, what is in it, and its closing mark.
    var quote = name == ElementName.QUOTE;
    words.append(quote ? mark(element, AttributeName.START_QUOTE) : WORDING.matched(leaf(element)));
    element.children().forEach(child -> read(child, without, in, said));
    if (quote) {
      words.append(mark(element, AttributeName.END_QUOTE));
    }
  }

  private static String mark(Element quote, AttributeName attribute) {
    return WORDING.matched(
        Elements.element(
            "t",
            Map.of("v", Objects.requireNonNullElse(quote.attribute(attribute), "")),
            List.of(),
            ""));
  }

  /** Returns {@code element} without its children: only what it says itself. */
  private static Element leaf(Element element) {
    return new Element(element.name(), element.attributes(), List.of(), element.text());
  }

  /** Returns {@code element} without what is in the edit element {@code without}. */
  private static Element without(Element element, Mark without) {
    var children =
        element.children().stream()
            .filter(child -> child.name() != without)
            .map(child -> without(child, without))
            .toList();
    return new Element(element.name(), element.attributes(), children, element.text());
  }

  private static String key(List<Element> blocks) {
    var said = new StringBuilder();
    blocks.forEach(block -> said.append(WORDING.matched(block)));
    return said.toString();
  }

  private static Element text(String path) {
    return LegalTexts.stored(LegalTexts.sample(path));
  }

  /** {@code value} written out, the same on every run: a map by its keys, in order. */
  private static String written(Object value) {
    var out = new StringBuilder();
    write(value, out);
    return out.toString();
  }

  private static void write(Object value, StringBuilder out) {
    switch (value) {
      case null -> out.append("null");
      case Written text -> out.append(text.value());
      case Record record -> {
        out.append(record.getClass().getSimpleName()).append('(');
        for (var component : record.getClass().getRecordComponents()) {
          out.append(component.getName()).append('=');
          try {
            write(component.getAccessor().invoke(record), out);
          } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
          }
          out.append(';');
        }
        out.append(')');
      }
      case List<?> list -> {
        out.append('[');
        list.forEach(each -> {
          write(each, out);
          out.append(',');
        });
        out.append(']');
      }
      case Map<?, ?> map -> {
        out.append('{');
        var sorted = new TreeMap<String, Object>();
        map.forEach((key, each) -> sorted.put(String.valueOf(key), each));
        sorted.forEach((key, each) -> {
          out.append(key).append('=');
          write(each, out);
          out.append(',');
        });
        out.append('}');
      }
      default -> out.append(value);
    }
  }

  private static String sha256(String written) {
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256")
                  .digest(written.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }
}
