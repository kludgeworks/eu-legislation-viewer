// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.browser;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.PlaywrightException;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Timeline;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.ActStore;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.TextProgressStore;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Content;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.nio.file.Path;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.web.client.RestClient;

@TestConfiguration(proxyBeanMethods = false)
class BrowserConfiguration {
  @Bean(destroyMethod = "close")
  Playwright playwright() {
    return Playwright.create();
  }

  @Bean(destroyMethod = "close")
  Browser chromium(Playwright playwright) {
    try {
      return playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(true));
    } catch (PlaywrightException e) {
      throw new IllegalStateException(
          "Chromium could not start. Run: bazel run //viewer:playwright -- install --only-shell"
              + " chromium",
          e);
    }
  }

  @Bean
  @Primary
  @Qualifier("cellarRestClient")
  RestClient offlineCellar() {
    return RestClient.builder()
        .requestInterceptor((request, body, execution) -> {
          throw new AssertionError("Unexpected Cellar request: " + request.getURI());
        })
        .build();
  }

  @Bean
  ApplicationRunner sampleAct(ActStore acts, Content content, TextProgressStore progress) {
    return args -> {
      var act = RecordedActs.act(new ActIdentifier("32015R1998"));
      var samples =
          LegalTexts.samples()
              .collect(
                  Collectors.toMap(
                      path -> Path.of(path).getFileName().toString(),
                      Function.identity(),
                      (first, _) -> first));
      // The offline catalogue advertises the versions whose texts the browser can read.
      var versions =
          act.versions(Language.ENG).stream()
              .filter(version -> samples.containsKey(version.celex() + ".xml"))
              .toList();
      acts.add(
          new Act(
              act.id(),
              act.eli(),
              act.type(),
              act.titles(),
              act.dateOfDocument(),
              act.inForce(),
              act.endOfValidity(),
              act.repealedBy(),
              new Timeline(versions),
              act.dates(),
              act.amendments(),
              act.publications()));
      for (var version : versions) {
        var path = Objects.requireNonNull(samples.get(version.celex() + ".xml"));
        content.store(version.celex(), Language.ENG, "test", LegalTexts.sample(path));
        progress.keep(version.celex(), Language.ENG);
      }
    };
  }
}
