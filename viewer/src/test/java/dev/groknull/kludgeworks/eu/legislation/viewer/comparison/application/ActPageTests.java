// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.groknull.kludgeworks.eu.legislation.viewer.TestcontainersConfiguration;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Acts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionId;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Texts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActPage;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActPages.Selection;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActText;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Applicability;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ComparedTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.DifferenceId;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Content;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Import(TestcontainersConfiguration.class)
class ActPageTests {
  private static final Language ENGLISH = Language.ENG;
  private static final ActIdentifier AVSEC = new ActIdentifier("32015R1998");
  private static final ActIdentifier GDPR = new ActIdentifier("32016R0679");
  private static final ActIdentifier FEBRUARY_2026 = new ActIdentifier("32026R0449");
  private static final ActIdentifier FEBRUARY_2021 = new ActIdentifier("32021R0255");
  private static final ActIdentifier EVENT = new ActIdentifier("32019R0413");
  private static final DifferenceId POINT_C = new DifferenceId(false, "anx/pnt_8.1.2.3/pnt_c");

  @Autowired Content content;
  @Autowired ComparedTexts compared;

  private final Acts acts = mock();
  private final Texts texts = mock();

  @Test
  void opensTheTextAfter2026_449AndFindsTheChangesAndTheirClauses() {
    var service =
        prepared(AVSEC, "02015R1998-20260101", "02015R1998-20260322", "02015R1998-20261001");
    var page = service.open(AVSEC, ENGLISH, new Selection.Last(), null);

    assertTexts(page, "02015R1998-20260101", "02015R1998-20261001");
    assertThat(page.title()).isEqualTo(RecordedActs.act(AVSEC).title(ENGLISH).orElseThrow());
    assertThat(page.eurLex().toString()).endsWith("/eli/reg_impl/2015/1998/oj/eng");
    assertThat(page.languages()).contains(Language.ENG, Language.NLD);
    assertThat(page.amendingActs())
        .extracting(line -> line.reference().cited())
        .containsExactly(
            "2015/1998",
            "2015/2426",
            "2017/815",
            "2018/55",
            "2019/103",
            "2019/413",
            "2019/1583",
            "2020/111",
            "2020/910",
            "2021/255",
            "2022/421",
            "2022/1174",
            "2023/566",
            "2024/1255",
            "2024/2108",
            "2025/920",
            "2026/449");
    assertThat(page.amendingActs().getFirst().adopted()).isTrue();
    assertThat(page.amendingActs().stream().filter(ActPage.ActLine::selected))
        .containsExactly(page.selected());
    assertThat(page.selected().reference().act()).isEqualTo(FEBRUARY_2026);
    assertThat(page.selected().title())
        .startsWith("Commission Implementing Regulation (EU) 2026/449");
    assertThat(page.selected().reference().eurLex().toString())
        .endsWith("/eli/reg_impl/2026/449/oj/eng");
    assertThat(page.selected().appliesFrom()).isEqualTo(LocalDate.parse("2026-03-22"));
    assertThat(page.amendingActs().get(1).entryIntoForce())
        .isEqualTo(LocalDate.parse("2016-01-11"));
    assertThat(page.amendingActs().get(1).appliesFrom()).isEqualTo(LocalDate.parse("2016-02-29"));
    assertThat(page.unamended()).isFalse();
    assertThat(page.changes()).extracting(ActPage.Change::id).doesNotHaveDuplicates();

    // The new level carries two replacements and the insertion of point 12.9.3.16.
    assertThat(page.changes()).hasSize(73).allMatch(ActPage.Change::counts);
    assertThat(page.count()).isEqualTo(73);
    assertThat(page.changes())
        .filteredOn(change -> change.id().eId().endsWith("/pnt_12.9.3.14"))
        .singleElement()
        .satisfies(change -> {
          assertThat(change.id().eId()).isEqualTo("anx/pnt_12.9.3/level_5/level_1/pnt_12.9.3.14");
          assertThat(change.madeBy())
              .singleElement()
              .satisfies(by -> {
                assertThat(by.reference().act()).isEqualTo(FEBRUARY_2026);
                assertThat(by.modification()).isEqualTo(Modification.REPLACED);
              });
        });
    var beforeAndAfter =
        service
            .change(page, new DifferenceId(false, "anx/pnt_12.9.3/level_5/level_1/pnt_12.9.3.14"))
            .orElseThrow();
    assertThat(Objects.requireNonNull(beforeAndAfter.before()).attribute("eId"))
        .isEqualTo("anx/pnt_12.9.3.14");
    assertThat(Objects.requireNonNull(beforeAndAfter.after()).attribute("eId"))
        .isEqualTo("anx/pnt_12.9.3/level_5/level_1/pnt_12.9.3.14");
    assertThat(page.changes().stream().flatMap(change -> change.madeBy().stream()))
        .allMatch(by -> by.reference().act().equals(FEBRUARY_2026));
    assertThat(page.corrigenda()).isEmpty();
    var delayed =
        page.changes().stream()
            .filter(change ->
                change.madeBy().stream()
                    .anyMatch(by ->
                        by.reference().act().equals(FEBRUARY_2026)
                            && LocalDate.parse("2026-10-01").equals(by.differentDay())))
            .toList();
    assertThat(delayed).hasSize(6).allMatch(ActPage.Change::counts);
    var text = service.text(page).orElseThrow();
    assertThat(text.signs()).hasSize(page.changes().size());
    assertThat(text.signs().stream().filter(ActText.Sign::counts).map(ActText.Sign::step))
        .containsExactlyElementsOf(IntStream.rangeClosed(1, page.count()).boxed().toList());
    assertThat(text.signs())
        .filteredOn(sign -> sign.change().id().equals(POINT_C))
        .singleElement()
        .satisfies(sign -> {
          assertThat(sign.counts()).isTrue();
          assertThat(sign.acts()).extracting(ActPage.Reference::cited).containsExactly("2026/449");
          assertThat(sign.differentDays()).containsExactly(LocalDate.parse("2026-10-01"));
        });
    assertThat(text.signs().stream().filter(sign -> !sign.counts()))
        .hasSize(page.changes().size() - page.count())
        .allSatisfy(sign -> assertThat(sign.acts()).isEmpty());
    var opened = service.change(page, POINT_C).orElseThrow();
    assertThat(opened.citation()).isEqualTo(new ActPage.Citation("point", "(c)"));
    assertThat(opened.provision()).isEqualTo(new ProvisionId.Occurrence(POINT_C.eId()));
    assertThat(opened.before()).isNotNull().isNotEqualTo(opened.after());
    assertThat(opened.after()).isNotNull();
    assertThat(opened.before().toString()).doesNotContain("diff:");
    assertThat(opened.after().toString()).doesNotContain("diff:");
    assertThat(opened.change().madeBy())
        .singleElement()
        .satisfies(by -> {
          assertThat(by.reference().act()).isEqualTo(FEBRUARY_2026);
          assertThat(by.modification()).isEqualTo(Modification.REPLACED);
          assertThat(by.differentDay()).isEqualTo(LocalDate.parse("2026-10-01"));
          assertThat(((Applicability.Applies) Objects.requireNonNull(by.applicability())).clause())
              .extracting(ActDate.Provision::cited)
              .containsExactly("Article 2");
        });
    assertThat(page.withAHistory())
        .contains(new ProvisionId.Occurrence(POINT_C.eId()))
        .doesNotHaveDuplicates();
    assertThat(sections(page.outline()).filter(section -> section.eId().equals("anx/pnt_8.1.2")))
        .singleElement()
        .satisfies(section -> assertThat(section.holdsChanges()).isTrue());
    var history = service.history(page, new ProvisionId.Occurrence(POINT_C.eId())).orElseThrow();
    assertThat(history.citation()).isEqualTo(opened.citation());
    assertThat(history.changes()).isNotEmpty();
    var latest = history.changes().getFirst();
    assertThat(service.historicalChange(page, history, latest))
        .hasValueSatisfying(change -> {
          assertThat(change.citation()).isEqualTo(opened.citation());
          assertThat(change.before()).isEqualTo(opened.before());
          assertThat(change.after()).isEqualTo(opened.after());
          assertThat(change.madeBy()).isEqualTo(opened.madeBy());
        });
    assertThat(latest.reference().act()).isEqualTo(FEBRUARY_2026);
    assertThat(latest.modifications()).contains(Modification.REPLACED);
    assertThat(latest.applying())
        .isInstanceOfSatisfying(
            Applying.From.class,
            from -> assertThat(from.day()).isEqualTo(LocalDate.parse("2026-10-01")));
    assertThat(history.changes())
        .extracting(change -> change.reference().act())
        .doesNotHaveDuplicates();
  }

  @Test
  void opensTheTextAfter2021_255AcrossOtherActs() {
    var service =
        prepared(
            AVSEC,
            "02015R1998-20200702",
            "02015R1998-20210315",
            "02015R1998-20210701",
            "02015R1998-20211231",
            "02015R1998-20220301");
    var page = service.open(AVSEC, ENGLISH, new Selection.After(FEBRUARY_2021), null);
    assertTexts(page, "02015R1998-20200702", "02015R1998-20220301");
    assertThat(page.selected().appliesFrom()).isEqualTo(LocalDate.parse("2021-03-11"));
    var event =
        page.amendingActs().stream()
            .filter(line -> line.reference().act().equals(EVENT))
            .findFirst()
            .orElseThrow();
    assertThat(event.appliesFrom()).isNull();
    assertThat(event.applicationClauses())
        .flatExtracting(date -> date.clause().provisions())
        .extracting(ActDate.Provision::cited)
        .containsExactly("Article 3");

    assertThat(page.changes()).hasSize(104);
    assertThat(page.count()).isEqualTo(45);
    assertThat(page.changes().stream().filter(change -> !change.counts()))
        .hasSize(59)
        .allMatch(change -> !change.madeBy().isEmpty());
    assertThat(page.changes()).allMatch(change -> change.oneOf().isEmpty());
    for (var level :
        List.of(
            "anx/level_ATTACHMENT-3-B/level_1/level_1",
            "anx/level_ATTACHMENT-4-B/level_1/level_1",
            "anx/level_ATTACHMENT-6-F/level_2")) {
      assertThat(page.changes())
          .filteredOn(change -> change.id().equals(new DifferenceId(true, level)))
          .singleElement()
          .satisfies(change -> {
            assertThat(change.counts()).isFalse();
            assertThat(change.madeBy())
                .extracting(by -> by.reference().act())
                .containsExactly(EVENT);
          });
    }
    assertThat(
            page.changes().stream()
                .filter(change ->
                    change.madeBy().stream()
                        .anyMatch(by -> !by.reference().act().equals(FEBRUARY_2021))))
        .hasSize(67);
    assertThat(
            page.changes().stream()
                .filter(change ->
                    change.madeBy().stream()
                        .anyMatch(by ->
                            by.reference().act().equals(FEBRUARY_2021)
                                && by.differentDay() != null)))
        .hasSize(8);
    assertThat(page.changes())
        .anySatisfy(change -> {
          assertThat(change.counts()).isFalse();
          assertThat(change.madeBy()).extracting(by -> by.reference().act()).contains(EVENT);
        });
    assertThat(service.history(page, new ProvisionId.Occurrence("anx/pnt_8.1.2.3")))
        .hasValueSatisfying(history ->
            assertThat(history.changes())
                .extracting(change -> change.reference().act())
                .doesNotContain(FEBRUARY_2026)
                .doesNotHaveDuplicates());
    assertThat(service.history(page, new ProvisionId.Occurrence(POINT_C.eId())))
        .hasValueSatisfying(history ->
            assertThat(history.changes())
                .extracting(change -> change.reference().act())
                .doesNotContain(FEBRUARY_2026)
                .doesNotHaveDuplicates());
    var comparison = service.open(AVSEC, ENGLISH, new Selection.After(FEBRUARY_2021), EVENT);
    assertTexts(comparison, "02015R1998-20210315", "02015R1998-20220301");
    assertThat(Objects.requireNonNull(comparison.comparedWith()).reference().act())
        .isEqualTo(EVENT);
    assertThat(comparison.changes()).hasSize(49).allMatch(ActPage.Change::counts);
    assertThat(comparison.count()).isEqualTo(49);
    assertThat(comparison.changes())
        .anySatisfy(change ->
            assertThat(change.madeBy())
                .anyMatch(by -> !by.reference().act().equals(FEBRUARY_2021)));
    var reversed = service.open(AVSEC, ENGLISH, new Selection.After(EVENT), FEBRUARY_2021);
    assertTexts(reversed, "02015R1998-20210315", "02015R1998-20220301");
    assertThat(Objects.requireNonNull(reversed.comparedWith()).reference().act())
        .isEqualTo(FEBRUARY_2021);
  }

  @Test
  void opensAnUnamendedActWithItsCorrigendum() {
    var service = prepared(GDPR, "32016R0679");
    var page = service.open(GDPR, ENGLISH, new Selection.Adopted(), null);

    assertTexts(page, null, "32016R0679");
    assertThat(page.unamended()).isTrue();
    assertThat(page.amendingActs()).isEmpty();
    assertThat(page.selected().adopted()).isTrue();
    assertThat(page.selected().appliesFrom()).isEqualTo(LocalDate.parse("2018-05-25"));
    assertThat(page.selected().entryIntoForce()).isEqualTo(LocalDate.parse("2016-05-24"));
    assertThat(page.changes()).isEmpty();
    assertThat(page.count()).isZero();
    assertThat(page.outline()).isNotEmpty();
    assertThat(service.text(page))
        .hasValueSatisfying(text -> {
          assertThat(text.signs()).isEmpty();
          assertThat(text.element())
              .isEqualTo(content.read(((ActPage.Ready) page.texts()).later().id()).orElseThrow());
        });
    assertThat(page.corrigenda())
        .singleElement()
        .satisfies(each -> {
          assertThat(each.cited()).isEqualTo("Corrigendum 2 to 2016/679");
          assertThat(each.eurLex().getHost()).isEqualTo("eur-lex.europa.eu");
        });
  }

  @Test
  void givesThePreparationAndTheFailureOfTheSelectedText() {
    var act = RecordedActs.act(AVSEC);
    when(acts.catalogued(AVSEC)).thenReturn(Optional.of(act));
    var version = act.versions(ENGLISH).getLast();
    var statuses = new LinkedHashMap<Version, Text>();
    statuses.put(version, new Text.Waiting(0));
    var waiting = new Preparation(AVSEC, ENGLISH, Instant.EPOCH, null, statuses, List.of(), 0);
    when(texts.prepare(act, ENGLISH)).thenReturn(waiting);
    var service = new ActPageService(acts, mock(), texts, compared, content);

    assertThat(service.open(AVSEC, ENGLISH, new Selection.After(FEBRUARY_2026), null).texts())
        .isEqualTo(new ActPage.Preparing(waiting));
    assertThat(service.text(service.open(AVSEC, ENGLISH, new Selection.After(FEBRUARY_2026), null)))
        .isEmpty();
    var absent =
        new Preparation(
            AVSEC, ENGLISH, Instant.EPOCH, Instant.EPOCH, new LinkedHashMap<>(), List.of(), 0);
    when(texts.prepare(act, ENGLISH)).thenReturn(absent);
    assertThat(service.open(AVSEC, ENGLISH, new Selection.After(FEBRUARY_2026), null).texts())
        .isEqualTo(new ActPage.Failed(absent));
  }

  @Test
  void waitsWhileATextAfterTheFirstTextOfTheActIsNotBuilt() {
    prepared(AVSEC, "02015R1998-20260101", "02015R1998-20260322", "02015R1998-20261001");
    var act = RecordedActs.act(AVSEC);
    var settled = texts.prepare(act, ENGLISH);
    var statuses = new LinkedHashMap<>(settled.texts());
    var arriving =
        statuses.keySet().stream()
            .filter(version -> version.celex().equals("02015R1998-20261001"))
            .findFirst()
            .orElseThrow();
    statuses.put(arriving, new Text.Waiting(0));
    var preparation =
        new Preparation(AVSEC, ENGLISH, Instant.EPOCH, Instant.EPOCH, statuses, List.of(), 0);
    when(texts.prepare(act, ENGLISH)).thenReturn(preparation);
    when(texts.preparation(act, ENGLISH)).thenReturn(preparation);
    var service = new ActPageService(acts, mock(), texts, compared, content);

    assertThat(service.open(AVSEC, ENGLISH, new Selection.After(FEBRUARY_2026), null).texts())
        .isEqualTo(new ActPage.Preparing(preparation));
  }

  @Test
  void givesNoTextForAnActThatNoVersionIncludes() {
    var sis = new ActIdentifier("32018R1862");
    var service = prepared(sis);
    assertThat(
            service
                .open(sis, ENGLISH, new Selection.After(new ActIdentifier("32021R1133")), null)
                .texts())
        .isInstanceOf(ActPage.NoText.class);
  }

  private ActPageService prepared(ActIdentifier id, String... names) {
    var act = RecordedActs.act(id);
    when(acts.catalogued(id)).thenReturn(Optional.of(act));
    var byVersion = new LinkedHashMap<Version, Text>();
    var tags = new LinkedHashMap<Version, TextTags>();
    for (var name : names) {
      var version =
          act.versions(ENGLISH).stream()
              .filter(each -> each.celex().equals(name))
              .findFirst()
              .orElseThrow();
      var path =
          LegalTexts.samples()
              .filter(sample -> sample.endsWith("/" + name + ".xml"))
              .findFirst()
              .orElseThrow();
      var text = content.store(name, ENGLISH, "act-page-test", LegalTexts.sample(path));
      byVersion.put(version, new Text.Ready(text));
      var outlined = content.outlined(text).orElseThrow();
      tags.put(version, TextTags.of(outlined.outline(), outlined.tags()));
    }
    var preparation =
        new Preparation(id, ENGLISH, Instant.EPOCH, Instant.EPOCH, byVersion, List.of(), 0);
    when(texts.prepare(act, ENGLISH)).thenReturn(preparation);
    when(texts.preparation(act, ENGLISH)).thenReturn(preparation);
    when(texts.tags(preparation)).thenReturn(tags);
    return new ActPageService(acts, mock(), texts, compared, content);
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
