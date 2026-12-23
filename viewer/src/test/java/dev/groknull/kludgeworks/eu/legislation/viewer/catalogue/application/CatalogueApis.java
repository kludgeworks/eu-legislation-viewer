// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.doAnswer;

import dev.groknull.kludgeworks.eu.legislation.viewer.RuleBooks;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ChangeOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Citations;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.DatesOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Histories;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Inclusions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.LawOverTime;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Laws;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheLawOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Timeline;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import org.mockito.invocation.InvocationOnMock;

/**
 * Gives a test the catalogue's API for a comparison: the methods that the comparison asks, from the
 * domain services of the catalogue's rule book. Each other method throws {@link
 * UnsupportedOperationException}.
 */
public final class CatalogueApis {
  private CatalogueApis() {}

  /** Returns histories whose methods for a comparison ask the domain services. */
  public static Histories histories() {
    return proxy(Histories.class);
  }

  /** Returns laws whose methods for a comparison ask the domain services. */
  public static Laws laws() {
    return proxy(Laws.class);
  }

  /** Makes the two mocks answer the methods for a comparison as {@link #histories()} does. */
  public static void answer(Histories histories, Laws laws) {
    doAnswer(CatalogueApis::delegate)
        .when(histories)
        .amended(any(), any(), any(), any(), any(), any());
    doAnswer(CatalogueApis::delegate).when(histories).cited(any(), any(), anyCollection());
    doAnswer(CatalogueApis::delegate)
        .when(histories)
        .versions(any(), any(), any(), any(), nullable(String.class), anyMap());
    doAnswer(CatalogueApis::delegate).when(histories).actsBetween(any(), anyCollection());
    doAnswer(CatalogueApis::delegate).when(laws).onADay(any(), any());
    doAnswer(CatalogueApis::delegate)
        .when(laws)
        .notApplyingYet(any(), any(), any(), anyCollection());
    doAnswer(CatalogueApis::delegate).when(laws).applying(any(), anySet());
  }

  private static Object delegate(InvocationOnMock invocation) throws Throwable {
    return Answers.INSTANCE.invoke(
        invocation.getMock(), invocation.getMethod(), invocation.getArguments());
  }

  private static <T> T proxy(Class<T> api) {
    return api.cast(
        Proxy.newProxyInstance(api.getClassLoader(), new Class<?>[] {api}, Answers.INSTANCE));
  }

  /** Answers the methods for a comparison by their names, which no other method of the API has. */
  @SuppressWarnings("unchecked")
  private enum Answers implements InvocationHandler {
    INSTANCE;

    @Override
    public Object invoke(Object proxy, Method method, Object[] a) {
      return switch (method.getName()) {
        case "amended" ->
            RuleBooks.catalogue(TheHistory.class)
                .amended(
                    (Act) a[0],
                    (Version) a[1],
                    (Version) a[2],
                    (TextTags) a[3],
                    (TextTags) a[4],
                    (Language) a[5]);
        case "cited" ->
            RuleBooks.catalogue(Citations.class)
                .of((Act) a[0], (Language) a[1], (Collection<ActIdentifier>) a[2]);
        case "versions" ->
            RuleBooks.catalogue(TheHistory.class)
                .versionsCompared(
                    (Act) a[0],
                    (Language) a[1],
                    (LocalDate) a[2],
                    (LocalDate) a[3],
                    (String) a[4],
                    (Map<Version, TextTags>) a[5]);
        case "actsBetween" ->
            RuleBooks.catalogue(TheVersions.class)
                .between((Inclusions) a[0], (Collection<Timeline.TwoVersions>) a[1]);
        case "onADay" ->
            RuleBooks.catalogue(TheLawOfAnAct.class).on((LawOverTime) a[0], (LocalDate) a[1]);
        case "notApplyingYet" ->
            RuleBooks.catalogue(TheLawOfAnAct.class)
                .notApplyingYet(
                    (LawOverTime) a[0],
                    (Version) a[1],
                    (LocalDate) a[2],
                    (Collection<String>) a[3]);
        case "applying" ->
            RuleBooks.catalogue(DatesOfAnAct.class)
                .applying(((Act) a[0]).dates(), (Set<ChangeOfAnAct>) a[1]);
        case "toString" -> "the catalogue's API for a comparison";
        case "hashCode" -> System.identityHashCode(proxy);
        case "equals" -> proxy == a[0];
        default -> throw new UnsupportedOperationException(method.getName());
      };
    }
  }
}
