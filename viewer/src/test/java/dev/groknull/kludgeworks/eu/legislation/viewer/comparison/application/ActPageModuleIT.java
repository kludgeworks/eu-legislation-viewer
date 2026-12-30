// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Acts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionId;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Texts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedCellar;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActPage;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActPages;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActPages.Selection;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActText;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Applicability;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.DifferenceId;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Content;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.infra.FormexFixturesConfiguration;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.Kind;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * Tests the page of an act through the module's API, on the recorded answers of Cellar for
 * 2015/1998 and the converter's fixtures of its texts of 2026. The rules are proved in their
 * features.
 */
@Kind.ModuleIT(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Import({RecordedCellar.class, FormexFixturesConfiguration.class})
class ActPageModuleIT {
  private static final Language ENGLISH = Language.ENG;
  private static final ActIdentifier AVSEC = new ActIdentifier("32015R1998");
  private static final ActIdentifier FEBRUARY_2026 = new ActIdentifier("32026R0449");
  private static final ActIdentifier EVENT = new ActIdentifier("32019R0413");
  private static final ActIdentifier JUNE_2025 = new ActIdentifier("32025R0920");
  private static final ActIdentifier REPLACING = new ActIdentifier("32019R0103");
  private static final DifferenceId POINT_C = new DifferenceId(false, "anx/pnt_8.1.2.3/pnt_c");
  private static final LocalDate OCTOBER = LocalDate.parse("2026-10-01");
  // 2026/449 replaced the point: the later text nests it in an inserted level.
  private static final String POINT_IN_LEVEL = "anx/pnt_12.9.3/level_5/level_1/pnt_12.9.3.15";
  private static final String POINT_BEFORE = "anx/pnt_12.9.3.15";

  @Autowired ActPages pages;
  @Autowired Acts acts;
  @Autowired Texts texts;
  @Autowired Content content;

  @BeforeEach
  void prepare() {
    var act = acts.find(AVSEC).orElseThrow();
    await()
        .atMost(Duration.ofMinutes(3))
        .until(() -> texts.prepare(act, ENGLISH), Preparation::settled);
  }

  @Test
  void opensTheTextAfter2026Slash449AndFindsTheChangesAndTheirClauses() {
    var page = pages.open(AVSEC, ENGLISH, new Selection.Last(), null);

    assertTexts(page, "02015R1998-20260101", "02015R1998-20261001");
    assertThat(page.title()).isEqualTo(RecordedActs.act(AVSEC).title(ENGLISH).orElseThrow());
    assertThat(page.eurLex().toString()).endsWith("/eli/reg_impl/2015/1998/oj/eng");
    assertThat(page.languages()).contains(Language.ENG, Language.NLD);
    assertThat(page.unamended()).isFalse();
    assertThat(page.corrigenda()).isEmpty();
  }

  @Test
  void selectsTheLastActWithItsTitleAndItsClauses() {
    var page = pages.open(AVSEC, ENGLISH, new Selection.Last(), null);

    assertThat(page.amendingActs())
        .filteredOn(ActPage.ActLine::selected)
        .containsExactly(page.selected());
    assertThat(page.selected().reference().act()).isEqualTo(FEBRUARY_2026);
    assertThat(page.selected().title())
        .startsWith("Commission Implementing Regulation (EU) 2026/449");
    // Its entry into force is for the whole act, and its day of application only for a part.
    assertThat(page.selected().appliesFrom()).isEqualTo(LocalDate.parse("2026-03-22"));
    assertThat(page.selected().applicationClauses())
        .singleElement()
        .satisfies(date -> {
          assertThat(date.kind()).isEqualTo(ActDate.Kind.ENTRY_INTO_FORCE);
          assertThat(date.clause().provisions())
              .extracting(ActDate.Provision::cited)
              .containsExactly("Article 2");
        });
  }

  @Test
  void listsTheAmendingActsWithTheirDays() {
    var page = pages.open(AVSEC, ENGLISH, new Selection.Last(), null);

    assertThat(page.amendingActs().getFirst().adopted()).isTrue();
    assertThat(page.amendingActs().getLast().reference().cited()).isEqualTo("2026/449");
    assertThat(page.amendingActs().get(1).entryIntoForce())
        .isEqualTo(LocalDate.parse("2016-01-11"));
    assertThat(page.amendingActs().get(1).appliesFrom()).isEqualTo(LocalDate.parse("2016-02-29"));
    assertThat(page.amendingActs())
        .filteredOn(line -> line.reference().act().equals(EVENT))
        .singleElement()
        .satisfies(event -> {
          assertThat(event.appliesFrom()).isNull();
          assertThat(event.applicationClauses())
              .flatExtracting(date -> date.clause().provisions())
              .extracting(ActDate.Provision::cited)
              .containsExactly("Article 3");
        });
  }

  @Test
  void findsTheChangesWithTheirActsDaysAndLinks() {
    var page = pages.open(AVSEC, ENGLISH, new Selection.Last(), null);

    // One inserted level has points 12.9.3.14 to 12.9.3.16: the rule same-acts-one-difference.
    assertThat(page.changes()).hasSize(71).allMatch(ActPage.Change::counts);
    assertThat(page.changes()).extracting(ActPage.Change::id).doesNotHaveDuplicates();
    assertThat(page.count()).isEqualTo(71);
    assertThat(page.changes()).allMatch(change -> change.possibleActs().isEmpty());
    assertThat(page.changes().stream().flatMap(change -> change.acts().stream()))
        .allMatch(act -> act.act().equals(FEBRUARY_2026));
    assertThat(page.changes())
        .filteredOn(change -> change.differentDays().contains(OCTOBER))
        .hasSize(6);
    assertThat(page.withALink())
        .contains(new ProvisionId.Occurrence(POINT_C.eId()))
        .doesNotHaveDuplicates();
    assertThat(sections(page.outline()))
        .filteredOn(section -> "anx/pnt_8.1.2".equals(section.eId()))
        .singleElement()
        .satisfies(section -> assertThat(section.holdsChanges()).isTrue());
  }

  @Test
  void givesTheTextWithASignForEachChangeAndThePlainText() {
    var page = pages.open(AVSEC, ENGLISH, new Selection.Last(), null);

    var text = pages.text(page).orElseThrow();
    assertThat(text.signs()).hasSameSizeAs(page.changes());
    assertThat(text.signs().stream().filter(ActText.Sign::counts).map(ActText.Sign::step))
        .containsExactlyElementsOf(IntStream.rangeClosed(1, page.count()).boxed().toList());
    assertThat(text.signs())
        .filteredOn(sign -> sign.change().id().equals(POINT_C))
        .singleElement()
        .satisfies(sign -> {
          assertThat(sign.change().acts())
              .extracting(ActPage.Reference::cited)
              .containsExactly("2026/449");
          assertThat(sign.change().differentDays()).containsExactly(OCTOBER);
        });
    var later = ((ActPage.Ready) page.texts()).later();
    assertThat(pages.plainText(page))
        .hasValueSatisfying(plain -> {
          assertThat(plain.text()).isEqualTo(later);
          assertThat(plain.element()).isEqualTo(content.read(later.id()).orElseThrow());
        });
  }

  @Test
  void opensAChangeAndTheHistoryOfItsProvision() {
    var page = pages.open(AVSEC, ENGLISH, new Selection.After(FEBRUARY_2026), null);

    var opened = pages.change(page, POINT_C).orElseThrow();
    assertThat(opened.citation()).isEqualTo(new ActPage.Citation("point", "(c)"));
    assertThat(opened.provision()).isEqualTo(new ProvisionId.Occurrence(POINT_C.eId()));
    assertThat(opened.before()).isNotNull().isNotEqualTo(opened.after());
    assertThat(opened.after()).isNotNull();
    assertThat(Objects.requireNonNull(opened.before()).toString()).doesNotContain("diff:");
    assertThat(Objects.requireNonNull(opened.after()).toString()).doesNotContain("diff:");
  }

  @Test
  void namesTheActThatMadeAChangeAndItsClause() {
    var page = pages.open(AVSEC, ENGLISH, new Selection.After(FEBRUARY_2026), null);

    var opened = pages.change(page, POINT_C).orElseThrow();
    assertThat(opened.change().madeBy())
        .singleElement()
        .satisfies(by -> {
          assertThat(by.reference().act()).isEqualTo(FEBRUARY_2026);
          assertThat(by.modification()).isEqualTo(Modification.REPLACED);
          assertThat(by.differentDay()).isEqualTo(OCTOBER);
          assertThat(((Applicability.Applies) Objects.requireNonNull(by.applicability())).clause())
              .extracting(ActDate.Provision::cited)
              .containsExactly("Article 2");
        });
  }

  @Test
  void givesTheHistoryOfTheProvisionOfAChange() {
    var page = pages.open(AVSEC, ENGLISH, new Selection.After(FEBRUARY_2026), null);
    var opened = pages.change(page, POINT_C).orElseThrow();

    var history = pages.history(page, new ProvisionId.Occurrence(POINT_C.eId())).orElseThrow();
    assertThat(history.citation()).isEqualTo(opened.citation());
    assertThat(history.changes())
        .isNotEmpty()
        .extracting(change -> change.reference().act())
        .doesNotHaveDuplicates();
    var latest = history.changes().getFirst();
    assertThat(latest.reference().act()).isEqualTo(FEBRUARY_2026);
    assertThat(latest.modifications()).contains(Modification.REPLACED);
    assertThat(latest.applicability())
        .isInstanceOfSatisfying(
            Applicability.Applies.class,
            applies ->
                assertThat(applies.applying())
                    .isInstanceOfSatisfying(
                        Applying.From.class, from -> assertThat(from.day()).isEqualTo(OCTOBER)));
  }

  @Test
  void opensFromTheHistoryTheSameChange() {
    var page = pages.open(AVSEC, ENGLISH, new Selection.After(FEBRUARY_2026), null);
    var opened = pages.change(page, POINT_C).orElseThrow();
    var history = pages.history(page, new ProvisionId.Occurrence(POINT_C.eId())).orElseThrow();
    var latest = history.changes().getFirst();

    assertThat(pages.historicalChange(page, history, latest))
        .hasValueSatisfying(change -> {
          assertThat(change.citation()).isEqualTo(opened.citation());
          assertThat(change.before()).isEqualTo(opened.before());
          assertThat(change.after()).isEqualTo(opened.after());
          assertThat(change.madeBy()).containsExactlyElementsOf(opened.madeBy());
        });
  }

  @Test
  void opensTheChangeOfAProvisionInADifferenceAroundItFromTheTwoTexts() {
    var page = pages.open(AVSEC, ENGLISH, new Selection.After(FEBRUARY_2026), null);
    var history = pages.history(page, new ProvisionId.Occurrence(POINT_IN_LEVEL)).orElseThrow();
    var entry = entryOf(history, FEBRUARY_2026);

    assertThat(page.changes())
        .extracting(ActPage.Change::id)
        .doesNotContain(new DifferenceId(false, POINT_IN_LEVEL));
    assertThat(pages.historicalChange(page, history, entry))
        .hasValueSatisfying(change -> {
          assertThat(change.citation()).isEqualTo(history.citation());
          assertThat(change.after()).isNotNull();
          assertThat(change.madeBy())
              .isNotEmpty()
              .allSatisfy(by -> {
                assertThat(by.reference()).isEqualTo(entry.reference());
                assertThat(by.applicability()).isEqualTo(entry.applicability());
              });
        });
  }

  @Test
  void findsTheProvisionOfAHistoryUnderItsEIdInTheTextAfterTheAct() {
    var page = pages.open(AVSEC, ENGLISH, new Selection.After(FEBRUARY_2026), null);
    var inLater = pages.history(page, new ProvisionId.Occurrence(POINT_IN_LEVEL)).orElseThrow();
    // Constructed: the history as the text before reads it, under its eId there. A page with that
    // text as its later text needs a text before 2026, which the fixtures do not have.
    var inEarlier =
        new ActPage.History(
            new ProvisionId.Occurrence(POINT_BEFORE),
            Objects.requireNonNull(((ActPage.Ready) page.texts()).earlier()),
            inLater.citation(),
            inLater.changes());
    var entry = entryOf(inLater, FEBRUARY_2026);

    assertThat(pages.historicalChange(page, inEarlier, entry))
        .isPresent()
        .isEqualTo(pages.historicalChange(page, inLater, entry));
  }

  @Test
  void opensTheActAsAdoptedAndFailsWithoutItsText() {
    // The fixtures have no Formex of the act as adopted in English, so its text failed.
    var page = pages.open(AVSEC, ENGLISH, new Selection.Adopted(), null);

    assertThat(page.selected().adopted()).isTrue();
    assertThat(page.selected().reference().act()).isEqualTo(AVSEC);
    assertThat(page.texts()).isInstanceOf(ActPage.Failed.class);
    assertThat(page.changes()).isEmpty();
    assertThat(pages.plainText(page)).isEmpty();
  }

  @Test
  void comparesTheTextsAfterTwoActsInEitherOrderAndGivesThePlainTextOfTheSelectedAct() {
    // The first text that includes 2025/920 has no Formex in the fixtures, so its texts failed.
    var later = pages.open(AVSEC, ENGLISH, new Selection.After(FEBRUARY_2026), JUNE_2025);
    var earlier = pages.open(AVSEC, ENGLISH, new Selection.After(JUNE_2025), FEBRUARY_2026);

    assertThat(Objects.requireNonNull(later.comparedWith()).reference().act()).isEqualTo(JUNE_2025);
    assertThat(Objects.requireNonNull(earlier.comparedWith()).reference().act())
        .isEqualTo(FEBRUARY_2026);
    assertThat(later.texts()).isInstanceOf(ActPage.Failed.class);
    assertThat(earlier.texts()).isInstanceOf(ActPage.Failed.class);
    // The plain text of a comparison is the text after the selected act alone.
    assertThat(pages.plainText(later))
        .hasValueSatisfying(
            plain -> assertThat(plain.text().version().celex()).isEqualTo("02015R1998-20261001"));
    assertThat(pages.plainText(earlier)).isEmpty();
  }

  @Test
  void namesTheVersionThatFailedAndTheActsOnEachSideOfIt() {
    // The first text that includes 2025/920 has no Formex in the fixtures.
    var page = pages.open(AVSEC, ENGLISH, new Selection.After(JUNE_2025), null);

    assertThat(page.texts())
        .isInstanceOfSatisfying(
            ActPage.Failed.class,
            failed -> {
              assertThat(failed.version().celex()).isEqualTo("02015R1998-20250521");
              // The pages of the acts before fail too, and the fixtures have no text as adopted.
              assertThat(failed.before()).isNull();
              assertThat(Objects.requireNonNull(failed.after()).reference().act())
                  .isEqualTo(FEBRUARY_2026);
            });
  }

  @Test
  void failsThePagesOfTheActsBeforeAFailedText() {
    var page =
        pages.open(AVSEC, ENGLISH, new Selection.After(new ActIdentifier("32024R2108")), null);

    assertThat(page.texts()).isInstanceOf(ActPage.Failed.class);
    assertThat(pages.open(AVSEC, ENGLISH, new Selection.Adopted(), null).texts())
        .isInstanceOf(ActPage.Failed.class);
  }

  @Test
  void citesAKeptDeletionInTheHistoryOfItsProvision() {
    var page = pages.open(AVSEC, ENGLISH, new Selection.Last(), null);

    var deleted = new ProvisionId.Deleted("anx/pnt_6.8.5.5");
    assertThat(pages.history(page, deleted))
        .hasValueSatisfying(history ->
            assertThat(history.citation()).isEqualTo(new ActPage.Citation("level", "6.8.5.5")));
    assertThat(pages.hasAHistory(page, deleted)).isTrue();
    assertThat(pages.hasAHistory(page, new ProvisionId.Occurrence(POINT_C.eId()))).isTrue();
    assertThat(pages.hasAHistory(page, new ProvisionId.Deleted(POINT_C.eId()))).isFalse();
  }

  /** An act replaced the point that holds the point whole: its line names the holder. */
  @Test
  void namesTheHolderInTheHistoryOfAPointInAPointThatAnActReplacedWhole() {
    var page = pages.open(AVSEC, ENGLISH, new Selection.Last(), null);
    var point = new ProvisionId.Occurrence("anx/pnt_1.2.3.1");

    assertThat(pages.history(page, point))
        .hasValueSatisfying(history -> {
          assertThat(history.citation()).isEqualTo(new ActPage.Citation("level", "1.2.3.1"));
          assertThat(entryOf(history, REPLACING).holder())
              .isEqualTo(new ActPage.Citation("level", "1.2.3"));
          assertThat(entryOf(history, REPLACING).modifications())
              .containsExactly(Modification.REPLACED);
        });
  }

  @Test
  void saysWhichActsAreAmendingActsOfThePage() {
    var page = pages.open(AVSEC, ENGLISH, new Selection.Last(), null);
    var none = new ActIdentifier("32099R0001");

    assertThat(pages.amends(page, FEBRUARY_2026)).isTrue();
    assertThat(pages.amends(page, AVSEC)).isFalse();
    assertThat(pages.amends(page, none)).isFalse();
    assertThat(pages.lists(page, FEBRUARY_2026)).isTrue();
    assertThat(pages.lists(page, AVSEC)).isTrue();
    assertThat(pages.lists(page, none)).isFalse();
  }

  @Test
  void givesNoTextForAnActThatNoVersionIncludes() {
    var page =
        pages.open(AVSEC, ENGLISH, new Selection.After(new ActIdentifier("32021R1133")), null);

    assertThat(page.texts()).isInstanceOf(ActPage.NoText.class);
    assertThat(page.changes()).isEmpty();
    assertThat(pages.text(page)).isEmpty();
    assertThat(pages.plainText(page)).isEmpty();
  }

  private static ActPage.HistoryEntry entryOf(ActPage.History history, ActIdentifier act) {
    return history.changes().stream()
        .filter(each -> each.reference().act().equals(act))
        .findFirst()
        .orElseThrow();
  }

  private static void assertTexts(ActPage page, @Nullable String earlier, String later) {
    assertThat(page.texts())
        .isInstanceOfSatisfying(
            ActPage.Ready.class,
            ready -> {
              if (earlier == null) {
                assertThat(ready.earlier()).isNull();
              } else {
                assertThat(Objects.requireNonNull(ready.earlier()).version().celex())
                    .isEqualTo(earlier);
              }
              assertThat(ready.later().version().celex()).isEqualTo(later);
            });
  }

  private static Stream<ActPage.Section> sections(List<ActPage.Section> outline) {
    return outline.stream()
        .flatMap(each -> Stream.concat(Stream.of(each), sections(each.children())));
  }
}
