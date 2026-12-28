// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Acts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.OneActCellar;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.TextProgressStore;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Content;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.Failure;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.Kind;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

/**
 * Tests the store of how far each text is, on Postgres in a container. A text is a version of the
 * act of {@link OneActCellar} in one language.
 */
@Kind.AdapterIT
@Import(OneActCellar.class)
class TextProgressStoreAdapterIT {
  @Autowired TextProgressStore progress;
  @Autowired Acts acts;
  @Autowired Content content;

  @Test
  void movesATextOnOnlyAsItsEventsArriveInAnyOrder() {
    var celex = acts.find(OneActCellar.CELEX).orElseThrow().timeline().versions().get(1).celex();
    // No other test prepares this language.
    var language = Language.DEU;
    progress.queue(List.of(celex), language);

    assertThat(progress.start(celex, language, 1)).isTrue();
    assertThat(progress.defer(celex, language, 1)).isTrue();
    // The start of the first attempt arrives again, late.
    assertThat(progress.start(celex, language, 1)).isFalse();
    assertThat(text(celex, language)).isEqualTo(new Text.Waiting(1));
    // The deferral of the second attempt arrives before its start.
    assertThat(progress.defer(celex, language, 2)).isTrue();
    assertThat(progress.start(celex, language, 2)).isFalse();
    assertThat(progress.start(celex, language, 3)).isTrue();
    assertThat(text(celex, language)).isEqualTo(new Text.Converting(3));

    var stored =
        content.store(
            celex, language, "test", LegalTexts.sample("06.02.1/02015R1998-20260322.xml"));
    assertThat(progress.keep(celex, language)).isTrue();
    assertThat(progress.keep(celex, language)).isFalse();
    assertThat(progress.defer(celex, language, 3)).isFalse();
    assertThat(progress.start(celex, language, 4)).isFalse();
    assertThat(progress.fail(celex, language, Failure.ERROR, null)).isFalse();
    assertThat(text(celex, language)).isEqualTo(new Text.Ready(stored));
  }

  private Text text(String celex, Language language) {
    var celexes = List.of(celex);
    return Objects.requireNonNull(
        progress.texts(celexes, language, content.texts(celexes, language)).get(celex));
  }
}
