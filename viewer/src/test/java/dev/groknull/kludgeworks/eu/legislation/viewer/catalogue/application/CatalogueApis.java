// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.RETURNS_DEFAULTS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.withSettings;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CatalogueServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Histories;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Laws;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.Citations;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.DatesOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheLawOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheVersions;
import org.mockito.invocation.InvocationOnMock;

/**
 * Gives a test the catalogue's API for a comparison: the methods that the comparison asks, from the
 * domain services of the catalogue's rule book. Each other method of {@link #histories()} and
 * {@link #laws()} throws {@link UnsupportedOperationException}.
 */
public final class CatalogueApis {
  private static final Histories HISTORIES = refusing(Histories.class);
  private static final Laws LAWS = refusing(Laws.class);

  static {
    answer(HISTORIES, LAWS);
  }

  private CatalogueApis() {}

  /** Returns histories whose methods for a comparison ask the domain services. */
  public static Histories histories() {
    return HISTORIES;
  }

  /** Returns laws whose methods for a comparison ask the domain services. */
  public static Laws laws() {
    return LAWS;
  }

  /** Makes the two mocks ask the domain services in the methods for a comparison. */
  public static void answer(Histories histories, Laws laws) {
    doAnswer(a ->
            CatalogueServices.get(TheHistory.class)
                .amended(
                    a.getArgument(0),
                    a.getArgument(1),
                    a.getArgument(2),
                    a.getArgument(3),
                    a.getArgument(4),
                    a.getArgument(5)))
        .when(histories)
        .amended(any(), any(), any(), any(), any(), any());
    doAnswer(a ->
            CatalogueServices.get(Citations.class)
                .of(a.getArgument(0), a.getArgument(1), a.getArgument(2)))
        .when(histories)
        .cited(any(), any(), anyCollection());
    doAnswer(a ->
            CatalogueServices.get(TheHistory.class)
                .versionsCompared(
                    a.getArgument(0),
                    a.getArgument(1),
                    a.getArgument(2),
                    a.getArgument(3),
                    a.getArgument(4),
                    a.getArgument(5)))
        .when(histories)
        .versions(any(), any(), any(), any(), nullable(String.class), anyMap());
    doAnswer(a ->
            CatalogueServices.get(TheVersions.class).between(a.getArgument(0), a.getArgument(1)))
        .when(histories)
        .actsBetween(any(), anyCollection());
    doAnswer(a ->
            CatalogueServices.get(TheHistory.class).of(a.<Act>getArgument(0), a.getArgument(1)))
        .when(histories)
        .overTime(any(Act.class), any());
    doAnswer(a ->
            CatalogueServices.get(TheHistory.class)
                .wholeActDates(a.getArgument(0), a.getArgument(1)))
        .when(histories)
        .wholeActDates(any(), any());
    doAnswer(a ->
            CatalogueServices.get(TheHistory.class)
                .comparedDays(
                    a.getArgument(0),
                    a.getArgument(1),
                    a.getArgument(2),
                    a.getArgument(3),
                    a.getArgument(4),
                    a.getArgument(5)))
        .when(histories)
        .compared(any(), any(), any(), nullable(String.class), any(), anyMap());
    doAnswer(a ->
            CatalogueServices.get(TheLawOfAnAct.class)
                .of(a.getArgument(0), a.getArgument(1), a.getArgument(2)))
        .when(laws)
        .of(any(), any(), anyMap());
    doAnswer(a -> CatalogueServices.get(TheLawOfAnAct.class).on(a.getArgument(0), a.getArgument(1)))
        .when(laws)
        .onADay(any(), any());
    doAnswer(a ->
            CatalogueServices.get(TheLawOfAnAct.class)
                .notApplyingYet(
                    a.getArgument(0), a.getArgument(1), a.getArgument(2), a.getArgument(3)))
        .when(laws)
        .notApplyingYet(any(), any(), any(), anyCollection());
    doAnswer(a ->
            CatalogueServices.get(DatesOfAnAct.class)
                .applying(a.<Act>getArgument(0).dates(), a.getArgument(1)))
        .when(laws)
        .applying(any(), anySet());
  }

  private static final String TO_STRING = "toString";

  /** Returns a mock that refuses each method that has no answer. It keeps no calls. */
  private static <T> T refusing(Class<T> api) {
    return mock(api, withSettings().stubOnly().defaultAnswer(CatalogueApis::refuse));
  }

  private static Object refuse(InvocationOnMock call) throws Throwable {
    if (TO_STRING.equals(call.getMethod().getName())) {
      return RETURNS_DEFAULTS.answer(call);
    }
    throw new UnsupportedOperationException(call.getMethod().toString());
  }
}
