// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Acts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.OneActCellar;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Texts;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.Kind;
import java.io.UnsupportedEncodingException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * Tests the stream of the preparation that the pages listen to, with the catalogue mocked. The act
 * is the act of {@link OneActCellar}, prepared in English.
 */
@Kind.ControllerIT(PreparationController.class)
@Import(ControllerTesting.class)
class PreparationControllerIT {
  private static final String EVENTS = "/eli/reg_impl/2015/1998/eng/prepare/events";

  @Autowired MockMvcTester mvc;
  @MockitoBean Acts acts;
  @MockitoBean Texts texts;

  @BeforeEach
  void act() {
    when(acts.find(OneActCellar.ELI)).thenReturn(Optional.of(OneActCellar.ACT));
    when(acts.find(OneActCellar.CELEX)).thenReturn(Optional.of(OneActCellar.ACT));
  }

  @Test
  void endsTheStreamOfASettledActWithDone() throws UnsupportedEncodingException {
    var preparing = ControllerTesting.preparing(Language.ENG);
    var built = new LinkedHashMap<>(preparing.texts());
    built.replaceAll((version, text) -> new Text.Ready(new TextId(7)));
    when(texts.preparation(OneActCellar.ACT, Language.ENG))
        .thenReturn(
            new Preparation(
                preparing.act(),
                Language.ENG,
                preparing.started(),
                Instant.parse("2026-11-06T09:00:00Z"),
                built,
                preparing.entries(),
                0));

    var result = mvc.get().uri(EVENTS).exchange();

    assertThat(result).hasStatusOk();
    assertThat(result.getResponse().getContentAsString()).startsWith("event:done\n");
  }

  @Test
  void tellsThePageToRenderWhileTheActIsPrepared() throws UnsupportedEncodingException {
    when(texts.preparation(OneActCellar.ACT, Language.ENG))
        .thenReturn(ControllerTesting.preparing(Language.ENG));

    // The stream stays open, so the request is not waited for.
    var result = mvc.get().uri(EVENTS).asyncExchange();

    assertThat(result.getResponse().getContentAsString())
        .startsWith("event:render\n")
        .doesNotContain("event:done");
  }
}
