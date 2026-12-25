// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.content.model;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.ContentTypes;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Tagging;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.StringJoiner;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * The steps of the rule about the tags of an occurrence, on the consolidated versions of the
 * converter's samples, as the content module stores them and reads them back. The tags are those
 * that {@link TheTagsOfAText#of} reads. A step names a place as the pages do, and an act by its
 * number ({@link ContentTypes}).
 */
public class TagsSteps {
  /** The start of the segment of an eId, by the word for the subdivision. */
  private static final Map<String, String> SEGMENTS =
      Map.of(
          "article", "art_",
          "paragraph", "par_",
          "point", "pnt_",
          "indent", "idt_",
          "annex", "anx_",
          "appendix", "app_");

  private final TheTagsOfAText tagsOfAText;
  private @Nullable Tagging tagging;
  private List<String> eIds = List.of();
  private List<Found> tags = List.of();
  private boolean withoutTables;

  /**
   * A tag as the steps compare it: its act, its modification, and the eId of the occurrence that it
   * was taken from, or null for an own tag.
   */
  private record Found(String act, Modification modification, @Nullable String takenFrom) {}

  public TagsSteps(TheTagsOfAText tagsOfAText) {
    this.tagsOfAText = tagsOfAText;
  }

  @Given("the consolidated version of {act} of {day}")
  public void consolidatedVersion(String act, LocalDate day) {
    var element = LegalTexts.consolidated(act, day);
    tagging = tagsOfAText.of(element);
    eIds = Outlines.of(element).eIds();
  }

  @When("the reader asks for the tags of {place}")
  public void tagsOf(String place) {
    var eId = eId(place);
    var found = withoutTables ? tagging().tagsOutsideTables(eId) : tagging().tagsOf(eId);
    tags =
        found.tags().stream()
            .map(tag -> new Found(tag.act(), tag.modification(), found.takenFrom()))
            .toList();
  }

  @Given("the tags in the tables do not count")
  public void theTagsInTheTablesDoNotCount() {
    withoutTables = true;
  }

  @When("the reader asks for the tags of the deleted {place}")
  public void tagsOfTheDeleted(String place) {
    tags =
        tagging().deletedOccurrences().getOrDefault(eId(place), List.of()).stream()
            .map(tag -> new Found(tag.act(), tag.modification(), null))
            .toList();
  }

  @Then("the tags are")
  public void theTagsAre(List<ContentTypes.TagRow> expected) {
    assertThat(tags)
        .containsExactlyElementsOf(
            expected.stream()
                .map(row ->
                    new Found(
                        row.act(),
                        row.modification(),
                        row.takenFromPlace() == null
                            ? null
                            : eId(Objects.requireNonNull(row.takenFromPlace()))))
                .toList());
  }

  @Then("the tags do not name {act}")
  public void theTagsDoNotName(String act) {
    assertThat(tags).extracting(Found::act).doesNotContain(act);
  }

  @Then("there are no tags")
  public void thereAreNoTags() {
    assertThat(tags).isEmpty();
  }

  /**
   * Returns the eId of the one occurrence of the text that {@code place} names. The eId has a
   * segment for each subdivision of the place, in the same order, and other segments can come
   * before each of them.
   *
   * @param place each subdivision with its number, for example "point 8.1.2.3 point (c)"
   */
  private String eId(String place) {
    var words = place.split(" ", -1);
    if (words.length % 2 != 0) {
      throw new AssertionError("Not each subdivision has a number in " + place);
    }
    var segments = new StringJoiner("/(?:.*/)?", "(?:.*/)?", "");
    for (var i = 0; i < words.length; i += 2) {
      var start = SEGMENTS.get(words[i]);
      if (start == null) {
        throw new AssertionError("Not a subdivision: " + words[i] + " in " + place);
      }
      segments.add(Pattern.quote(start + words[i + 1].replaceAll("[()]", "")));
    }
    var named = Pattern.compile(segments.toString()).asMatchPredicate();
    var found = eIds.stream().filter(named).distinct().toList();
    assertThat(found).as(place).hasSize(1);
    return found.getFirst();
  }

  private Tagging tagging() {
    return Objects.requireNonNull(tagging, "no consolidated version given");
  }
}
