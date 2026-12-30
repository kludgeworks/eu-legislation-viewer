// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.catalogue.web;

import dev.kludgeworks.eulaw.catalogue.Act;
import dev.kludgeworks.eulaw.catalogue.ActIdentifier;
import dev.kludgeworks.eulaw.catalogue.Acts;
import dev.kludgeworks.eulaw.catalogue.CatalogueServices;
import dev.kludgeworks.eulaw.catalogue.Eli;
import dev.kludgeworks.eulaw.catalogue.Lookups;
import dev.kludgeworks.eulaw.catalogue.model.Citations;
import dev.kludgeworks.eulaw.catalogue.model.DatesOfAnAct;
import dev.kludgeworks.eulaw.catalogue.model.PlacesOfAText;
import dev.kludgeworks.eulaw.catalogue.model.TheHistory;
import dev.kludgeworks.eulaw.catalogue.model.TheLawOfAnAct;
import dev.kludgeworks.eulaw.catalogue.model.TheVersions;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * Gives a controller test, with {@code @WebMvcTest}, how its controller gets an act ({@link
 * Catalogued}). The test mocks {@link Acts}. Each lookup is done at once, with what the mock finds
 * or throws: the test slice has no background lookup.
 */
@TestConfiguration(proxyBeanMethods = false)
public class CataloguedTesting {

  /** The citations of acts, from the rule book of the catalogue: the test slice has no rules. */
  @Bean
  Citations citations() {
    return CatalogueServices.get(Citations.class);
  }

  /** The dates of an act, from the rule book of the catalogue: the test slice has no rules. */
  @Bean
  DatesOfAnAct datesOfAnAct() {
    return CatalogueServices.get(DatesOfAnAct.class);
  }

  /**
   * The places of the changes in a text, from the rule book of the catalogue: the test slice has no
   * rules.
   */
  @Bean
  PlacesOfAText placesOfAText() {
    return CatalogueServices.get(PlacesOfAText.class);
  }

  /** The history of an act, from the rule book of the catalogue: the test slice has no rules. */
  @Bean
  TheHistory theHistory() {
    return CatalogueServices.get(TheHistory.class);
  }

  /**
   * The text and the law of an act, from the rule book of the catalogue: the test slice has no
   * rules.
   */
  @Bean
  TheLawOfAnAct theLawOfAnAct() {
    return CatalogueServices.get(TheLawOfAnAct.class);
  }

  /** The versions of an act, from the rule book of the catalogue: the test slice has no rules. */
  @Bean
  TheVersions theVersions() {
    return CatalogueServices.get(TheVersions.class);
  }

  /** The lookups, from the mocked acts. A test of a page that shows no act mocks none. */
  @Bean
  Lookups lookups(ObjectProvider<Acts> acts) {
    return new Lookups() {
      @Override
      public CompletableFuture<Optional<Act>> lookUp(Eli eli) {
        return CompletableFuture.supplyAsync(() -> acts.getObject().find(eli), Runnable::run);
      }

      @Override
      public CompletableFuture<Optional<Act>> lookUp(ActIdentifier id) {
        return CompletableFuture.supplyAsync(() -> acts.getObject().find(id), Runnable::run);
      }

      @Override
      public CompletableFuture<Optional<Act>> lookUpByVersion(String celex) {
        return CompletableFuture.supplyAsync(
            () -> acts.getObject().findByVersion(celex), Runnable::run);
      }
    };
  }

  @Bean
  Catalogued catalogued(Lookups lookups) {
    return new Catalogued(lookups);
  }
}
