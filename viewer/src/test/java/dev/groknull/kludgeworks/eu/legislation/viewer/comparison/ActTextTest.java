// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Differ;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts;
import java.net.URI;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/**
 * Tests the text of the page of an act on the converter's texts of 2015/1998 of 1 January 2026 and
 * 1 October 2026 (real), with acts and days given to the changes by hand (constructed).
 */
class ActTextTest {
  private static final Element EARLIER = LegalTexts.stored("02015R1998-20260101");
  private static final Element LATER = LegalTexts.stored("02015R1998-20261001");
  private static final ActPage.Reference FEBRUARY_2026 = reference("32026R0449", "2026/449");
  private static final ActPage.Reference FEBRUARY_2021 = reference("32021R0255", "2021/255");
  private static final ActPage.Reference EVENT = reference("32019R0413", "2019/413");
  private static final LocalDate OCTOBER = LocalDate.parse("2026-10-01");

  @Test
  void givesEachSignItsChangeInTheOrderOfTheTextAndStepsTheChangesThatCount() {
    var differences = Differ.differences(EARLIER, LATER).differences();
    var changes = changes(differences);

    var text = ActText.of(EARLIER, LATER, changes);

    assertThat(text.signs()).hasSize(differences.size());
    assertThat(text.signs())
        .extracting(ActText.Sign::number)
        .containsExactlyElementsOf(numbersInTheTree(text.element()));
    assertThat(text.signs())
        .allSatisfy(sign -> assertThat(sign.change()).isSameAs(changes.get(sign.number() - 1)));
    var counted = changes.stream().filter(ActPage.Change::counts).count();
    assertThat(text.signs().stream().filter(ActText.Sign::counts).map(ActText.Sign::step))
        .containsExactlyElementsOf(IntStream.rangeClosed(1, (int) counted).boxed().toList());
    assertThat(text.signs().stream().filter(sign -> !sign.counts()))
        .isNotEmpty()
        .allMatch(sign -> sign.step() == null);
    assertThat(text.first())
        .hasValueSatisfying(first -> {
          assertThat(first.step()).isEqualTo(1);
          assertThat(first)
              .isEqualTo(
                  text.signs().stream().filter(ActText.Sign::counts).findFirst().orElseThrow());
        });
    assertThat(text.sign(text.signs().getLast().number())).contains(text.signs().getLast());
    assertThat(text.sign(0)).isEmpty();
  }

  /** A page gets the stored differences. They give the same text and the same signs. */
  @Test
  void givesTheSameTextForTheKeptDifferences() {
    var differences = Differ.differences(EARLIER, LATER).differences();
    var full = ActText.of(EARLIER, LATER, changes(differences));
    var kept =
        ActText.of(EARLIER, LATER, changes(differences.stream().map(Difference::kept).toList()));

    assertThat(kept.element()).isEqualTo(full.element());
    assertThat(kept.signs())
        .extracting(ActText.Sign::number, ActText.Sign::step)
        .containsExactlyElementsOf(
            full.signs().stream()
                .map(sign -> org.assertj.core.groups.Tuple.tuple(sign.number(), sign.step()))
                .toList());
  }

  @Test
  void givesThePlainLaterTextWithNoEarlierTextOrNoChanges() {
    var changes = changes(Differ.differences(EARLIER, LATER).differences());

    assertThat(ActText.of(null, LATER, changes)).isEqualTo(new ActText(LATER, List.of()));
    assertThat(ActText.of(EARLIER, LATER, List.of())).isEqualTo(new ActText(LATER, List.of()));
    assertThat(ActText.of(EARLIER, LATER, List.of()).first()).isEmpty();
  }

  @Test
  void namesTheActsOfASignAndTheDaysThatAreNotTheDayOfTheAct() {
    var difference = Differ.differences(EARLIER, LATER).differences().getFirst();
    var made =
        new ActText.Sign(
            1,
            new ActPage.Change(
                difference,
                List.of(by(FEBRUARY_2026, OCTOBER), by(FEBRUARY_2026, OCTOBER), by(EVENT, null)),
                List.of(),
                null,
                true),
            1);
    var possible =
        new ActText.Sign(
            2,
            new ActPage.Change(
                difference,
                List.of(),
                List.of(by(FEBRUARY_2021, null), by(EVENT, null)),
                null,
                true),
            2);

    assertThat(made.acts()).containsExactly(FEBRUARY_2026, EVENT);
    assertThat(made.possibleActs()).isEmpty();
    assertThat(made.differentDays()).containsExactly(OCTOBER);
    assertThat(possible.acts()).isEmpty();
    assertThat(possible.possibleActs()).containsExactly(FEBRUARY_2021, EVENT);
    assertThat(possible.differentDays()).isEmpty();
  }

  /** Every third change is of a different act, and every fifth applies from 1 October 2026. */
  private static List<ActPage.Change> changes(List<Difference> differences) {
    var changes = new ArrayList<ActPage.Change>();
    for (var at = 0; at < differences.size(); at++) {
      var counts = at % 3 != 2;
      var by = counts ? by(FEBRUARY_2026, at % 5 == 0 ? OCTOBER : null) : by(FEBRUARY_2021, null);
      changes.add(new ActPage.Change(differences.get(at), List.of(by), List.of(), null, counts));
    }
    return changes;
  }

  private static ActPage.ByAct by(ActPage.Reference act, @Nullable LocalDate day) {
    return new ActPage.ByAct(
        act,
        Modification.REPLACED,
        null,
        day == null ? null : new Applying.From(day, false, List.of()));
  }

  private static ActPage.Reference reference(String celex, String cited) {
    return new ActPage.Reference(
        new ActIdentifier(celex), cited, URI.create("https://eur-lex.europa.eu/" + celex));
  }

  private static List<Integer> numbersInTheTree(Element element) {
    return elements(element)
        .map(each -> each.attribute("change"))
        .filter(java.util.Objects::nonNull)
        .map(Integer::parseInt)
        .toList();
  }

  private static Stream<Element> elements(Element element) {
    return Stream.concat(
        Stream.of(element), element.children().stream().flatMap(ActTextTest::elements));
  }
}
