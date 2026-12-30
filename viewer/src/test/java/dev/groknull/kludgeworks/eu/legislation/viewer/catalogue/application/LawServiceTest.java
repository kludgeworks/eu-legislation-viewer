// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CatalogueServices;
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
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Tests that {@link LawService} gives no law on a day that no version covers. CatalogueModuleIT
 * tests the other answers through the API of the module.
 */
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

  private static final class FakeTexts implements Texts {
    final Map<Version, TextTags> heldTags = Map.of();

    @Override
    public Preparation prepare(Act act, Language language) {
      return preparation(act, language);
    }

    @Override
    public void retry(Act act, Language language) {
      // no test retries through this stub
    }

    @Override
    public Preparation preparation(Act act, Language language) {
      return new Preparation(
          act.id(), language, Instant.EPOCH, Instant.EPOCH, new LinkedHashMap<>(), 0);
    }

    @Override
    public Map<Version, TextTags> tags(Preparation preparation) {
      return heldTags;
    }
  }
}
