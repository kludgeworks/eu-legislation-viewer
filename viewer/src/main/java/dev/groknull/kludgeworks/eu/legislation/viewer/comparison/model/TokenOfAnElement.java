// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleForm;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import java.util.Set;
import java.util.regex.Pattern;
import org.jmolecules.ddd.annotation.ValueObject;
import org.springframework.core.annotation.Order;

/**
 * The rule point of which token an element of a block gives. The first rule that applies gives the
 * answer ({@link WordsOfAText}). If no rule applies, the walk of {@link Wording} reads the element
 * as it reads all other elements.
 */
@Kludgement(group = RuleGroup.WHAT_COUNTS_AS_A_DIFFERENCE, form = RuleForm.FIRST_OR_NONE)
interface TokenOfAnElement extends Rule<Element, TokenOfAnElement.Token> {

  /** What the walk reads of an element. */
  sealed interface Token {

    /**
     * The element is one token. The walk does not read what is in it.
     *
     * @param text the token
     */
    @ValueObject
    record Piece(String text) implements Token {}

    /** The element is not words. The walk keeps it as it is and does not read what is in it. */
    @ValueObject
    record NotWords() implements Token {}
  }

  /**
   * An image is one piece. The comparison reads it as one token, its file, not by anything in it.
   * Thus a changed inline image shows whole as deleted, then whole as inserted.
   */
  @Order(10)
  @Kludgement(name = "image-is-one-piece")
  final class ImageIsOnePiece implements TokenOfAnElement {
    @Override
    public boolean supports(Element element) {
      return element.name().equals("img");
    }

    /** Returns the one token that the image is: {@code [image <src>]}. */
    @Override
    public Token.Piece answer(Element image) {
      return new Token.Piece("[image " + image.attribute("src") + "]");
    }
  }

  /**
   * A formula is one piece. The comparison reads it whole, as one token, not symbol by symbol: the
   * elements of its MathML alone do not read. Thus a changed formula shows whole as deleted, then
   * whole as inserted.
   */
  @Order(20)
  @Kludgement(name = "formula-is-one-piece")
  final class FormulaIsOnePiece implements TokenOfAnElement {
    private static final Pattern SPACE = Pattern.compile("[\\s\\u00A0]+");

    @Override
    public boolean supports(Element element) {
      return element.name().equals("math");
    }

    /** Returns the one token that the formula is: the text of its MathML elements, joined. */
    @Override
    public Token.Piece answer(Element math) {
      var out = new StringBuilder();
      text(math, out);
      return new Token.Piece(SPACE.matcher(out).replaceAll(" ").strip());
    }

    private static void text(Element element, StringBuilder out) {
      out.append(element.text());
      element.children().forEach(child -> text(child, out));
    }
  }

  /**
   * A kept deletion is not words of the law: the words that an act deleted, which a consolidated
   * text keeps with the mark of a deletion.
   */
  @Order(30)
  @Kludgement(name = "kept-deletion-is-not-words")
  final class KeptDeletionIsNotWords implements TokenOfAnElement {
    private static final Set<String> KEPT_DELETIONS = Set.of("deleted");

    @Override
    public boolean supports(Element element) {
      return KEPT_DELETIONS.contains(element.name());
    }

    @Override
    public Token.NotWords answer(Element element) {
      return new Token.NotWords();
    }
  }
}
