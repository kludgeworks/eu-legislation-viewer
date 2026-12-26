// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * The rules of which token an element of a block gives. {@link WordsOfAText} asks them in order,
 * and the first rule that applies gives the answer. If no rule applies, the walk of {@link Wording}
 * reads the element as it reads all other elements.
 */
final class TokenOfAnElement {

  private TokenOfAnElement() {}

  /** What the walk reads of an element. */
  sealed interface Token {

    /**
     * The element is one token. The walk does not read what is in it.
     *
     * @param text the token
     */
    @ValueObject
    record Piece(String text) implements Token {

      /**
       * Returns the one token that an image is: {@code [image <src>]}. {@link WordsOfAText#image}
       * also reads a figure with a file as this token.
       */
      static Piece image(@Nullable String src) {
        return new Piece("[image " + src + "]");
      }
    }

    /** The element is not words. The walk keeps it as it is and does not read what is in it. */
    @ValueObject
    record NotWords() implements Token {}
  }

  /**
   * An image is one piece. The comparison reads it as one token, its file, not by anything in it.
   * Thus a changed inline image shows whole as deleted, then whole as inserted.
   *
   * @param element an element of a block
   */
  record ImageIsOnePiece(Element element) implements Rule<Optional<Token.Piece>> {

    @Override
    public Optional<Token.Piece> answer() {
      return element.name().equals("img")
          ? Optional.of(Token.Piece.image(element.attribute("src")))
          : Optional.empty();
    }
  }

  /**
   * A formula is one piece. The comparison reads it whole, as one token, not symbol by symbol: the
   * elements of its MathML alone do not read. Thus a changed formula shows whole as deleted, then
   * whole as inserted.
   *
   * @param element an element of a block
   */
  record FormulaIsOnePiece(Element element) implements Rule<Optional<Token.Piece>> {
    private static final Pattern SPACE = Pattern.compile("[\\s\\u00A0]+");

    /** Returns the one token that the formula is: the text of its MathML elements, joined. */
    @Override
    public Optional<Token.Piece> answer() {
      if (!element.name().equals("math")) {
        return Optional.empty();
      }
      var out = new StringBuilder();
      text(element, out);
      return Optional.of(new Token.Piece(SPACE.matcher(out).replaceAll(" ").strip()));
    }

    private static void text(Element element, StringBuilder out) {
      out.append(element.text());
      element.children().forEach(child -> text(child, out));
    }
  }

  /**
   * A kept deletion is not words of the law: the words that an act deleted, which a consolidated
   * text keeps with the mark of a deletion.
   *
   * @param element an element of a block
   */
  record KeptDeletionIsNotWords(Element element) implements Rule<Optional<Token.NotWords>> {
    private static final Set<String> KEPT_DELETIONS = Set.of("deleted");

    @Override
    public Optional<Token.NotWords> answer() {
      return KEPT_DELETIONS.contains(element.name())
          ? Optional.of(new Token.NotWords())
          : Optional.empty();
    }
  }
}
