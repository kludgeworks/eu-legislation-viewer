// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CatalogueServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ChangeOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.OneActCellar;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Texts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.DatesOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheLawOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Tests giving the law of an act over time and on a day through {@link LawService}. */
class LawServiceTest {

  private final FakeTexts texts = new FakeTexts();
  private final LawService service =
      new LawService(
          texts,
          CatalogueServices.get(DatesOfAnAct.class),
          CatalogueServices.get(TheLawOfAnAct.class),
          CatalogueServices.get(TheVersions.class));

  @Test
  void answersEmptyWhenNoVersionApplies() {
    var law = service.on(OneActCellar.ACT, LocalDate.of(2015, 11, 10));

    assertThat(law).isEmpty();
  }

  @Test
  void answersTheLawOnADayWithApplyingVersionsAndUntil() {
    var day = LocalDate.of(2022, 2, 14);

    var law = service.on(OneActCellar.ACT, day);

    assertThat(law).isPresent();
    assertThat(law.orElseThrow().day()).isEqualTo(day);
    assertThat(law.orElseThrow().until()).isEqualTo(LocalDate.of(2026, 3, 22));
    assertThat(law.orElseThrow().applying()).isNotEmpty();
    assertThat(law.orElseThrow().deferred()).isNull();
  }

  @Test
  void asksTheDomainServicesForAComparison() {
    var act = OneActCellar.ACT;
    var day = LocalDate.of(2022, 2, 14);
    var law = CatalogueServices.get(TheLawOfAnAct.class).of(act, Language.ENG, Map.of());
    var version = act.timeline().versions().getLast();
    var changes = Set.of(new ChangeOfAnAct(act.id(), Set.of()));

    assertThat(service.onADay(law, day)).isEqualTo(CatalogueApis.laws().onADay(law, day));
    assertThat(service.notApplyingYet(law, version, day, List.of("art_1")))
        .isEqualTo(CatalogueApis.laws().notApplyingYet(law, version, day, List.of("art_1")));
    assertThat(service.applying(act, changes))
        .isEqualTo(CatalogueApis.laws().applying(act, changes));
  }

  private static final class FakeTexts implements Texts {
    final Map<Version, TextTags> heldTags = Map.of();

    @Override
    public Preparation prepare(Act act, Language language) {
      return preparation(act, language);
    }

    @Override
    public void retry(Act act, Language language) {}

    @Override
    public Preparation preparation(Act act, Language language) {
      return new Preparation(
          act.id(), language, Instant.EPOCH, Instant.EPOCH, new LinkedHashMap<>(), List.of(), 0);
    }

    @Override
    public Map<Version, TextTags> tags(Preparation preparation) {
      return heldTags;
    }
  }
}
