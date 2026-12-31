// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.comparison.model;

import static dev.kludgeworks.eulaw.content.AttributeNames.END_QUOTE;
import static dev.kludgeworks.eulaw.content.AttributeNames.START_QUOTE;
import static dev.kludgeworks.eulaw.content.AttributeNames.V;
import static dev.kludgeworks.eulaw.content.ElementNames.EOL;
import static dev.kludgeworks.eulaw.content.ElementNames.FIGURE;
import static dev.kludgeworks.eulaw.content.ElementNames.IMG;
import static dev.kludgeworks.eulaw.content.ElementNames.NUMBER;
import static dev.kludgeworks.eulaw.content.ElementNames.P;
import static dev.kludgeworks.eulaw.content.ElementNames.QUOTE;
import static dev.kludgeworks.eulaw.content.ElementNames.T;
import static dev.kludgeworks.eulaw.content.ElementNames.TD;

import dev.kludgeworks.eulaw.comparison.model.TokenOfAnElement.Token;
import dev.kludgeworks.eulaw.comparison.model.WhatCountsAsADifference.FormOfApostrophesAndQuotes;
import dev.kludgeworks.eulaw.comparison.model.WhatCountsAsADifference.Read;
import dev.kludgeworks.eulaw.content.Element;
import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * What a block of a legal text says, as a comparison reads it.
 *
 * <p>The comparison reads a block as tokens, in this order:
 *
 * <ul>
 *   <li>the words, spaces and punctuation of a {@code t}, from {@link #words}
 *   <li>a whole {@code number}
 *   <li>an {@code eol}, which is a space
 *   <li>an image
 *   <li>the quotation marks of a quote
 *   <li>a whole formula
 * </ul>
 *
 * <p>The comparison leaves out a kept deletion: the words that an act deleted, which a
 * consolidation keeps marked as deleted. They are not words of the law. The tags of the amending
 * acts and the references to footnotes hold no words: their act and their marker are attributes.
 * The text of a change, {@code changed}, which a tag names, stays.
 *
 * <p>A walk visits the tokens of a block in this order, and a {@link Sink} rebuilds the block from
 * them. {@link #joined} joins the tokens. {@link Edits} compares the tokens of two blocks. {@link
 * Runs} writes the edits of a block with a walk.
 */
@Service
public final class Wording {
  private static final Pattern SPACE = Pattern.compile("[\\s\\u00A0]+");

  /** The elements whose words are apart from the words next to them: a cell and a paragraph. */
  private static final Set<String> APART = Set.of(TD, P);

  private final WordsOfAText words;

  /** Makes the reader of blocks. */
  Wording(WordsOfAText words) {
    this.words = words;
  }

  /**
   * Returns what {@code block} says: its tokens, joined. Each run of spacing, a non-breaking space
   * too, becomes one space. An image, a cell and a paragraph have a space before and after them.
   * For example, "The following means … shall be applied:".
   */
  public String joined(Element block) {
    var out = new StringBuilder();
    walk(block, new Join(this, out));
    return SPACE.matcher(out).replaceAll(" ").strip();
  }

  /** Returns how often each word occurs in what {@code block} says ({@link #joined}). */
  Map<String, Integer> counted(Element block) {
    return words.counted(joined(block));
  }

  /**
   * Returns what a comparison matches {@code block} on: its wording as the rules
   * form-of-apostrophes-and-quotes and spaces-are-no-change read a block. Two blocks with the same
   * key do not differ.
   */
  String matched(Element block) {
    return words.read(new Read.Block(joined(block)));
  }

  /** Returns what a comparison matches each of {@code blocks} on: {@link #matched} of each. */
  List<String> keys(List<Element> blocks) {
    return blocks.stream().map(this::matched).toList();
  }

  /**
   * Returns the words, spaces and punctuation of a wording, in order. Unicode segments them, with
   * the word {@link BreakIterator} of the JDK. A comparison of two wordings aligns these.
   *
   * <p>The breaks are those of the plain wording ({@link FormOfApostrophesAndQuotes#plain}). The
   * JDK breaks "institution’s" at its apostrophe, but not "institution's". Thus both forms give the
   * same words.
   */
  public static List<String> words(String wording) {
    var words = new ArrayList<String>();
    var breaks = BreakIterator.getWordInstance(Locale.ROOT);
    // The plain wording has the same length, so its breaks are at the same places.
    breaks.setText(FormOfApostrophesAndQuotes.plain(wording));
    for (int start = breaks.first(), end = breaks.next();
        end != BreakIterator.DONE;
        start = end, end = breaks.next()) {
      words.add(wording.substring(start, end));
    }
    return words;
  }

  /** Returns the tokens of {@code element}, in order. */
  List<String> tokens(Element element) {
    var tokens = new ArrayList<String>();
    collect(element, tokens, new ArrayList<>());
    return tokens;
  }

  /**
   * Lists the tokens of {@code element} in {@code tokens}, in order, and the element of each token
   * in {@code pieces}. The element of a token is what shows of it if it is deleted: a {@code t}
   * with the word, or the element of the token, for example a formula.
   */
  void collect(Element element, List<String> tokens, List<Element> pieces) {
    walk(element, new Collect(this, tokens, pieces));
  }

  /**
   * Returns what {@code tokens} say, as the comparison compares them: each token as the reading
   * rules read a token.
   */
  List<String> said(List<String> tokens) {
    return tokens.stream().map(token -> words.read(new Read.Token(token))).toList();
  }

  /**
   * Returns {@code element} as {@code sink} rebuilds it. The walk visits its tokens in order. The
   * result is what goes in the place of the element: one element, several elements or none. For
   * example, a {@code t} that is split at its edits gives several elements.
   */
  List<Element> walk(Element element, Sink sink) {
    var v = element.attributes().getOrDefault(V, "");
    return switch (element.name()) {
      case T -> sink.words(element, words(v));
      case NUMBER -> sink.token(element, v, true);
      case EOL -> sink.token(element, " ", false);
      case FIGURE -> sink.figure(element);
      default ->
          switch (words.token(element)) {
            case Token.Piece(var text) -> sink.token(element, text, true);
            case Token.NotWords _ -> List.of(element);
            case null -> inside(element, sink);
          };
    };
  }

  /** Returns {@code element}, which gives no token of its own rule, as {@code sink} rebuilds it. */
  private List<Element> inside(Element element, Sink sink) {
    if (QUOTE.equals(element.name())) {
      return quote(element, sink);
    }
    var apart = APART.contains(element.name());
    if (apart) {
      sink.apart();
    }
    var children = new ArrayList<Element>();
    for (var child : element.children()) {
      children.addAll(walk(child, sink));
    }
    if (apart) {
      sink.apart();
    }
    return List.of(Differ.copy(element, children));
  }

  /**
   * Returns the quote {@code element} as {@code sink} rebuilds it. Its quotation marks are tokens,
   * and legal-text has them as attributes. A quotation mark that is edited becomes text in the
   * quote, in its edit element, and the attribute is emptied. Thus it shows where it stands, edited
   * as any other text is.
   */
  private List<Element> quote(Element element, Sink sink) {
    var attributes = new HashMap<>(element.attributes());
    var opening = sink.quotationMark(attributes.getOrDefault(START_QUOTE, ""));
    var children = new ArrayList<Element>();
    if (opening.edited() != null) {
      children.add(opening.edited());
      attributes.put(START_QUOTE, "");
    }
    for (var child : element.children()) {
      children.addAll(walk(child, sink));
    }
    var closing = sink.quotationMark(attributes.getOrDefault(END_QUOTE, ""));
    children.addAll(closing.before());
    if (closing.edited() != null) {
      children.add(closing.edited());
      attributes.put(END_QUOTE, "");
    }
    // What was deleted before the opening quotation mark goes before the quote.
    var out = new ArrayList<>(opening.before());
    out.add(new Element(element.name(), attributes, children, element.text()));
    return out;
  }

  /** What a walk does at each token. */
  interface Sink {
    /** Visits a {@code t} and its words. Returns what goes in its place. */
    List<Element> words(Element t, List<String> words);

    /**
     * Visits an element that is one token, which says {@code said}. Returns what goes in its place.
     */
    List<Element> token(Element element, String said, boolean editable);

    /** Visits a figure with its optional image file reference and child caption or description. */
    List<Element> figure(Element element);

    /** Visits a quotation mark of a quote, which has no element of its own. */
    QuotationMark quotationMark(String mark);

    /** Visits the start or the end of an element whose words are apart from the words around it. */
    default void apart() {
      // Only a sink that keeps words apart has something to do here.
    }
  }

  /**
   * What a walk makes of a quotation mark of a quote.
   *
   * @param before what goes before the quotation mark, for example the words deleted there
   * @param edited the quotation mark as edited text. Null if it is without edits: it then stays as
   *     it is.
   */
  @ValueObject
  record QuotationMark(List<Element> before, @Nullable Element edited) {
    QuotationMark {
      before = List.copyOf(before);
    }

    static final QuotationMark NONE = new QuotationMark(List.of(), null);
  }

  /**
   * A walk that only lists the tokens. It changes nothing.
   *
   * @param tokens the tokens, in order
   * @param pieces the element of each token, in order. It is what shows of the token if the token
   *     is deleted: a {@code t} with the word, or the element of the token, for example a formula.
   */
  private record Collect(Wording wording, List<String> tokens, List<Element> pieces)
      implements Sink {
    @Override
    public List<Element> words(Element t, List<String> words) {
      for (var word : words) {
        tokens.add(word);
        pieces.add(Runs.text(t, word));
      }
      return List.of(t);
    }

    @Override
    public List<Element> token(Element element, String said, boolean editable) {
      tokens.add(said);
      pieces.add(element);
      return List.of(element);
    }

    @Override
    public List<Element> figure(Element element) {
      tokens.add(wording.joined(element));
      pieces.add(element);
      return List.of(element);
    }

    @Override
    public QuotationMark quotationMark(String mark) {
      if (!mark.isEmpty()) {
        tokens.add(mark);
        pieces.add(Runs.text(null, mark));
      }
      return QuotationMark.NONE;
    }
  }

  /** A walk of {@code wording} that joins the tokens into {@code out}. It changes nothing. */
  private record Join(Wording wording, StringBuilder out) implements Sink {
    @Override
    public List<Element> words(Element t, List<String> words) {
      words.forEach(out::append);
      return List.of(t);
    }

    @Override
    public List<Element> token(Element element, String said, boolean editable) {
      if (IMG.equals(element.name())) {
        out.append(' ').append(said).append(' ');
      } else {
        out.append(said);
      }
      return List.of(element);
    }

    @Override
    public List<Element> figure(Element element) {
      if (WhatCountsAsADifference.figureHasFile(element)) {
        out.append(' ').append(wording.words.image(element)).append(' ');
      }
      for (var child : element.children()) {
        if (!out.isEmpty()) {
          out.append(' ');
        }
        wording.walk(child, this);
      }
      return List.of(element);
    }

    @Override
    public QuotationMark quotationMark(String mark) {
      out.append(mark);
      return QuotationMark.NONE;
    }

    @Override
    public void apart() {
      out.append(' ');
    }
  }
}
