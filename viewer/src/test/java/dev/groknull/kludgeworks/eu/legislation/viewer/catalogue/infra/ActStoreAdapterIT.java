// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Eli;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.OneActCellar;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Timeline;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.ActStore;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.ChangeStore;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.WaitingRefresh;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.Kind;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jooq.DSLContext;
import org.jooq.impl.DSL;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import tools.jackson.databind.json.JsonMapper;

/**
 * Tests the migration that copies each act of the old tables into {@code catalogued_act}, on
 * Postgres in a container. The test fills the old tables with a recorded act that has every kind of
 * row, runs the copy statement of the migration, and reads the act back. The transaction of the
 * test is rolled back.
 */
@Kind.AdapterIT
@Import(OneActCellar.class)
@Transactional
class ActStoreAdapterIT {
  private static final Instant SEEN = Instant.parse("2026-11-12T10:00:00.123456Z");

  private static final JsonMapper MAPPER = JsonMapper.builder().build();

  @Autowired ActStore store;
  @Autowired ChangeStore changes;
  @Autowired DSLContext db;

  @Test
  void theMigrationCopiesAnActWithEveryKindOfRow() throws IOException {
    var act = everyKind(RecordedActs.act(new ActIdentifier("32015R1998")));
    assertThat(act.titles()).isNotEmpty();
    assertThat(act.dates().own()).isNotEmpty();
    assertThat(act.dates().amending()).isNotEmpty();
    assertThat(act.amendments()).isNotEmpty();
    assertThat(act.publications().values())
        .anySatisfy(each -> assertThat(each.journal()).isNotNull())
        .anySatisfy(each -> assertThat(each.titles()).isNotEmpty());
    var gone = act.timeline().versions().getLast().celex();
    db.execute("truncate act, catalogued_act cascade");
    fillOldTables(act, gone);

    db.execute(copyStatement());

    assertThat(store.find(act.id())).hasValue(act);
    assertThat(store.findByVersion(gone)).hasValue(act);
    assertThat(store.held(List.of(gone, "nothing")))
        .containsExactlyInAnyOrderEntriesOf(Map.of(gone, act.id()));
    assertThat(store.missing(act.id())).containsExactlyInAnyOrderEntriesOf(Map.of(gone, SEEN));
    assertThat(changes.due(SEEN))
        .containsExactly(new WaitingRefresh(act.id(), SEEN, SEEN, SEEN, SEEN));
  }

  /** Returns {@code act} with a repeal, an end of validity and a Formex, which it lacks. */
  private static Act everyKind(Act act) {
    var versions = new ArrayList<>(act.timeline().versions());
    var first = versions.getFirst();
    versions.set(
        0,
        new Version(
            first.kind(),
            first.date(),
            first.celex(),
            first.interim(),
            first.integrates(),
            first.languages(),
            Map.of(Language.ENG, new Version.Formex("fixity", SEEN))));
    return new Act(
        act.id(),
        act.eli(),
        act.type(),
        act.titles(),
        act.dateOfDocument(),
        false,
        LocalDate.of(2030, 1, 1),
        List.of(new ActIdentifier("32030R0001")),
        new Timeline(versions),
        act.dates(),
        act.amendments(),
        act.publications());
  }

  private static String copyStatement() throws IOException {
    var found =
        new PathMatchingResourcePatternResolver()
            .getResources("classpath*:db/migration/catalogue/*__catalogue_act_as_one_document.sql");
    var sql = found[0].getContentAsString(StandardCharsets.UTF_8);
    var start = sql.indexOf("insert into");
    return sql.substring(start, sql.indexOf("on conflict do nothing;", start))
        + "on conflict do nothing";
  }

  /**
   * Fills the old tables as the release before did, with {@code gone} no longer listed. jOOQ does
   * not generate deprecated tables, so this is plain SQL.
   */
  private void fillOldTables(Act act, String gone) {
    var id = act.id().celex();
    insert(
        "act",
        "celex, eli, resource_type, date_of_document, in_force, end_of_validity, repealed_by,"
            + " checked_at",
        id,
        path(act.eli()),
        act.type().code(),
        act.dateOfDocument(),
        act.inForce(),
        act.endOfValidity(),
        celexes(act.repealedBy()),
        SEEN);
    act.titles()
        .forEach((language, title) ->
            insert("act_title", "act, language_code, title", id, language.code(), title));
    for (var version : act.timeline().versions()) {
      insert(
          "version",
          "act, starts_on, kind, celex, interim, integrates, languages, missing_since",
          id,
          version.date(),
          version.kind().name(),
          version.celex(),
          version.interim(),
          celexes(version.integrates()),
          codes(version.languages()),
          version.celex().equals(gone) ? SEEN : null);
      version
          .formex()
          .forEach((language, formex) ->
              insert(
                  "version_formex",
                  "act, celex, language_code, fixity, modified",
                  id,
                  version.celex(),
                  language.code(),
                  formex.fixity(),
                  formex.modified()));
    }
    var dates = new HashMap<ActIdentifier, List<ActDate>>(act.dates().amending());
    dates.put(act.id(), act.dates().own());
    dates.forEach((subject, each) -> {
      for (var i = 0; i < each.size(); i++) {
        date(id, subject.celex(), i, each.get(i));
      }
    });
    for (var i = 0; i < act.amendments().size(); i++) {
      var amendment = act.amendments().get(i);
      insert(
          "act_amendment",
          "act, ordinal, amending, cellar_location, place, kind, valid_from, valid_until,"
              + " languages",
          id,
          i,
          amendment.act().celex(),
          amendment.location().code(),
          amendment.place().words(),
          amendment.role().name(),
          amendment.from(),
          amendment.until(),
          codes(amendment.languages()));
    }
    publish(act);
    insert("act_change", "act, modified, first_seen, due_at, read_at", id, SEEN, SEEN, SEEN, SEEN);
  }

  private void date(String act, String subject, int ordinal, ActDate date) {
    var clause = date.clause();
    var from = clause.from();
    insert(
        "act_date",
        "act, subject, ordinal, falls_on, kind, anchor, days_after, provisions, amended_by, remark,"
            + " for_part, set_by, source, provisional",
        act,
        subject,
        ordinal,
        date.date(),
        date.kind().name(),
        from == null ? null : from.name(),
        clause.days(),
        clause.provisions().stream().map(ActDate.Provision::toString).toArray(String[]::new),
        celexes(clause.amendedBy()),
        clause.text(),
        date.forPart(),
        celexes(clause.setBy()),
        date.source().name(),
        date.provisional());
  }

  private void publish(Act act) {
    var id = act.id().celex();
    act.publications()
        .forEach((subject, publication) -> {
          var journal = publication.journal();
          insert(
              "act_publication",
              "act, subject, eli, series, number, issue, published",
              id,
              subject.celex(),
              path(publication.eli()),
              journal == null ? null : journal.series(),
              journal == null ? null : journal.number(),
              journal == null ? null : journal.issue(),
              journal == null ? null : journal.published());
          publication
              .titles()
              .forEach((language, title) ->
                  insert(
                      "act_publication_title",
                      "act, subject, language_code, title",
                      id,
                      subject.celex(),
                      language.code(),
                      title));
        });
  }

  /** Inserts one row. Postgres gives each value the type of its column. */
  private void insert(String table, String columns, @Nullable Object... values) {
    var names = StringUtils.tokenizeToStringArray(columns, ", ");
    var row = new HashMap<String, @Nullable Object>();
    for (var i = 0; i < values.length; i++) {
      row.put(names[i], values[i]);
    }
    var into = DSL.table(DSL.name(table));
    var fields = DSL.list(Arrays.stream(names).map(DSL::name).toList());
    db.execute(
        """
        insert into {0} ({1})
        select {1} from jsonb_populate_record(null::{0}, cast({2} as jsonb))\
        """,
        into, fields, DSL.val(MAPPER.writeValueAsString(row)));
  }

  private static @Nullable String path(@Nullable Eli eli) {
    return eli == null ? null : eli.path();
  }

  private static String[] codes(Collection<Language> languages) {
    return languages.stream().map(Language::code).sorted().toArray(String[]::new);
  }

  private static String[] celexes(List<ActIdentifier> acts) {
    return acts.stream().map(ActIdentifier::celex).toArray(String[]::new);
  }
}
