// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import com.github.difflib.DiffUtils;
import com.github.difflib.algorithm.myers.MyersDiffWithLinearSpace;
import com.github.difflib.patch.AbstractDelta;
import com.github.difflib.text.DiffRowGenerator;
import com.github.difflib.text.deltamerge.InlineDeltaMergeInfo;
import dev.groknull.kludgeworks.eu.legislation.rules.Kludgement;
import dev.groknull.kludgeworks.eu.legislation.rules.Rule;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleForm;
import dev.groknull.kludgeworks.eu.legislation.rules.RuleGroup;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparison.Side;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.CellChange;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.DifferenceBuilder;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Occurrences.Occurrence;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import org.jmolecules.ddd.annotation.ValueObject;
import org.springframework.core.annotation.Order;

/**
 * The feature "What counts as a difference, and how its edits show": its rules about what the
 * comparison reads. The rules that read a block or a token are the rule point {@link ReadingRule}.
 * {@link WordsOfAText} asks them, the rules of {@link TokenOfAnElement} and the rules here about
 * words and numbers. {@link EditsOfAnOccurrence} asks the rules of {@link
 * OneDifferenceForEachOccurrence} and {@link WhatTheEditsShow}, and the rules here about what a
 * difference is and how it shows. A rule reads facts and gives one new fact. It does not call
 * another rule.
 */
final class WhatCountsAsADifference {
  private static final Pattern SPACE = Pattern.compile("[\\s\\u00A0]+");

  /**
   * A form blank: an ellipsis that stands alone as a word, where a form leaves room to fill in. For
   * example, "Make (trade name of manufacturer): …" and "Mass in running order: … kg". The
   * Publications Office chooses whether a consolidation prints it. An ellipsis joined to a word, as
   * in "Annex…", is not a blank.
   */
  private static final Pattern BLANK = Pattern.compile("(?<![\\p{L}\\p{N}])…(?![\\p{L}\\p{N}])");

  private WhatCountsAsADifference() {}

  /** What the comparison reads: the wording of a block, one token of it, or a change of tokens. */
  sealed interface Read {

    /** Returns the text. */
    String text();

    /** Returns a reading of the same type, with {@code text}. */
    default Read with(String text) {
      return switch (this) {
        case Block _ -> new Block(text);
        case Token _ -> new Token(text);
        case Change _ -> new Change(text);
      };
    }

    /**
     * What a block says, whole. Two blocks with the same reading do not differ.
     *
     * @param text its wording
     */
    @ValueObject
    record Block(String text) implements Read {}

    /**
     * One token of a block: a word, a run of spaces, a punctuation mark. Two tokens with the same
     * reading have no edit.
     *
     * @param text the token
     */
    @ValueObject
    record Token(String text) implements Read {}

    /**
     * The tokens of one side of a change in a changed occurrence, joined. A change whose two sides
     * both read as empty is no edit.
     *
     * @param text the tokens
     */
    @ValueObject
    record Change(String text) implements Read {}
  }

  /**
   * The rule point of how the comparison reads a block or a token. Each rule reads what the rule
   * before it gives ({@link WordsOfAText}). The order is important for a block: an ellipsis is a
   * form blank only while the spaces around it are there.
   */
  @Kludgement(group = RuleGroup.WHAT_COUNTS_AS_A_DIFFERENCE, form = RuleForm.IN_TURN)
  interface ReadingRule extends Rule<Read, String> {}

  @ValueObject
  record WordsOfBlock(String kind, String words) {}

  @ValueObject
  record Insertion(
      List<WordsOfBlock> blocks,
      List<WordsOfBlock> surroundingBlocks,
      boolean hasFootnotes,
      List<Boolean> childrenPair) {
    Insertion {
      blocks = List.copyOf(blocks);
      surroundingBlocks = List.copyOf(surroundingBlocks);
      childrenPair = List.copyOf(childrenPair);
    }
  }

  /**
   * An occurrence, with the keys of its own blocks and of its footnotes ({@link Wording#matched}).
   */
  @ValueObject
  record ReadOccurrence(Occurrence occurrence, List<String> words, List<String> footnotes) {
    ReadOccurrence {
      words = List.copyOf(words);
      footnotes = List.copyOf(footnotes);
    }
  }

  @ValueObject
  record Opening(
      ReadOccurrence earlier,
      ReadOccurrence later,
      ReadOccurrence first,
      boolean firstPairs,
      List<Boolean> childrenPair) {
    Opening {
      childrenPair = List.copyOf(childrenPair);
    }
  }

  /**
   * An element of the earlier text and the element of the later text that it pairs with.
   *
   * @param was the element in the earlier text
   * @param is the element in the later text
   */
  @ValueObject
  record TwoElements(Element was, Element is) {}

  /**
   * A changed occurrence and the occurrences in it that differ are one difference, shown whole, if
   * the same acts made all of them. For example, 11.1.3 with its points (a) to (d), all from
   * 2019/103. The facts are an occurrence, compared. The answer is whether it shows whole, as one
   * difference with the occurrences in it.
   */
  @Kludgement(group = RuleGroup.WHAT_COUNTS_AS_A_DIFFERENCE, name = "same-acts-one-difference")
  static final class SameActsOneDifference implements Rule<ComparedOccurrence, Boolean> {
    @Override
    public Boolean answer(ComparedOccurrence occurrence) {
      var difference = occurrence.difference();
      return difference != null
          && difference.kind() == Kind.CHANGED
          && occurrence.occurrences().stream().anyMatch(ComparedOccurrence::differs)
          && madeBy(occurrence, acts(difference));
    }

    /** Returns whether {@code acts} made every difference in {@code occurrence}. */
    private static boolean madeBy(ComparedOccurrence occurrence, Set<String> acts) {
      for (var each : occurrence.occurrences()) {
        var in = each.difference();
        if ((in != null && !acts(in).equals(acts)) || !madeBy(each, acts)) {
          return false;
        }
      }
      return true;
    }

    /** Returns the acts that made {@code difference}, from its tags. */
    private static Set<String> acts(DifferenceBuilder difference) {
      var acts = new HashSet<String>();
      for (var tag : difference.tags().later()) {
        acts.add(tag.act());
      }
      return acts;
    }
  }

  /**
   * The comparison does not compare a preamble that only one text has. The Publications Office
   * publishes some consolidated texts without the preamble, though no act removed it. For example,
   * the consolidations of 2015/1998 from 2017. The answer is the text without a preamble, if only
   * the other text has one.
   */
  @Kludgement(group = RuleGroup.WHAT_COUNTS_AS_A_DIFFERENCE, name = "preamble-of-one-text")
  static final class PreambleOfOneText implements Rule<PreambleOfOneText.Facts, Optional<Side>> {

    /**
     * What the rule reads of the two texts.
     *
     * @param earlierHasOne whether the earlier text has a preamble with occurrences in it
     * @param laterHasOne whether the later text has one
     */
    @ValueObject
    record Facts(boolean earlierHasOne, boolean laterHasOne) {}

    @Override
    public Optional<Side> answer(PreambleOfOneText.Facts texts) {
      if (texts.earlierHasOne() == texts.laterHasOne()) {
        return Optional.empty();
      }
      return Optional.of(texts.earlierHasOne() ? Side.LATER : Side.EARLIER);
    }
  }

  /**
   * A replaced phrase reads as one deletion and one insertion, not as a deletion and an insertion
   * for each word. An inserted phrase stays whole, though a word of it is also in the words around
   * it. The Myers diff in linear space of java-diff-utils aligns the tokens:
   *
   * <ul>
   *   <li>Its middle snakes keep an inserted phrase whole. The greedy diff splits it at a word that
   *       it repeats. For example, "in ... and in combination".
   *   <li>Its whitespace merger joins changes that only a run of spaces separates.
   * </ul>
   *
   * The answer is the runs of tokens that differ, in order.
   */
  @Kludgement(group = RuleGroup.WHAT_COUNTS_AS_A_DIFFERENCE, name = "replaced-phrase")
  static final class ReplacedPhrase
      implements Rule<ReplacedPhrase.Facts, List<AbstractDelta<String>>> {

    /**
     * What the rule reads of two blocks.
     *
     * @param before the tokens of the earlier block, as the comparison reads them
     * @param after the tokens of the later block, as the comparison reads them
     */
    @ValueObject
    record Facts(List<String> before, List<String> after) {
      Facts {
        before = List.copyOf(before);
        after = List.copyOf(after);
      }
    }

    @Override
    public List<AbstractDelta<String>> answer(ReplacedPhrase.Facts blocks) {
      return DiffRowGenerator.WHITESPACE_EQUALITIES_MERGER.apply(
          new InlineDeltaMergeInfo(
              DiffUtils.diff(
                      blocks.before(),
                      blocks.after(),
                      new MyersDiffWithLinearSpace<String>(),
                      null,
                      false)
                  .getDeltas(),
              blocks.before(),
              blocks.after()));
    }
  }

  /**
   * Deleted text stands where it was: after the later text that pairs with the last paired text
   * before it, or first if there is none. Thus it comes before the text inserted in its place. The
   * text is the occurrences in one occurrence, or the blocks of one stretch that differs. The
   * answer is the position of the later one that it stands before, or the count of the later ones
   * if it stands last.
   */
  @Kludgement(group = RuleGroup.WHAT_COUNTS_AS_A_DIFFERENCE, name = "deleted-text-is-where-it-was")
  static final class DeletedTextIsWhereItWas
      implements Rule<DeletedTextIsWhereItWas.Facts, Integer> {

    /**
     * What the rule reads of the deleted one.
     *
     * @param laterOf for each earlier occurrence or block, the position among the later ones of the
     *     one that it pairs with, or -1
     * @param at the position of the deleted one among the earlier ones
     */
    @ValueObject
    record Facts(List<Integer> laterOf, int at) {
      Facts {
        laterOf = List.copyOf(laterOf);
      }
    }

    @Override
    public Integer answer(DeletedTextIsWhereItWas.Facts deleted) {
      var place = 0;
      for (var i = 0; i < deleted.at(); i++) {
        if (deleted.laterOf().get(i) >= 0) {
          place = deleted.laterOf().get(i) + 1;
        }
      }
      return place;
    }
  }

  /**
   * Footnotes belong to their occurrence. The comparison compares a footnote with the occurrence
   * that refers to it, through the reference and not by its number. Thus an occurrence whose
   * footnote has another number, with the same words, does not differ. The answer is whether the
   * footnotes of the occurrence differ.
   */
  @Kludgement(
      group = RuleGroup.WHAT_COUNTS_AS_A_DIFFERENCE,
      name = "footnotes-belong-to-their-occurrence")
  static final class FootnotesBelongToTheirOccurrence
      implements Rule<FootnotesBelongToTheirOccurrence.Facts, Boolean> {

    /**
     * What the rule reads of the footnotes of an occurrence.
     *
     * @param was what each footnote says that the earlier occurrence refers to, in the order of the
     *     references
     * @param is the same for the later occurrence
     */
    @ValueObject
    record Facts(List<String> was, List<String> is) {
      Facts {
        was = List.copyOf(was);
        is = List.copyOf(is);
      }
    }

    @Override
    public Boolean answer(FootnotesBelongToTheirOccurrence.Facts footnotes) {
      return !footnotes.was().equals(footnotes.is());
    }
  }

  /**
   * A full stop after a number is no change: "11.3" and "11.3." are the same number. The
   * Publications Office sets the full stop, and no act changes it. The facts are what the num of an
   * occurrence says. The answer is the num as the comparison reads it.
   */
  @Kludgement(
      group = RuleGroup.WHAT_COUNTS_AS_A_DIFFERENCE,
      name = "full-stop-after-a-number-is-no-change")
  static final class FullStopAfterANumberIsNoChange implements Rule<String, String> {
    private static final Pattern FULL_STOP_AT_THE_END = Pattern.compile("\\.$");

    @Override
    public String answer(String num) {
      return FULL_STOP_AT_THE_END.matcher(num).replaceFirst("");
    }
  }

  /**
   * The form of an apostrophe, a quotation mark or a form blank is no change. The Publications
   * Office chooses it when it sets a text.
   *
   * <ul>
   *   <li>A block reads with each apostrophe and quotation mark in its plain form, and without its
   *       form blanks. For example, "“group”" and "\"group\"" are the same, as are "Make (trade
   *       name of manufacturer): …" and "Make (trade name of manufacturer):".
   *   <li>A token that has a letter or a digit reads with its apostrophes in their plain form. Thus
   *       "institution's" and "institution’s" are the same word.
   *   <li>A quotation mark alone keeps its form. The plain form of an opening quotation mark and of
   *       a closing one is the same, and they would then pair one with the other.
   * </ul>
   */
  @Order(10)
  @Kludgement(name = "form-of-apostrophes-and-quotes")
  static final class FormOfApostrophesAndQuotes implements ReadingRule {
    @Override
    public String answer(Read read) {
      return switch (read) {
        case Read.Block block -> BLANK.matcher(plain(block.text())).replaceAll("");
        case Read.Token token ->
            token.text().codePoints().anyMatch(Character::isLetterOrDigit)
                ? plain(token.text())
                : token.text();
        case Read.Change change -> change.text();
      };
    }

    /**
     * Returns {@code text} with each apostrophe and single quotation mark as ', and each double
     * quotation mark as ". These are the forms that the rule reads as one. For example,
     * "institution's" and "institution’s" match, as do "“group”" and "\"group\"". The plain text
     * has the length of {@code text}, so {@link Wording#words} can break the text at the places
     * where it breaks the plain text.
     */
    static String plain(String text) {
      var out = new StringBuilder(text.length());
      for (var i = 0; i < text.length(); i++) {
        var c = text.charAt(i);
        out.append(
            switch (c) {
              case '‘', '’', '‚', '‛', 'ʼ', '‹', '›' -> '\'';
              case '“', '”', '„', '‟', '«', '»' -> '"';
              default -> c;
            });
      }
      return out.toString();
    }
  }

  /**
   * Spaces are no change. A run of spaces, non-breaking spaces too, is one space as a token. The
   * spaces of a block do not count: "DOB: 30 March 1977" and "DOB:30 March 1977" are the same. A
   * change of spaces only reads as empty, so it is no edit.
   */
  @Order(20)
  @Kludgement(name = "spaces-are-no-change")
  static final class SpacesAreNoChange implements ReadingRule {
    @Override
    public String answer(Read read) {
      return switch (read) {
        case Read.Block block -> SPACE.matcher(block.text()).replaceAll("");
        case Read.Token token -> SPACE.matcher(token.text()).matches() ? " " : token.text();
        case Read.Change change -> change.text().isBlank() ? "" : change.text();
      };
    }
  }

  /**
   * A word has a letter or a digit. Spaces and punctuation alone are not words. A difference counts
   * only its words. The facts are a token of a block. The answer is whether the token is a word.
   */
  @Kludgement(group = RuleGroup.WHAT_COUNTS_AS_A_DIFFERENCE, name = "what-a-word-is")
  static final class WhatAWordIs implements Rule<String, Boolean> {
    private static final Pattern LETTER_OR_DIGIT = Pattern.compile("[\\p{L}\\p{N}]");

    @Override
    public Boolean answer(String token) {
      return LETTER_OR_DIGIT.matcher(token).find();
    }
  }

  /**
   * The words of a figure: an image counts as one word, and each word of its caption and its
   * description counts as a word. The answer is how many words the figure has.
   */
  @Kludgement(group = RuleGroup.WHAT_COUNTS_AS_A_DIFFERENCE, name = "words-of-a-figure")
  static final class WordsOfAFigure implements Rule<WordsOfAFigure.Facts, Integer> {

    /**
     * What the rule reads of a figure.
     *
     * @param hasImage whether the figure has an image
     * @param wordsOfItsCaptionAndDescription how many words its caption and its description have
     */
    @ValueObject
    record Facts(boolean hasImage, int wordsOfItsCaptionAndDescription) {}

    @Override
    public Integer answer(WordsOfAFigure.Facts figure) {
      return (figure.hasImage() ? 1 : 0) + figure.wordsOfItsCaptionAndDescription();
    }
  }

  /**
   * A cell gets or loses its value if it is empty in one text and has words in the other. A
   * different change of a cell is a change of its words. For example, in point 2.4.1 of Annex I of
   * 692/2008, the cell in row 11, column 8 is empty on 31 July 2008 and says "Yes (petrol only)" on
   * 19 June 2011. The facts are what the two cells of a changed cell say, as the comparison reads a
   * block.
   */
  @Kludgement(
      group = RuleGroup.WHAT_COUNTS_AS_A_DIFFERENCE,
      name = "a-cell-gets-or-loses-its-value")
  static final class ACellGetsOrLosesItsValue
      implements Rule<ACellGetsOrLosesItsValue.Facts, CellChange> {

    /**
     * What the rule reads of a changed cell.
     *
     * @param was what the cell says in the earlier text
     * @param is what the cell says in the later text
     */
    @ValueObject
    record Facts(String was, String is) {}

    @Override
    public CellChange answer(ACellGetsOrLosesItsValue.Facts cell) {
      return cell.was().isBlank() != cell.is().isBlank() ? CellChange.VALUE : CellChange.CELL;
    }
  }

  /** Returns whether {@code figure} references an image file via a non-empty {@code src}. */
  static boolean figureHasFile(Element figure) {
    var src = figure.attribute("src");
    return src != null && !src.isEmpty();
  }

  /** How two elements compare under the image difference rule. */
  enum FigureComparison {
    /** The image file changed: show the old figure as deleted and the new figure as inserted. */
    BEFORE_AND_AFTER,
    /** The image file stayed the same: keep the figure and compare its pieces. */
    BY_PIECES,
    /** One of the two elements is not a figure: this rule does not apply. */
    NOT_FIGURES
  }

  /**
   * An image shows before and after when the file of a figure changes: the comparison shows the old
   * figure as deleted and the new figure as inserted, not edits inside one figure. When two figures
   * have the same file, the comparison reads them piece by piece so caption edits show in place.
   * The answer is {@link FigureComparison#BEFORE_AND_AFTER} or {@link FigureComparison#BY_PIECES}
   * when both elements are figures, or {@link FigureComparison#NOT_FIGURES} otherwise.
   */
  @Kludgement(group = RuleGroup.WHAT_COUNTS_AS_A_DIFFERENCE, name = "image-shows-before-and-after")
  static final class ImageShowsBeforeAndAfter implements Rule<TwoElements, FigureComparison> {
    @Override
    public FigureComparison answer(TwoElements elements) {
      var was = elements.was();
      var is = elements.is();
      if (!was.name().equals("figure") || !is.name().equals("figure")) {
        return FigureComparison.NOT_FIGURES;
      }
      return Objects.equals(was.attribute("src"), is.attribute("src"))
          ? FigureComparison.BY_PIECES
          : FigureComparison.BEFORE_AND_AFTER;
    }
  }

  /**
   * A block that holds a figure compares by its pieces. The comparison reads it piece by piece so
   * the figure stays in its place and the words around it show their edits word by word. The answer
   * is whether both elements have the same name, neither is a figure, and at least one holds a
   * figure at any depth.
   */
  @Kludgement(
      group = RuleGroup.WHAT_COUNTS_AS_A_DIFFERENCE,
      name = "block-with-a-figure-compares-by-its-pieces")
  static final class BlockWithAFigureComparesByItsPieces implements Rule<TwoElements, Boolean> {
    @Override
    public Boolean answer(TwoElements elements) {
      var was = elements.was();
      var is = elements.is();
      return !was.name().equals("figure")
          && !is.name().equals("figure")
          && was.name().equals(is.name())
          && (holdsFigure(was) || holdsFigure(is));
    }

    private static boolean holdsFigure(Element element) {
      return element.children().stream()
          .anyMatch(child -> child.name().equals("figure") || holdsFigure(child));
    }
  }
}
