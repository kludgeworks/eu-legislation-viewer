// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.doAnswer;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CatalogueServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Histories;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Laws;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.Citations;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.DatesOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheLawOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheVersions;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Map;
import java.util.function.Function;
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
    doAnswer(CatalogueApis::delegate).when(histories).overTime(any(Act.class), any());
    doAnswer(CatalogueApis::delegate)
        .when(histories)
        .compared(any(), any(), any(), nullable(String.class), any(), anyMap());
    doAnswer(CatalogueApis::delegate).when(laws).of(any(), any(), anyMap());
    doAnswer(CatalogueApis::delegate).when(laws).onADay(any(), any());
    doAnswer(CatalogueApis::delegate)
        .when(laws)
        .notApplyingYet(any(), any(), any(), anyCollection());
    doAnswer(CatalogueApis::delegate).when(laws).applying(any(), anySet());
  }

  private static Object delegate(InvocationOnMock invocation) throws Throwable {
    return invoke(invocation.getMock(), invocation.getMethod(), invocation.getArguments());
  }

  private static <T> T proxy(Class<T> api) {
    return api.cast(
        Proxy.newProxyInstance(api.getClassLoader(), new Class<?>[] {api}, CatalogueApis::invoke));
  }

  private static Object invoke(Object proxy, Method method, Object[] a) {
    return switch (method.getName()) {
      case "toString" -> "the catalogue's API for a comparison";
      case "hashCode" -> System.identityHashCode(proxy);
      case "equals" -> System.identityHashCode(proxy) == System.identityHashCode(a[0]);
      default -> {
        var answer = ANSWERS.get(name(method));
        if (answer == null) {
          throw new UnsupportedOperationException(method.getName());
        }
        yield answer.apply(new Arguments(a));
      }
    };
  }

  /**
   * Returns the name of {@code method}. The name says more when the API has two methods of that
   * name: for {@code of} its interface, and for {@code overTime} that it takes an identifier.
   */
  private static String name(Method method) {
    var name = method.getName();
    return switch (name) {
      case "of" -> method.getDeclaringClass().getSimpleName() + ".of";
      case "overTime" ->
          method.getParameterTypes()[0] == Act.class ? name : name + " by identifier";
      default -> name;
    };
  }

  /** The answers to the methods for a comparison, by their names ({@link #name}). */
  private static final Map<String, Function<Arguments, Object>> ANSWERS =
      Map.of(
          "amended",
          a ->
              CatalogueServices.get(TheHistory.class)
                  .amended(a.at(0), a.at(1), a.at(2), a.at(3), a.at(4), a.at(5)),
          "cited",
          a -> CatalogueServices.get(Citations.class).of(a.at(0), a.at(1), a.at(2)),
          "versions",
          a ->
              CatalogueServices.get(TheHistory.class)
                  .versionsCompared(a.at(0), a.at(1), a.at(2), a.at(3), a.at(4), a.at(5)),
          "actsBetween",
          a -> CatalogueServices.get(TheVersions.class).between(a.at(0), a.at(1)),
          "overTime",
          a -> CatalogueServices.get(TheHistory.class).of(a.<Act>at(0), a.at(1)),
          "compared",
          a ->
              CatalogueServices.get(TheHistory.class)
                  .comparedDays(a.at(0), a.at(1), a.at(2), a.at(3), a.at(4), a.at(5)),
          "Laws.of",
          a -> CatalogueServices.get(TheLawOfAnAct.class).of(a.at(0), a.at(1), a.at(2)),
          "onADay",
          a -> CatalogueServices.get(TheLawOfAnAct.class).on(a.at(0), a.at(1)),
          "notApplyingYet",
          a ->
              CatalogueServices.get(TheLawOfAnAct.class)
                  .notApplyingYet(a.at(0), a.at(1), a.at(2), a.at(3)),
          "applying",
          a -> CatalogueServices.get(DatesOfAnAct.class).applying(a.<Act>at(0).dates(), a.at(1)));

  /** The arguments of a call, each of the type of its parameter. */
  private record Arguments(Object[] values) {
    @SuppressWarnings({"unchecked", "TypeParameterUnusedInFormals"})
    <T> T at(int index) {
      return (T) values[index];
    }
  }
}
