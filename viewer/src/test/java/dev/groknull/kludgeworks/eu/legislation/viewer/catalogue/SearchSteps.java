// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.Citations;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * The steps of the rules of the search: how the Official Journal writes the number of an act
 * ({@link Citations#written}), how a page cites an act ({@link Citations#cited(ActIdentifier,
 * String)}), which numbers of a typed citation can be a year ({@link Citations#year}), and the acts
 * that a citation names ({@link Citations#named}). The acts that it can name are given as the
 * catalogue has them, each with its resource type and its English title: the acts whose year and
 * number are its two numbers. A step names an act as the rules cite it ({@link Cited}), or by its
 * CELEX number where the rules cite no such act, for example a regulation from before 1999.
 */
public class SearchSteps {
  /** The CELEX number of a regulation, a directive or a decision. */
  private static final Pattern CELEX = Pattern.compile("3\\d{4}[RLD]\\d{4}");

  private final Citations citations;
  private List<Citation.Candidate> candidates = List.of();

  private @Nullable Citation citation;

  public SearchSteps(Citations citations) {
    this.citations = citations;
  }

  @Then("the Official Journal writes the numbers of these acts:")
  public void written(List<Map<String, String>> rows) {
    for (var row : rows) {
      // An empty cell of the table is null.
      var title = row.get("title");
      var written =
          citations.written(
              act(Objects.requireNonNull(row.get("act"))), title == null ? "" : title);
      assertThat(written.map(each -> (each.no() ? "No " : "") + each.number()))
          .as(row.get("act"))
          .hasValue(row.get("number"));
    }
  }

  @Then("a page cites these acts:")
  public void cites(List<Map<String, String>> rows) {
    for (var row : rows) {
      var act = new ActIdentifier(Objects.requireNonNull(row.get("act")));
      assertThat(citations.cited(act, row.getOrDefault("title", "")))
          .as(act.celex())
          .isEqualTo(row.get("citation"));
    }
  }

  @Given("these acts have the year and the number of the citation:")
  public void candidates(List<Map<String, String>> rows) {
    candidates =
        rows.stream()
            .map(row -> {
              var act = act(Objects.requireNonNull(row.get("act")));
              var title = Objects.requireNonNull(row.get("title"));
              return new Citation.Candidate(
                  act,
                  new ResourceType(Objects.requireNonNull(row.get("type"))),
                  title,
                  citations.written(act, title).orElse(null));
            })
            .toList();
  }

  @When("the reader types {string}")
  public void types(String typed) {
    citation = Citation.read(typed).orElse(null);
  }

  @Then("^the search goes to (.+)$")
  public void goesTo(String act) {
    assertThat(citations.named(citation(), candidates)).containsExactly(act(act));
  }

  @Then("^the citation names (.+) first, then (.+)$")
  public void namesInOrder(String first, String others) {
    var ordered = new ArrayList<ActIdentifier>();
    ordered.add(act(first));
    Arrays.stream(others.split(", | and ")).map(SearchSteps::act).forEach(ordered::add);
    assertThat(citations.named(citation(), candidates)).containsExactlyElementsOf(ordered);
  }

  @Then("the citation names no act")
  public void namesNone() {
    assertThat(citations.named(citation(), candidates)).isEmpty();
  }

  @Then("the number {string} can be the year {int}")
  public void year(String number, int year) {
    assertThat(List.of(citation().first(), citation().second())).contains(number);
    assertThat(citations.year(number)).hasValue(year);
  }

  @Then("the number {string} can be no year")
  public void noYear(String number) {
    assertThat(List.of(citation().first(), citation().second())).contains(number);
    assertThat(citations.year(number)).isEmpty();
  }

  private Citation citation() {
    if (citation == null) {
      throw new AssertionError("The reader typed no citation");
    }
    return citation;
  }

  private static ActIdentifier act(String cited) {
    return CELEX.matcher(cited).matches() ? new ActIdentifier(cited) : Cited.act(cited);
  }
}
