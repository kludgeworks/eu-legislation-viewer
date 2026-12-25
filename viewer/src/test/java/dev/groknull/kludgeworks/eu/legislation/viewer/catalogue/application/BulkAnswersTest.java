// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CatalogueServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ChangeOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.SampleTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Timeline.TwoVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.DatesOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheLawOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Tests that the answers for many changes, occurrences or pairs in one call are the answers of one
 * call for each. The acts are 2015/1998 and 2018/1862, as Cellar has them.
 */
class BulkAnswersTest {
  private static final DatesOfAnAct DATES = CatalogueServices.get(DatesOfAnAct.class);
  private static final TheLawOfAnAct LAW = CatalogueServices.get(TheLawOfAnAct.class);
  private static final TheVersions VERSIONS = CatalogueServices.get(TheVersions.class);
  private static final TheHistory HISTORY = CatalogueServices.get(TheHistory.class);
  private static final ActIdentifier NOT_ASKED = new ActIdentifier("32010R0185");
  private static final ActIdentifier REGULATION_2022_1190 = new ActIdentifier("32022R1190");

  private final Act act = RecordedActs.act(new ActIdentifier("32015R1998"));
  private final List<Version> all = VERSIONS.versions(act, Language.ENG);

  @Test
  void eachChangeAppliesAsInACallOfItsOwn() {
    var changes = new HashSet<ChangeOfAnAct>();
    act.amendments()
        .forEach(each -> {
          changes.add(new ChangeOfAnAct(each.act(), Set.of()));
          if (each.from() != null) {
            changes.add(new ChangeOfAnAct(each.act(), Set.of(each.from())));
          }
        });

    var applying = DATES.applying(act.dates(), changes);

    assertThat(applying.applying()).isNotEmpty();
    changes.forEach(each ->
        assertThat(applying.of(each.amending(), each.placeDays()))
            .as("%s", each)
            .isEqualTo(DATES.applying(DATES.of(act, each.amending()), each.placeDays())));
    assertThatIllegalArgumentException().isThrownBy(() -> applying.of(NOT_ASKED, Set.of()));
  }

  @Test
  void eachOccurrenceAskedHasTheChangeThatDoesNotApplyYet() {
    var later = RecordedActs.act(new ActIdentifier("32018R1862"));
    var texts = SampleTexts.of(later, null);
    var law = LAW.of(later, Language.ENG, texts);
    var day = LocalDate.of(2022, 8, 1);
    var version = later.timeline().startingOn(day).orElseThrow();
    var eIds = Objects.requireNonNull(texts.get(version)).eIds();

    var notApplying = LAW.notApplyingYet(law, version, day, eIds);

    assertThat(notApplying.acts()).isNotEmpty().hasSizeLessThan(eIds.size());
    // the-changes-of-one-act.feature: 2022/1190 changed Article 24(1), and it does not apply yet.
    assertThat(notApplying.at("art_24/par_1")).hasValue(REGULATION_2022_1190);
    assertThat(notApplying.acts().values()).containsOnly(REGULATION_2022_1190);
    assertThat(eIds.stream().filter(eId -> !notApplying.acts().containsKey(eId)).findFirst())
        .hasValueSatisfying(eId -> assertThat(notApplying.at(eId)).isEmpty());
    assertThatIllegalArgumentException().isThrownBy(() -> notApplying.at("art_999"));
  }

  @Test
  void theActsOfEachPairAreInTheOrderOfACallOfItsOwn() {
    var included = VERSIONS.inclusions(act, Language.ENG, Map.of());
    var pairs =
        List.of(
            new TwoVersions(all.getFirst(), all.get(2)), new TwoVersions(all.get(1), all.get(2)));

    var between = CatalogueApis.histories().actsBetween(included, pairs);

    assertThat(between.between(all.getFirst(), all.get(2)))
        .isNotEmpty()
        .containsExactlyElementsOf(VERSIONS.between(included, all.getFirst(), all.get(2)));
    assertThat(between.between(all.get(1), all.get(2)))
        .containsExactlyElementsOf(VERSIONS.between(included, all.get(1), all.get(2)));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> between.between(all.getFirst(), all.get(1)));
  }

  @Test
  void theVersionsComparedNameTheActBetweenThemAndItsFirstText() {
    var only =
        VERSIONS
            .between(VERSIONS.inclusions(act, Language.ENG, Map.of()), all.get(1), all.get(2))
            .getFirst();

    var compared =
        HISTORY
            .versionsCompared(
                act, Language.ENG, all.get(1).date(), all.get(2).date(), only.celex(), Map.of())
            .orElseThrow();

    assertThat(compared.from()).isEqualTo(all.get(1));
    assertThat(compared.to()).isEqualTo(all.get(2));
    assertThat(compared.one()).isEqualTo(only);
    assertThat(compared.start()).isNotNull();
    assertThat(
            HISTORY.versionsCompared(
                act, Language.ENG, all.get(1).date(), all.get(2).date(), null, Map.of()))
        .hasValueSatisfying(each -> assertThat(each.one()).isNull());
  }

  @Test
  void theVersionsComparedAreNoneForAnActThatIsNotBetweenThem() {
    assertThat(
            HISTORY.versionsCompared(
                act,
                Language.ENG,
                all.get(1).date(),
                all.get(2).date(),
                NOT_ASKED.celex(),
                Map.of()))
        .isEmpty();
  }
}
