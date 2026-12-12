// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.browser;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.PlaywrightException;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.ActStore;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Content;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.nio.file.Path;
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
  ApplicationRunner sampleAct(ActStore acts, Content content) {
    return args -> {
      var act = RecordedActs.act(new ActIdentifier("32015R1998"));
      acts.add(act);
      var versions =
          act.timeline().versions().stream().map(Version::celex).collect(Collectors.toSet());
      LegalTexts.samples()
          .forEach(path -> {
            var name = Path.of(path).getFileName().toString();
            var celex = name.substring(0, name.length() - ".xml".length());
            if (versions.contains(celex)) {
              content.store(celex, Language.ENG, "test", LegalTexts.sample(path));
            }
          });
    };
  }
}
