// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Place;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparison.Side;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/**
 * The steps of the rules about what counts as a difference, and how its edits show. The texts are
 * the converter's sample texts of the comparison ({@link Comparing}), or of an act that Cellar's
 * recorded answers do not hold. The steps reach the comparison's domain only: {@link Differ} and
 * {@link Occurrences}.
 */
public class DifferenceSteps {
  private final Comparing comparing;
  private final Differ differ;
  private final Wording wording;
  private Differ.@Nullable Compared compared;
  private @Nullable Difference difference;

  /** The words that the last step "it deletes" gave. */
  private @Nullable String deleted;

  public DifferenceSteps(Comparing comparing, Differ differ, Wording wording) {
    this.comparing = comparing;
    this.differ = differ;
    this.wording = wording;
  }

  @Given("the texts of {act} of {day} and of {day}")
  public void texts(ActIdentifier act, LocalDate from, LocalDate to) {
    comparing.texts(Comparing.consolidated(act, from), Comparing.consolidated(act, to));
  }

  @Given("the texts of {act} as adopted and of {day}")
  public void adopted(ActIdentifier act, LocalDate to) {
    comparing.texts(Comparing.sample(act.celex()), Comparing.consolidated(act, to));
  }

  @Then("{place} is not different")
  public void doesNotDiffer(Place place) {
    var eId = Comparing.eId(place, Comparing.occurrences(comparing.later()));
    assertThat(compared().differences()).extracting(Difference::eId).doesNotContain(eId);
  }

  @Then("{place} says {string} in the earlier text and {string} in the later text")
  public void says(Place place, String earlier, String later) {
    assertThat(words(place, comparing.earlier())).as("the earlier text").contains(earlier);
    assertThat(words(place, comparing.later())).as("the later text").contains(later);
  }

  /**
   * Returns the words of the occurrence {@code place} of {@code text} as the steps compare them
   * ({@link #said}). A space that is in the text stays.
   */
  private static String words(Place place, Element text) {
    var occurrences = Comparing.occurrences(text);
    var occurrence = Objects.requireNonNull(occurrences.get(Comparing.eId(place, occurrences)));
    return said(String.join("", runs(occurrence.element()).stream().map(Run::text).toList()));
  }

  @Then("the occurrences {string} and {string} are not differences")
  public void noDifferences(String first, String second) {
    assertThat(compared().differences()).extracting(Difference::eId).doesNotContain(first, second);
  }

  @Then("the occurrences {string}, {string} and {string} are not differences")
  public void noDifferences(String first, String second, String third) {
    assertThat(compared().differences())
        .extracting(Difference::eId)
        .doesNotContain(first, second, third);
  }

  @When("the reader reads the difference at the {word} {place}")
  public void reads(String kind, Place place) {
    var expected = Kind.valueOf(kind.toUpperCase(Locale.ROOT));
    var eId =
        Comparing.eId(
            place,
            Comparing.occurrences(
                expected == Kind.DELETED ? comparing.earlier() : comparing.later()));
    readsOccurrence(kind, eId);
  }

  @When("the reader reads the {word} difference with eId {string}")
  public void readsOccurrence(String kind, String eId) {
    var expected = Kind.valueOf(kind.toUpperCase(Locale.ROOT));
    difference =
        compared().differences().stream()
            .filter(each -> each.eId().equals(eId) && each.kind() == expected)
            .findFirst()
            .orElseThrow(() -> new AssertionError("No " + kind + " difference at " + eId));
  }

  @Then("it does not edit {string}")
  public void doesNotEdit(String words) {
    var runs = runs(difference().shown());
    assertThat(runs.stream().filter(run -> run.mark().isEmpty()).map(Run::text))
        .as("the words without edits")
        .anyMatch(text -> said(text).contains(said(words)));
    assertThat(runs.stream().filter(run -> !run.mark().isEmpty()).map(Run::text))
        .as("the edited words")
        .noneMatch(text -> said(text).contains(said(words)));
  }

  @Then("it inserts {string}")
  public void inserts(String words) {
    assertThat(edited(INSERTED)).as("the inserted words").contains(said(words));
  }

  @Then("it deletes {string}")
  public void deletes(String words) {
    assertThat(edited(DELETED)).as("the deleted words").contains(said(words));
  }

  @Then("it deletes")
  public void deletesPassage(String words) {
    deleted = words;
    deletes(words);
  }

  @Then("it inserts {string} immediately after {string}")
  public void insertsJustAfterWords(String inserted, String deleted) {
    this.deleted = deleted;
    insertsJustAfter(inserted);
  }

  @Then("it inserts {string} immediately after it")
  public void insertsJustAfter(String inserted) {
    var before = Objects.requireNonNull(deleted, "no deleted words given");
    var runs = runs(difference().shown());
    var found = false;
    for (var i = 0; i + 1 < runs.size(); i++) {
      var run = runs.get(i);
      var next = runs.get(i + 1);
      if (run.mark().equals(DELETED)
          && said(run.text()).equals(said(before))
          && next.mark().equals(INSERTED)
          && said(next.text()).startsWith(said(inserted))) {
        found = true;
        break;
      }
    }
    assertThat(found)
        .as("\"%s\" deleted, then \"%s\" inserted, in %s", before, inserted, runs)
        .isTrue();
  }

  @Then("it {word} all its words")
  public void allWords(String how) {
    var mark = how.equals("inserts") ? INSERTED : DELETED;
    var runs = runs(difference().shown());
    assertThat(runs)
        .filteredOn(run -> run.text().codePoints().anyMatch(Character::isLetterOrDigit))
        .as("the runs with words")
        .isNotEmpty()
        .allMatch(run -> run.mark().equals(mark));
  }

  @Then("it inserts {int} words")
  public void insertsWords(int words) {
    assertThat(difference().inserted()).as("the inserted words").isEqualTo(words);
  }

  @Then("it shows the footnotes that it refers to, below it, with their edits")
  public void footnotes() {
    var footnotes =
        difference().shown().children().stream()
            .filter(child -> child.name().equals("footnotes"))
            .toList();
    assertThat(footnotes).as("the footnotes under it").hasSize(1);
    assertThat(runs(footnotes.getFirst()))
        .as("the edits of its footnotes")
        .anyMatch(run -> !run.mark().isEmpty());
  }

  @Then("it shows footnote {int} below it, {word} whole")
  public void footnoteWhole(int marker, String how) {
    assertThat(footnote(marker).attribute("diff"))
        .as("footnote %d", marker)
        .isEqualTo(how.equals("inserted") ? "ins" : "del");
  }

  @Then("it shows footnote {int} below it with its edits, not inserted or deleted whole")
  public void footnoteEdited(int marker) {
    var footnote = footnote(marker);
    assertThat(footnote.attribute("diff")).as("footnote %d", marker).isNull();
    assertThat(runs(footnote)).as("its edits").anyMatch(run -> !run.mark().isEmpty());
  }

  @Then("it marks the reference to footnote {int} inserted")
  public void referenceInserted(int marker) {
    assertThat(reference(marker).attribute("diff")).as("the reference").isEqualTo("ins");
  }

  @Then("it does not mark the reference to footnote {int}")
  public void referenceNotMarked(int marker) {
    assertThat(reference(marker).attribute("diff")).as("the reference").isNull();
  }

  /** Returns the footnote with {@code marker} that the difference shows below it. */
  private Element footnote(int marker) {
    return difference().shown().children().stream()
        .filter(child -> child.name().equals("footnotes"))
        .flatMap(footnotes -> footnotes.children().stream())
        .filter(child -> String.valueOf(marker).equals(child.attribute("marker")))
        .findFirst()
        .orElseThrow(() -> new AssertionError("No footnote " + marker + " below it"));
  }

  /**
   * Returns the reference to the footnote with {@code marker} in the own words of the difference.
   */
  private Element reference(int marker) {
    return difference().shown().children().stream()
        .filter(child -> !child.name().equals("footnotes"))
        .flatMap(child -> descendants(child).stream())
        .filter(each -> each.name().equals("footnoteRef"))
        .filter(each -> String.valueOf(marker).equals(each.attribute("marker")))
        .findFirst()
        .orElseThrow(() -> new AssertionError("No reference to footnote " + marker));
  }

  private static List<Element> descendants(Element element) {
    var all = new ArrayList<Element>();
    all.add(element);
    element.children().forEach(child -> all.addAll(descendants(child)));
    return all;
  }

  @Then("its footnote is footnote {int} in the earlier text and footnote {int} in the later text")
  public void footnoteNumbers(int before, int after) {
    var place = Objects.requireNonNull(shownAt, "no place given");
    assertThat(markers(Comparing.occurrences(comparing.earlier()), place))
        .as("in the earlier text")
        .containsExactly(String.valueOf(before));
    assertThat(markers(Comparing.occurrences(comparing.later()), place))
        .as("in the later text")
        .containsExactly(String.valueOf(after));
  }

  private @Nullable Place shownAt;

  @Then("{place} is not different, though its footnote has a different number")
  public void doesNotDifferThoughRenumbered(Place place) {
    shownAt = place;
    doesNotDiffer(place);
  }

  @Then("it shows the occurrences in it whole, and none of them is a difference of its own")
  public void showsWhole() {
    var eId = difference().eId();
    assertThat(Occurrences.holdsOccurrences(difference().shown()))
        .as("it shows its occurrences")
        .isTrue();
    assertThat(compared().differences())
        .extracting(Difference::eId)
        .noneMatch(each -> each.startsWith(eId + "/"));
  }

  @Then(
      "it shows only its own content, and the occurrences in it that are different are differences"
          + " of their own")
  public void showsOwnContent() {
    var eId = difference().eId();
    assertThat(Occurrences.holdsOccurrences(difference().shown()))
        .as("it shows its occurrences")
        .isFalse();
    assertThat(compared().differences())
        .extracting(Difference::eId)
        .anyMatch(each -> each.startsWith(eId + "/"));
  }

  @Then(
      "the Differences view places each occurrence of the later text one time, in the order of"
          + " the text")
  public void placedOnce() {
    var occurrences = Comparing.occurrences(comparing.later());
    var placed = new ArrayList<String>();
    for (var each : compared().differences()) {
      placed(each.before().context(), occurrences, placed);
      if (each.kind() != Kind.DELETED) {
        placed.add(each.eId());
        if (Occurrences.holdsOccurrences(each.shown())) {
          placed.addAll(inside(each.eId(), occurrences));
        }
      }
    }
    placed(compared().closing(), occurrences, placed);
    assertThat(placed).containsExactlyElementsOf(occurrences.byEId().keySet());
  }

  @Then("the Differences view places {place} as a difference")
  public void placedAsADifference(Place place) {
    var eId = Comparing.eId(place, Comparing.occurrences(comparing.later()));
    assertThat(compared().differences())
        .filteredOn(each -> each.kind() != Kind.DELETED)
        .extracting(Difference::eId)
        .contains(eId);
  }

  @Then("the Differences view places {place} as the opening of an occurrence")
  public void placedAsAnOpening(Place place) {
    assertThat(placedIn(context -> context.opening() != null))
        .contains(Comparing.eId(place, Comparing.occurrences(comparing.later())));
  }

  @Then("the opening of {place} shows {string} and {string}")
  public void opening(Place place, String num, String words) {
    var eId = Comparing.eId(place, Comparing.occurrences(comparing.later()));
    var lead =
        compared().differences().stream()
            .filter(each -> eId.equals(each.where().parent()))
            .map(each -> each.before().lead())
            .filter(Objects::nonNull)
            .findFirst()
            .orElseThrow(() -> new AssertionError("No opening of " + eId));
    assertThat(lead.children()).extracting(wording::joined).containsExactly(num, words);
  }

  @Then("the Differences view places {place} in a fold")
  public void placedInAFold(Place place) {
    assertThat(placedIn(context -> context.opening() == null))
        .contains(Comparing.eId(place, Comparing.occurrences(comparing.later())));
  }

  /** Returns the eIds of the occurrences that the contexts of the comparison that match hold. */
  private List<String> placedIn(Predicate<Difference.Context> matches) {
    return Stream.concat(
            compared().differences().stream().flatMap(each -> each.before().context().stream()),
            compared().closing().stream())
        .filter(matches)
        .flatMap(context -> context.occurrences().stream())
        .map(Difference.Sibling::eId)
        .toList();
  }

  /**
   * Adds the occurrences of {@code context}: an opening alone, or the occurrences that are the same
   * in both texts with the occurrences in them.
   */
  private static void placed(
      List<Difference.Context> context, Occurrences occurrences, List<String> placed) {
    for (var each : context) {
      for (var occurrence : each.occurrences()) {
        placed.add(occurrence.eId());
        if (each.opening() == null) {
          placed.addAll(inside(occurrence.eId(), occurrences));
        }
      }
    }
  }

  /**
   * Returns the eIds of the occurrences in the occurrence {@code eId}, in the order of the text.
   */
  private static List<String> inside(String eId, Occurrences occurrences) {
    var inside = new ArrayList<String>();
    for (var occurrence : occurrences.in(eId)) {
      inside.add(occurrence);
      inside.addAll(inside(occurrence, occurrences));
    }
    return inside;
  }

  @Then("no indent of a footnote is a difference of its own")
  public void noFootnoteIndentDiffers() {
    // A footnote compares with the occurrence that refers to it, so nothing in a
    // footnote is a difference of its own. A footnote's eId is its place, note_N.
    assertThat(compared().differences())
        .extracting(Difference::eId)
        .noneMatch(eId -> eId.startsWith("note_"));
  }

  @Then("the later text has no preamble")
  public void noPreamble() {
    assertThat(compared().withoutPreamble()).isEqualTo(Side.LATER);
  }

  @Then("no citation is different")
  public void citationsNotCompared() {
    assertThat(compared().differences())
        .extracting(Difference::eId)
        .noneMatch(eId -> eId.contains("/cit_"));
  }

  @Then("no recital is different")
  public void recitalsNotCompared() {
    assertThat(compared().differences())
        .extracting(Difference::eId)
        .noneMatch(eId -> eId.contains("/rct_"));
  }

  @Then("it inserts a formula whole")
  public void formula() {
    assertThat(wholeFormulas(difference().shown())).as("the formulas inserted whole").isPositive();
  }

  @Then("it replaces a formula whole")
  public void formulaReplaced() {
    assertThat(runs(difference().shown()))
        .as("a formula deleted whole, then a formula inserted whole")
        .containsSequence(new Run(DELETED, "[formula]"), new Run(INSERTED, "[formula]"));
  }

  private @Nullable Element earlierArticle;
  private @Nullable Element laterArticle;

  @Given("an article with figure {string} and caption {string}")
  public void articleWithFigure(String src, String caption) {
    earlierArticle = articleText(src, caption);
  }

  @Given("a later article with figure {string} and caption {string}")
  public void laterArticleWithFigure(String src, String caption) {
    laterArticle = articleText(src, caption);
  }

  @Given("an article with a quotation of figure {string} and caption {string}")
  public void articleWithQuotedFigure(String src, String caption) {
    earlierArticle = articleQuotedText(src, caption);
  }

  @Given("a later article with a quotation of figure {string} and caption {string}")
  public void laterArticleWithQuotedFigure(String src, String caption) {
    laterArticle = articleQuotedText(src, caption);
  }

  @Given("an article with inline image {string}")
  public void articleWithInlineImage(String src) {
    earlierArticle = articleInlineText(null, src);
  }

  @Given("a later article with inline image {string}")
  public void laterArticleWithInlineImage(String src) {
    laterArticle = articleInlineText(null, src);
  }

  @Given("an article with paragraph {string} and inline image {string}")
  public void articleWithParagraphAndInlineImage(String words, String src) {
    earlierArticle = articleInlineText(words, src);
  }

  @Given("a later article with paragraph {string} and inline image {string}")
  public void laterArticleWithParagraphAndInlineImage(String words, String src) {
    laterArticle = articleInlineText(words, src);
  }

  @Given("an article with a list item holding figure {string} and words {string}")
  public void articleWithListItem(String src, String words) {
    earlierArticle = articleListItemText(src, words);
  }

  @Given("a later article with a list item holding figure {string} and words {string}")
  public void laterArticleWithListItem(String src, String words) {
    laterArticle = articleListItemText(src, words);
  }

  @Given("an article with a table cell holding figure {string} and caption {string}")
  public void articleWithTableCellFigure(String src, String caption) {
    earlierArticle = articleTableCellText(src, caption);
  }

  @Given("a later article with a table cell holding figure {string} and caption {string}")
  public void laterArticleWithTableCellFigure(String src, String caption) {
    laterArticle = articleTableCellText(src, caption);
  }

  @Given("an article with paragraph {string}")
  public void articleWithParagraph(String words) {
    earlierArticle = articleParagraphText(words, null, null, null);
  }

  @Given("a later article with paragraph {string} and figure {string}")
  public void laterArticleWithParagraphAndFigure(String words, String src) {
    laterArticle = articleParagraphText(words, src, "Diagram", null);
  }

  @Given(
      "a later article with paragraph {string}, figure {string}, caption {string} and description"
          + " {string}")
  public void laterArticleWithParagraphAndDescribedFigure(
      String words, String src, String caption, String description) {
    laterArticle = articleParagraphText(words, src, caption, description);
  }

  @When("the reader compares the two articles")
  public void compareTwoArticles() {
    comparing.texts(
        Objects.requireNonNull(earlierArticle, "no earlier article"),
        Objects.requireNonNull(laterArticle, "no later article"));
    difference =
        compared().differences().stream()
            .filter(each -> each.eId().equals("art_1"))
            .findFirst()
            .orElseThrow(() -> new AssertionError("No difference at art_1"));
  }

  @Then("it deletes image {string}")
  public void deletesImage(String src) {
    assertThat(editedImage(difference().shown(), Edits.DELETED, src))
        .as("deleted image %s", src)
        .isTrue();
  }

  @Then("it inserts image {string}")
  public void insertsImage(String src) {
    assertThat(editedImage(difference().shown(), Edits.INSERTED, src))
        .as("inserted image %s", src)
        .isTrue();
  }

  @Then("it inserts image {string} immediately after image {string}")
  public void insertsImageJustAfterImage(String insertedSrc, String deletedSrc) {
    assertThat(deletesBeforeInsertsImage(difference().shown(), deletedSrc, insertedSrc))
        .as(
            "deleted whole image %s immediately before inserted whole image %s",
            deletedSrc, insertedSrc)
        .isTrue();
  }

  @Then("it keeps image {string}")
  public void keepsImage(String src) {
    assertThat(keptImage(difference().shown(), src)).as("kept image %s", src).isTrue();
  }

  @Then("it deletes and inserts nothing else")
  public void deletesAndInsertsNothingElse() {
    var deletedRuns = edited(DELETED);
    var insertedRuns = edited(INSERTED);
    assertThat(deletedRuns).as("the deleted runs").hasSize(1);
    assertThat(insertedRuns).as("the inserted runs").hasSize(1);
  }

  private static Element articleListItemText(String src, String words) {
    var item =
        new Element(
            "occurrence",
            Map.of("kind", "point"),
            List.of(paragraphElement(words), figureElement(src, "Diagram")),
            "");
    var list = new Element("list", Map.of("kind", "alpha"), List.of(item), "");
    var article =
        new Element("occurrence", Map.of("eId", "art_1", "kind", "article"), List.of(list), "");
    return new Element("legalText", Map.of("kind", "act", "xml:lang", "en"), List.of(article), "");
  }

  private static Element articleTableCellText(String src, String caption) {
    var td = new Element("td", Map.of(), List.of(figureElement(src, caption)), "");
    var tr = new Element("tr", Map.of(), List.of(td), "");
    var table = new Element("table", Map.of("cols", "1"), List.of(tr), "");
    var article =
        new Element("occurrence", Map.of("eId", "art_1", "kind", "article"), List.of(table), "");
    return new Element("legalText", Map.of("kind", "act", "xml:lang", "en"), List.of(article), "");
  }

  private static Element articleParagraphText(
      String words, @Nullable String src, @Nullable String caption, @Nullable String description) {
    var children = new ArrayList<Element>();
    children.add(new Element("t", Map.of("v", words), List.of(), ""));
    if (src != null) {
      children.add(figureElement(src, Objects.requireNonNullElse(caption, "Diagram"), description));
    }
    var paragraph = new Element("p", Map.of(), children, "");
    var article =
        new Element(
            "occurrence", Map.of("eId", "art_1", "kind", "article"), List.of(paragraph), "");
    return new Element("legalText", Map.of("kind", "act", "xml:lang", "en"), List.of(article), "");
  }

  private static Element paragraphElement(String words) {
    return new Element(
        "p", Map.of(), List.of(new Element("t", Map.of("v", words), List.of(), "")), "");
  }

  private static Element articleInlineText(@Nullable String words, String src) {
    var children = new ArrayList<Element>();
    if (words != null) {
      children.add(new Element("t", Map.of("v", words + " "), List.of(), ""));
    }
    children.add(new Element("img", Map.of("src", src, "content", "other"), List.of(), ""));
    var paragraph = new Element("p", Map.of(), children, "");
    var article =
        new Element(
            "occurrence", Map.of("eId", "art_1", "kind", "article"), List.of(paragraph), "");
    return new Element("legalText", Map.of("kind", "act", "xml:lang", "en"), List.of(article), "");
  }

  private static Element articleQuotedText(String src, String captionText) {
    var quoted =
        new Element("quotedStructure", Map.of(), List.of(figureElement(src, captionText)), "");
    var article =
        new Element("occurrence", Map.of("eId", "art_1", "kind", "article"), List.of(quoted), "");
    return new Element("legalText", Map.of("kind", "act", "xml:lang", "en"), List.of(article), "");
  }

  private static Element articleText(String src, String captionText) {
    var article =
        new Element(
            "occurrence",
            Map.of("eId", "art_1", "kind", "article"),
            List.of(figureElement(src, captionText)),
            "");
    return new Element("legalText", Map.of("kind", "act", "xml:lang", "en"), List.of(article), "");
  }

  private static Element figureElement(String src, String captionText) {
    return figureElement(src, captionText, null);
  }

  private static Element figureElement(
      String src, String captionText, @Nullable String descriptionText) {
    var children = new ArrayList<Element>();
    children.add(
        new Element(
            "caption",
            Map.of(),
            List.of(
                new Element(
                    "p",
                    Map.of(),
                    List.of(new Element("t", Map.of("v", captionText), List.of(), "")),
                    "")),
            ""));
    if (descriptionText != null) {
      children.add(
          new Element(
              "description",
              Map.of(),
              List.of(
                  new Element(
                      "p",
                      Map.of(),
                      List.of(new Element("t", Map.of("v", descriptionText), List.of(), "")),
                      "")),
              ""));
    }
    return new Element("figure", Map.of("src", src, "content", "techDesign"), children, "");
  }

  private static boolean editedImage(Element element, String edit, String src) {
    if (isWholeEditedImage(element, edit, src)) {
      return true;
    }
    return element.children().stream().anyMatch(child -> editedImage(child, edit, src));
  }

  private static boolean deletesBeforeInsertsImage(
      Element element, String deletedSrc, String insertedSrc) {
    var children = element.children();
    for (var i = 0; i + 1 < children.size(); i++) {
      if (isWholeEditedImage(children.get(i), Edits.DELETED, deletedSrc)
          && isWholeEditedImage(children.get(i + 1), Edits.INSERTED, insertedSrc)) {
        return true;
      }
    }
    return children.stream()
        .anyMatch(child -> deletesBeforeInsertsImage(child, deletedSrc, insertedSrc));
  }

  private static boolean isWholeEditedImage(Element element, String edit, String src) {
    if (!element.name().equals(edit) || element.children().size() != 1) {
      return false;
    }
    var child = element.children().getFirst();
    return (child.name().equals("figure") || child.name().equals("img"))
        && src.equals(child.attribute("src"));
  }

  private static boolean keptImage(Element element, String src) {
    if (element.name().equals(Edits.DELETED) || element.name().equals(Edits.INSERTED)) {
      return false;
    }
    if ((element.name().equals("figure") || element.name().equals("img"))
        && src.equals(element.attribute("src"))) {
      return true;
    }
    return element.children().stream().anyMatch(child -> keptImage(child, src));
  }

  @Then("it is first in {place}")
  public void standsFirstIn(Place place) {
    var stands =
        Objects.requireNonNull(difference().where().stands(), "it stands at the end of the text");
    var later = Comparing.occurrences(comparing.later());
    assertThat(stands.after()).as("before the first occurrence in it").isFalse();
    assertThat(Objects.requireNonNull(later.byEId().get(stands.eId())).parent())
        .as(stands.eId())
        .isEqualTo(Comparing.eId(place, later));
  }

  @Then("it is after {place}")
  public void standsAfter(Place place) {
    var stands =
        Objects.requireNonNull(difference().where().stands(), "it stands at the end of the text");
    assertThat(stands)
        .isEqualTo(
            new Difference.Standing(
                Comparing.eId(place, Comparing.occurrences(comparing.later())), true));
  }

  @Then("the next difference is an inserted occurrence in {place}")
  public void next(Place place) {
    var differences = compared().differences();
    var at = differences.indexOf(difference());
    assertThat(at + 1).as("a difference after it").isLessThan(differences.size());
    var after = differences.get(at + 1);
    assertThat(after.kind()).as(after.eId()).isEqualTo(Kind.INSERTED);
    assertThat(after.where().parent())
        .as(after.eId())
        .isEqualTo(Comparing.eId(place, Comparing.occurrences(comparing.later())));
  }

  /**
   * Returns {@code text} as the steps compare it: each run of spacing as one space, no spaces at
   * its ends.
   */
  private static String said(String text) {
    return text.replaceAll("[\\s\\u00A0]+", " ").strip();
  }

  private static final String INSERTED = "+";
  private static final String DELETED = "-";

  /** A run of the words that a difference shows: inserted (+), deleted (-), or without edits. */
  private record Run(String mark, String text) {}

  /** Returns the texts of the runs of {@code mark}, each without the spaces at its ends. */
  private List<String> edited(String mark) {
    return runs(difference().shown()).stream()
        .filter(run -> run.mark().equals(mark))
        .map(run -> said(run.text()))
        .toList();
  }

  /**
   * Returns the words of {@code element} in order, as runs. Runs of one kind next to each other
   * join.
   */
  private static List<Run> runs(Element element) {
    var runs = new ArrayList<Run>();
    walk(element, "", runs);
    return runs;
  }

  private static void walk(Element element, String mark, List<Run> runs) {
    var name = element.name();
    var at = name.equals(Edits.INSERTED) ? INSERTED : name.equals(Edits.DELETED) ? DELETED : mark;
    if (name.equals("footnotes") && mark.isEmpty() && !runs.isEmpty()) {
      // The footnotes stand under the occurrence: their words are not next to its own words.
      runs.add(new Run("", "\n"));
    }
    switch (name) {
      case "quote" -> {
        add(runs, at, element.attributes().getOrDefault("startQuote", ""));
        element.children().forEach(child -> walk(child, at, runs));
        add(runs, at, element.attributes().getOrDefault("endQuote", ""));
      }
      case "math" -> add(runs, at, "[formula]");
      case "t", "number" -> {
        add(runs, at, element.attributes().getOrDefault("v", ""));
        element.children().forEach(child -> walk(child, at, runs));
      }
      default -> element.children().forEach(child -> walk(child, at, runs));
    }
  }

  private static void add(List<Run> runs, String mark, String text) {
    if (text.isEmpty()) {
      return;
    }
    var last = runs.isEmpty() ? null : runs.getLast();
    if (last != null && last.mark().equals(mark)) {
      runs.set(runs.size() - 1, new Run(mark, last.text() + text));
    } else {
      runs.add(new Run(mark, text));
    }
  }

  /**
   * Returns how many formulas in {@code element} are inserted whole: the formula alone in an
   * insertion.
   */
  private static int wholeFormulas(Element element) {
    var found = 0;
    if (element.name().equals(Edits.INSERTED)
        && element.children().size() == 1
        && element.children().getFirst().name().equals("math")) {
      found++;
    }
    for (var child : element.children()) {
      found += wholeFormulas(child);
    }
    return found;
  }

  /**
   * Returns the markers of the footnotes that the occurrence {@code place} of {@code text} refers
   * to.
   */
  private static List<String> markers(Occurrences text, Place place) {
    var occurrence = Objects.requireNonNull(text.get(Comparing.eId(place, text)), place.words());
    return occurrence.footnotes().stream()
        .map(footnote -> Objects.requireNonNullElse(footnote.attribute("marker"), ""))
        .toList();
  }

  private Differ.Compared compared() {
    if (compared == null) {
      compared = Comparing.keptDifferences(differ, comparing.earlier(), comparing.later());
    }
    return Objects.requireNonNull(compared);
  }

  private Difference difference() {
    return Objects.requireNonNull(difference, "no difference read");
  }
}
