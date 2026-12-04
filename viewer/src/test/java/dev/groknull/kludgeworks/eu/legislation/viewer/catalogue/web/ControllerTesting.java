// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.OneActCellar;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import gg.jte.generated.precompiled.StaticTemplates;
import gg.jte.generated.precompiled.Templates;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

/**
 * Gives a controller test of an act's pages, with {@code @WebMvcTest}, what it needs beside the
 * controller and its mocked modules. That is the templates of the pages, as the app has them, and
 * the open streams of the pages. In the app, {@code PagesConfiguration} gives the templates, but
 * the test slice leaves them out, and it leaves out each component. The tests of the catalogue's
 * pages use it.
 */
@TestConfiguration(proxyBeanMethods = false)
@Import({CataloguedTesting.class, OpenStreams.class})
public class ControllerTesting {
  @Bean
  Templates templates() {
    return new StaticTemplates();
  }

  /**
   * The act of {@link OneActCellar} while it is prepared in {@code language}. None of its texts is
   * built yet.
   */
  public static Preparation preparing(Language language) {
    var texts = new LinkedHashMap<Version, Text>();
    OneActCellar.ACT
        .timeline()
        .versions()
        .forEach(version -> texts.put(version, new Text.Waiting(0)));
    return new Preparation(
        OneActCellar.CELEX,
        language,
        Instant.parse("2026-11-06T08:00:00Z"),
        null,
        texts,
        List.of(),
        0);
  }
}
