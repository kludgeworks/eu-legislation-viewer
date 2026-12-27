// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.content;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static org.assertj.core.api.Assertions.tuple;
import static org.awaitility.Awaitility.await;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outline.Entry;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.Outlines;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.OutlinesVersion;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.TheTagsOfAText;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.TestcontainersConfiguration;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Tests that legal texts are stored through the module's API in Postgres, in a container, and read
 * back. The context has the module content and the modules that it uses.
 */
@ApplicationModuleTest(mode = ApplicationModuleTest.BootstrapMode.ALL_DEPENDENCIES)
@Import(TestcontainersConfiguration.class)
class ContentModuleIT {
  private static final String CELEX = "02015R1998-20260322";
  private static final String SAMPLE = "06.02.1/02015R1998-20260322.xml";
  private static final String NEXT = "06.02.1/02015R1998-20261001.xml";

  @Autowired Content content;
  @Autowired JdbcClient jdbc;
  @Autowired TransactionTemplate transactions;
  @Autowired TheTagsOfAText tagsOfAText;

  @Test
  void storesATextWholeAndReadsItAsTheConverterWroteIt() {
    var text = LegalTexts.sample(SAMPLE);

    var id = content.store(CELEX, Language.ENG, "test", text);

    assertThat(content.read(id)).hasValue(LegalTexts.element(text));
    assertThat(content.contains(id)).isTrue();
    assertThat(content.texts(List.of(CELEX, "02015R1998-20261001"), Language.ENG))
        .containsExactly(entry(CELEX, id));
  }

  @Test
  void writesNothingForATextStoredAlready() {
    var text = LegalTexts.sample(SAMPLE);
    var id = content.store(CELEX, Language.ENG, "test", text);
    var stored = storedAt(id);

    assertThat(content.store(CELEX, Language.ENG, "other", text)).isEqualTo(id);
    assertThat(storedAt(id)).isEqualTo(stored);
  }

  @Test
  void replacesATextStoredAgainWithAnotherContent() {
    var before = content.store(CELEX, Language.ENG, "test", LegalTexts.sample(SAMPLE));

    var after = content.store(CELEX, Language.ENG, "test", LegalTexts.sample(NEXT));

    assertThat(after).isNotEqualTo(before);
    assertThat(content.read(before)).isEmpty();
    assertThat(content.contains(before)).isFalse();
    assertThat(content.read(after)).hasValue(LegalTexts.element(LegalTexts.sample(NEXT)));
    assertThat(content.texts(List.of(CELEX), Language.ENG)).containsExactly(entry(CELEX, after));
  }

  @Test
  void storesATextOnceWhenTwoWritersStoreItFirstAtTheSameTime() throws Exception {
    var celex = "02015R1998-20990101";
    var text = LegalTexts.sample(SAMPLE);
    var stored = new CountDownLatch(1);
    var release = new CountDownLatch(1);
    var first =
        CompletableFuture.supplyAsync(() ->
            transactions.execute(status -> {
              var id = content.store(celex, Language.ENG, "test", text);
              stored.countDown();
              await().until(() -> release.getCount() == 0);
              return id;
            }));
    stored.await();
    var second =
        CompletableFuture.supplyAsync(() -> content.store(celex, Language.ENG, "test", text));
    await().until(this::aWriterWaitsForALock);

    release.countDown();

    assertThat(second.get()).isEqualTo(first.get());
    assertThat(content.texts(List.of(celex), Language.ENG))
        .containsExactly(entry(celex, first.get()));
  }

  @Test
  void keepsTheTextsOfEachLanguageApart() {
    var english = content.store(CELEX, Language.ENG, "test", LegalTexts.sample(SAMPLE));
    var french = content.store(CELEX, Language.FRA, "test", LegalTexts.sample(SAMPLE));

    assertThat(french).isNotEqualTo(english);
    assertThat(content.texts(List.of(CELEX), Language.FRA)).containsExactly(entry(CELEX, french));
  }

  @Test
  void keepsTheOutlineOfATextWhenItStoresIt() {
    var text = LegalTexts.sample(SAMPLE);
    var id = content.store(CELEX, Language.ENG, "test", text);

    var outline = content.outline(id).orElseThrow();

    assertThat(outline).isEqualTo(Outlines.of(LegalTexts.element(text)));
    assertThat(outline.entries())
        .extracting(Entry::eId, Entry::kind, Entry::num)
        .containsExactly(
            tuple("art_1", "article", "Article 1"),
            tuple("art_2", "article", "Article 2"),
            tuple("art_3", "article", "Article 3"),
            tuple("anx", "annex", "ANNEX"));
    var annex = outline.entries().getLast();
    assertThat(annex.entries()).hasSize(12);
    var airportSecurity = annex.entries().getFirst();
    assertThat(airportSecurity)
        .extracting(Entry::eId, Entry::num, Entry::heading)
        .containsExactly("anx/pnt_1", "1.", "AIRPORT SECURITY");
    assertThat(airportSecurity.entries().get(1).entries())
        .extracting(Entry::eId, Entry::heading)
        .containsExactly(
            tuple("anx/pnt_1.1.1", "Boundaries"),
            tuple("anx/pnt_1.1.2", "Security restricted areas"),
            tuple("anx/pnt_1.1.3", "Critical parts of security restricted areas"));
    assertThat(all(outline.entries())).hasSize(341);
  }

  @Test
  void keepsTheTagsOfTheTextWhenItStoresIt() {
    var text = LegalTexts.sample(SAMPLE);
    var id = content.store(CELEX, Language.ENG, "test", text);

    var tags = content.tags(id).orElseThrow();
    assertThat(tags).isEqualTo(tagsOfAText.of(LegalTexts.element(text)));
    assertThat(tags.occurrences())
        .hasSize(435)
        .containsEntry(
            "anx/pnt_6.8.3.1",
            List.of(
                new Tag("32017R0815", Modification.REPLACED, Tag.On.WHOLE),
                new Tag("32022R1174", Modification.DELETED, Tag.On.PART)))
        .doesNotContainKey("art_1");
    assertThat(tags.deletedOccurrences())
        .containsEntry(
            "anx/pnt_6.1.3", List.of(new Tag("32019R0103", Modification.DELETED, Tag.On.WHOLE)));
  }

  @Test
  void keepsTheOutlineAndTheTagsAsOneJsonObject() {
    var id = content.store(CELEX, Language.ENG, "test", LegalTexts.sample(SAMPLE));

    assertThat(
            jdbc.sql("select jsonb_object_keys(outline) from text where id = ?")
                .param(id.value())
                .query(String.class)
                .list())
        .containsExactlyInAnyOrder("rules", "entries", "eIds", "live", "tags");
  }

  @Test
  void readsTheOutlineAndTheTagsOfAnOutlineKeptAsOneJsonObject() {
    // A language that no other test stores, so that no outline of it is cached
    var id = content.store(CELEX, Language.DEU, "test", LegalTexts.sample(SAMPLE));
    jdbc.sql(
            """
            update text set outline = jsonb_build_object(
              'rules', ?,
              'entries', '[{"eId": "art_1", "kind": "article", "num": "Article 1",
                "heading": "Objectives", "entries": []}]'::jsonb,
              'eIds', '["art_1", "anx/pnt_6.1.3"]'::jsonb,
              'live', '["art_1"]'::jsonb,
              'tags', '{"occurrences": {"art_1": [{"act": "32017R0815",
                  "modification": "REPLACED", "on": "WHOLE"}]},
                "deletedOccurrences": {"anx/pnt_6.1.3": [{"act": "32019R0103",
                  "modification": "DELETED", "on": "WHOLE"}]},
                "title": [], "elsewhere": [],
                "tags": {"art_1": {"tags": [{"act": "32017R0815",
                  "modification": "REPLACED", "on": "WHOLE"}], "takenFrom": null},
                  "art_1/pnt_a": {"tags": [{"act": "32017R0815",
                  "modification": "REPLACED", "on": "WHOLE"}], "takenFrom": "art_1"}},
                "outsideTables": {"art_1": {"tags": [{"act": "32017R0815",
                  "modification": "REPLACED", "on": "WHOLE"}], "takenFrom": null},
                  "art_1/pnt_a": {"tags": [{"act": "32017R0815",
                  "modification": "REPLACED", "on": "WHOLE"}], "takenFrom": "art_1"}}}'::jsonb)
            where id = ?
            """)
        .param(OutlinesVersion.value())
        .param(id.value())
        .update();

    assertThat(content.outline(id))
        .hasValue(
            new Outline(
                List.of(new Entry("art_1", "article", "Article 1", "Objectives", List.of())),
                List.of("art_1", "anx/pnt_6.1.3"),
                Set.of("art_1")));
    var replaced = new Tag("32017R0815", Modification.REPLACED, Tag.On.WHOLE);
    assertThat(content.tags(id))
        .hasValue(
            new Tagging(
                Map.of("art_1", List.of(replaced)),
                Map.of(
                    "anx/pnt_6.1.3",
                    List.of(new Tag("32019R0103", Modification.DELETED, Tag.On.WHOLE))),
                List.of(),
                List.of(),
                Map.of(
                    "art_1",
                    new Tagging.TagsOf(List.of(replaced), null),
                    "art_1/pnt_a",
                    new Tagging.TagsOf(List.of(replaced), "art_1")),
                Map.of(
                    "art_1",
                    new Tagging.TagsOf(List.of(replaced), null),
                    "art_1/pnt_a",
                    new Tagging.TagsOf(List.of(replaced), "art_1"))));
  }

  @Test
  void outlinesATextThatOtherOutlineRulesOutlinedAgainAndKeepsTheNewOutline() {
    var text = LegalTexts.sample(SAMPLE);
    // A language that no other test stores, so that no outline of it is cached
    var id = content.store(CELEX, Language.ITA, "test", text);
    jdbc.sql(
            "update text set outline = outline - 'tags' - 'live'"
                + " || '{\"rules\": \"older\"}' where id = ?")
        .param(id.value())
        .update();

    assertThat(content.outline(id)).hasValue(Outlines.of(LegalTexts.element(text)));
    assertThat(content.tags(id)).hasValue(tagsOfAText.of(LegalTexts.element(text)));
    assertThat(
            jdbc.sql("select outline ->> 'rules' from text where id = ?")
                .param(id.value())
                .query(String.class)
                .single())
        .isEqualTo(OutlinesVersion.value());
  }

  @Test
  void givesATextAndOneOfItsOccurrencesInThePublicModel() {
    var id = content.store(CELEX, Language.ENG, "test", LegalTexts.sample(SAMPLE));

    assertThat(content.publicText(id).orElseThrow().annexes()).isNotEmpty();
    var occurrence = content.publicOccurrence(id, "anx/pnt_1.1.1").orElseThrow().occurrence();
    assertThat(occurrence.eId()).isEqualTo("anx/pnt_1.1.1");
    assertThat(occurrence.heading())
        .isNotNull()
        .extracting(PublicText.Inline::text)
        .isEqualTo("Boundaries");
    assertThat(content.publicOccurrence(id, "art_99")).isEmpty();
  }

  @Test
  void readsNothingWhereNothingIsStored() {
    var none = new TextId(-1);

    assertThat(content.read(none)).isEmpty();
    assertThat(content.publicText(none)).isEmpty();
    assertThat(content.publicOccurrence(none, "art_1")).isEmpty();
    assertThat(content.outline(none)).isEmpty();
    assertThat(content.contains(none)).isFalse();
  }

  /** The entries and all the entries under them. */
  private static List<Entry> all(List<Entry> entries) {
    return entries.stream()
        .flatMap(entry -> Stream.concat(Stream.of(entry), all(entry.entries()).stream()))
        .toList();
  }

  /** Whether a session of the database waits for a lock that another one holds. */
  private boolean aWriterWaitsForALock() {
    return jdbc.sql("select exists (select from pg_stat_activity where wait_event_type = 'Lock')")
        .query(Boolean.class)
        .single();
  }

  private Instant storedAt(TextId id) {
    return jdbc.sql("select stored_at from text where id = ?")
        .param(id.value())
        .query(Timestamp.class)
        .single()
        .toInstant();
  }
}
