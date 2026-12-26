// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CatalogueServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Divergence;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.LawOnADay;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.SampleTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheLaw;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.Citations;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheLawOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.ApiLawController.DivergenceModel;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.ApiLawController.LawModel;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.ApiLawController.PlaceModel;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Tests that the API gives each fact that the Read page shows where the text is not the law on the
 * day. The Read page reads these facts from {@link LawOnADay}: the divergences, and the deferred
 * application of the act itself. The resource "The law on a day" gives the same facts for each
 * language. The test makes the answer of the API from the law that the page reads, and looks for
 * each fact in it. The texts are those that the converter builds from its samples ({@link
 * SampleTexts}), because a prospective amendment shows only in a built text.
 *
 * <p>The version of the day and the acts that made it are in the resource of the version, which the
 * answer has in {@code _embedded}.
 */
class ReadParityTest {
  private static final TheLawOfAnAct LAW = CatalogueServices.get(TheLawOfAnAct.class);
  private static final TheVersions VERSIONS = CatalogueServices.get(TheVersions.class);
  private static final Citations CITATIONS = CatalogueServices.get(Citations.class);

  /** A real act on a real day, with what the Read page reads for it in English. */
  record OnADay(Act act, LawOnADay law) {
    @Override
    public String toString() {
      return CITATIONS.cited(act.id()) + " on " + law.day();
    }
  }

  static Stream<OnADay> days() {
    return Stream.of(
        onADay("32015R1998", LocalDate.of(2017, 6, 3)),
        onADay("32008R0767", LocalDate.of(2018, 1, 1)),
        onADay("32018R1862", LocalDate.of(2022, 8, 1)),
        onADay("32016R0679", LocalDate.of(2017, 1, 1)),
        onADay("32015R1998", LocalDate.of(2022, 2, 14)));
  }

  @Test
  void theDaysHaveEachKindOfFact() {
    var laws = days().map(OnADay::law).toList();

    assertThat(laws.stream().flatMap(law -> law.divergences().stream()).map(Divergence::kind))
        .contains(Divergence.Kind.PENDING, Divergence.Kind.PROSPECTIVE, Divergence.Kind.UNDATED);
    assertThat(laws).anyMatch(law -> law.deferredApplication() != null);
  }

  @ParameterizedTest
  @MethodSource("days")
  void theApiGivesEachDivergenceThatThePageShows(OnADay on) {
    var given = model(on).divergences();

    assertThat(given).hasSameSizeAs(on.law().divergences());
    for (var divergence : on.law().divergences()) {
      var included = divergence.included();
      assertThat(given)
          .as("%s of %s", divergence.kind(), divergence.act())
          .contains(
              new DivergenceModel(
                  ApiActResources.code(divergence.kind().name()),
                  divergence.act().celex(),
                  CITATIONS.cited(on.act(), divergence.act()),
                  divergence.applicationDate().orElse(null),
                  divergence.applies().clause().text(),
                  included == null ? null : ApiActResources.key(included),
                  divergence.places().stream()
                      .map(place -> new PlaceModel(place.location().code(), place.place().words()))
                      .distinct()
                      .toList(),
                  List.of("eng")));
    }
  }

  @ParameterizedTest
  @MethodSource("days")
  void theApiGivesTheDeferredApplicationThatThePageShows(OnADay on) {
    var deferred = on.law().deferredApplication();
    var given = model(on).deferredApplication();

    if (deferred == null) {
      assertThat(given).isNull();
      return;
    }
    assertThat(given).isNotNull();
    assertThat(given.inFull()).isEqualTo(ApiActResources.DateModel.of(deferred.inFull()));
    assertThat(given.partial()).isEqualTo(deferred.partial());
  }

  /** Returns the answer of the API for the law that the page reads, in English. */
  private static LawModel model(OnADay on) {
    var law = on.law();
    var deferred = law.deferredApplication();
    return LawModelAssembler.model(
        new TheLaw(
            on.act(),
            law.day(),
            VERSIONS.allApplicableOn(on.act().timeline(), law.day()),
            null,
            deferred == null ? null : new TheLaw.Deferred(deferred, List.of(Language.ENG)),
            law.divergences().stream()
                .map(each -> new TheLaw.Diverged(each, List.of(Language.ENG)))
                .toList(),
            law.provisional()),
        CITATIONS.of(
            on.act(), Language.ENG, law.divergences().stream().map(Divergence::act).toList()));
  }

  private static OnADay onADay(String celex, LocalDate day) {
    var act = RecordedActs.act(new ActIdentifier(celex));
    return new OnADay(act, LAW.on(LAW.of(act, Language.ENG, SampleTexts.of(act, null)), day));
  }
}
