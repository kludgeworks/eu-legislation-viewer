// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.groknull.kludgeworks.eu.legislation.viewer.TestcontainersConfiguration;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Citations;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.NamedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Searches;
import dev.groknull.kludgeworks.eu.legislation.viewer.cellar.Sparql;
import dev.groknull.kludgeworks.eu.legislation.viewer.cellar.SparqlResult;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.observation.ObservationRegistry;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import org.jooq.DSLContext;
import org.jooq.ExecuteListener;
import org.jooq.impl.DSL;
import org.jooq.impl.DefaultExecuteListenerProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.NONE,
    properties = "viewer.catalogue.search.start-delay=1d")
@Import(TestcontainersConfiguration.class)
@SuppressWarnings("SpringBootApplicationProperties")
class SearchIndexIT {
  @Autowired MeterRegistry meters;
  @Autowired SearchRebuild job;
  @Autowired Searches search;
  @Autowired NamedActs namedActs;
  @Autowired Citations citations;
  @Autowired JdbcTemplate database;
  @Autowired DSLContext catalogue;
  @Autowired SearchTuning tuning;
  @Autowired PlatformTransactionManager transactionManager;
  @MockitoBean Sparql cellar;

  @Test
  void servesOnlyCompleteBuilds() throws Exception {
    when(cellar.select(anyString())).thenReturn(new SparqlResult(List.of(), List.of()));
    var query = Searches.Query.of("aviation", Searches.Kind.ALL, 0, 1).orElseThrow();
    assertThat(search.matching(query).acts()).isEmpty();
    verify(cellar).select(anyString());

    var calls = new AtomicInteger();
    doAnswer(
            call -> {
              String queryText = call.getArgument(0);
              Sparql.CsvSink sink = call.getArgument(1);
              String csv = answer(queryText);
              if (calls.incrementAndGet() == 1) {
                // A second viewer ticks while the first still owns the claim.
                assertThat(
                        database.queryForObject(
                            """
                            select claimed_at > now() - interval '1 minute' and completed_at is null
                            from catalogue_search_rebuild
                            """,
                            Boolean.class))
                    .isTrue();
                assertThat(
                        database.queryForObject(
                            """
                            select pg_try_advisory_xact_lock('catalogue_search_rebuild'::regclass::oid::bigint)
                            """,
                            Boolean.class))
                    .isFalse();
                job.tick();
              }
              sink.copy(new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)));
              return null;
            })
        .when(cellar)
        .copyCsv(anyString(), any());

    job.tick();
    job.tick();
    assertThat(calls).hasValue(39);
    var first = search.matching(query);
    assertThat(first.more()).isTrue();
    assertThat(first.acts().getFirst().id().celex()).isEqualTo("32016R0679");
    assertThat(search.numbered("GDPR")).isEmpty();
    assertThat(search.numbered("679/2016")).isEqualTo(search.numbered("2016/679"));
    assertThat(search.numbered("2016/679").orElseThrow()).hasSize(1);
    var second =
        search.matching(Searches.Query.of("aviation", Searches.Kind.ALL, 1, 1).orElseThrow());
    assertThat(second.more()).isFalse();
    assertThat(second.acts().getFirst().amends())
        .extracting(a -> a.id().celex())
        .containsExactly("32016R0679");
    assertThat(
            search
                .matching(
                    Searches.Query.of("aviation", Searches.Kind.DIRECTIVE, 0, 5).orElseThrow())
                .acts())
        .hasSize(1);
    assertThat(
            search
                .matching(Searches.Query.of("aviaton", Searches.Kind.AMENDING, 0, 5).orElseThrow())
                .acts())
        .hasSize(1);

    var citing =
        Searches.Query.of("2016/679 adequacy Japan", Searches.Kind.DIRECTIVE, 0, 5).orElseThrow();
    assertThat(search.matching(citing).acts())
        .extracting(match -> match.id().celex())
        .containsExactly("32016L0001");
    var pastEnd = Searches.Query.of("aviation", Searches.Kind.ALL, 2, 1).orElseThrow();
    assertThat(search.matching(pastEnd).acts()).isEmpty();

    makeRebuildDue();
    var attempts = new AtomicInteger();
    doAnswer(
            call -> {
              if (attempts.incrementAndGet() == 39) {
                throw new IllegalStateException("last extract failed");
              }
              Sparql.CsvSink sink = call.getArgument(1);
              sink.copy(
                  new ByteArrayInputStream(
                      answer(call.getArgument(0)).getBytes(StandardCharsets.UTF_8)));
              return null;
            })
        .when(cellar)
        .copyCsv(anyString(), any());
    assertThatThrownBy(job::rebuildNow).isInstanceOf(IllegalStateException.class);
    job.tick();
    assertThat(attempts).hasValue(39);
    assertThat(search.matching(query)).isEqualTo(first);

    assertThat(meters.get("catalogue.search.rebuild").tag("outcome", "published").timer().count())
        .isEqualTo(1);
    assertThat(meters.get("catalogue.search.rebuild").tag("outcome", "skipped").timer().count())
        .isEqualTo(3);
    assertThat(
            meters
                .get("catalogue.search.rebuild")
                .tag("outcome", "failed")
                .tag("error", "IllegalStateException")
                .timer()
                .count())
        .isEqualTo(1);
    assertThat(
            meters
                .get("catalogue.search.match")
                .tags("backend", "cellar", "kind", "all")
                .timer()
                .count())
        .isEqualTo(1);
    assertThat(
            meters
                .get("catalogue.search.match")
                .tags("backend", "postgres", "kind", "directive")
                .timer()
                .count())
        .isPositive();
    assertThat(
            meters
                .get("catalogue.search.match")
                .tags("backend", "postgres", "result", "typo")
                .timer()
                .count())
        .isPositive();
    assertThat(meters.get("catalogue.search.identify").timer().count()).isPositive();
    assertThat(
            meters
                .get("catalogue.search.extract")
                .tag("family", "amends")
                .tag("error", "IllegalStateException")
                .timer()
                .count())
        .isEqualTo(1);
    assertThat(meters.get("catalogue.search.extract").tag("family", "citations").timer().count())
        .isEqualTo(2);
    verifyShrinkGuard();
  }

  private void verifyShrinkGuard() {
    // Force the cooldown to expire, then exercise the guard against a known 100-act index.
    database.update(
        """
        insert into catalogue_search_work (celex,citation_count)
        select '32016D' || lpad(n::text,4,'0'),0 from generate_series(1,98) n
        """);
    var staged = new AtomicInteger();
    doAnswer(
            call -> {
              String queryText = call.getArgument(0);
              String csv = answer(queryText).lines().findFirst().orElseThrow() + "\n";
              if (queryText.contains("3201[5-9]")) {
                var rows = new StringBuilder(csv);
                for (int n = 1; n <= staged.get(); n++) {
                  var celex = String.format(Locale.ROOT, "32016D%04d", n);
                  if (queryText.contains("SELECT ?celex ?eli")) {
                    rows.append(celex).append(",,,,true\n");
                  }
                  if (queryText.contains("SELECT ?celex ?title")) {
                    rows.append(celex).append(",Example\n");
                  }
                }
                csv = rows.toString();
              }
              Sparql.CsvSink sink = call.getArgument(1);
              sink.copy(new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)));
              return null;
            })
        .when(cellar)
        .copyCsv(anyString(), any());
    for (int rejected : List.of(0, 94)) {
      staged.set(rejected);
      makeRebuildDue();
      assertThatThrownBy(job::rebuildNow)
          .hasMessageContaining("%d acts staged, 100 previously indexed", rejected);
      assertThat(
              database.queryForObject("select count(*) from catalogue_search_work", Integer.class))
          .isEqualTo(100);
    }
    staged.set(95);
    makeRebuildDue();
    job.tick();
    assertThat(database.queryForObject("select count(*) from catalogue_search_work", Integer.class))
        .isEqualTo(95);

    // The scheduled tick logs a failure itself and does not throw it to the scheduler.
    staged.set(0);
    makeRebuildDue();
    assertThatCode(job::tick).doesNotThrowAnyException();
    assertThat(database.queryForObject("select count(*) from catalogue_search_work", Integer.class))
        .isEqualTo(95);
  }

  private void makeRebuildDue() {
    database.update(
        """
        update catalogue_search_rebuild set claimed_at=now()-interval '3 days',
          completed_at=now()-interval '2 days'
        """);
  }

  @Test
  void listsBothOwnersOfAnAmbiguousNumberBeforeActsThatCiteIt() {
    rolledBack(this::listsBothOwnersOfAnAmbiguousNumber);
  }

  private void listsBothOwnersOfAnAmbiguousNumber() {
    database.update("update catalogue_search_rebuild set completed_at=now()");
    database.update(
        """
        insert into catalogue_search_work (celex,citation_count) values
          ('32010R0185',1),('32010D0185',2),('32015R1998',500)
        """);
    database.update(
        """
        insert into catalogue_search_expression
        select celex,'ENG','Aviation','Aviation','{}',setweight(to_tsvector('simple','185/2010'),'A')
        from catalogue_search_work where celex in ('32010R0185','32010D0185','32015R1998')
        """);
    assertThat(search.numbered("185/2010").orElseThrow())
        .extracting(match -> match.id().celex())
        .containsExactly("32010R0185", "32010D0185");
    var query = Searches.Query.of("185/2010", Searches.Kind.ALL, 0, 3).orElseThrow();
    assertThat(search.matching(query).acts())
        .extracting(match -> match.id().celex())
        .containsExactly("32010D0185", "32010R0185", "32015R1998");
  }

  /**
   * Reads numbers as the Official Journal writes them, against the acts of the catalogue that have
   * the two numbers ({@link Searches#numbered}). The rows are those of the catalogue of the running
   * viewer on 2026-12-12: CELEX number, ELI, resource type and English title, as Cellar gave them.
   */
  @Test
  void namesActsWithTheNumberAsTypedFirst() {
    rolledBack(this::namesTheActsOfNumbers);
  }

  @Test
  void identifiesTheFirstActWithOneQuery() {
    rolledBack(() -> {
      insertNumberedActs();
      var queries = new AtomicInteger();
      var counted =
          DSL.using(
              catalogue
                  .configuration()
                  .deriveAppending(
                      new DefaultExecuteListenerProvider(
                          ExecuteListener.onExecuteStart(_ -> queries.incrementAndGet()))));
      var search =
          new PostgresSearch(
              counted,
              cellar,
              new TransactionTemplate(transactionManager),
              ObservationRegistry.NOOP,
              tuning,
              citations);

      assertThat(search.identified("2015/1998"))
          .hasValueSatisfying(act -> assertThat(act.celex()).isEqualTo("32015R1998"));
      assertThat(queries.get()).isEqualTo(1);
    });
  }

  private void insertNumberedActs() {
    database.update("update catalogue_search_rebuild set completed_at=now()");
    for (var act : NUMBERED_ACTS) {
      database.update("delete from catalogue_search_work where celex = ?::act_identifier", act[0]);
      database.update(
          "insert into catalogue_search_work (celex, eli, resource_type, citation_count)"
              + " values (?::act_identifier, ?, ?, 0)",
          act[0],
          "http://data.europa.eu/eli/" + act[1] + "/oj",
          "http://publications.europa.eu/resource/authority/resource-type/" + act[2]);
      database.update(
          "insert into catalogue_search_expression values"
              + " (?::act_identifier, 'ENG', ?, ?, '{}', to_tsvector('english', ?))",
          act[0],
          act[3],
          act[3],
          act[3]);
    }
  }

  private void namesTheActsOfNumbers() {
    insertNumberedActs();
    assertThat(named("2015/1998")).containsExactly("32015R1998", "31998R2015");
    assertThat(named("2015/98")).containsExactly("32015R0098", "31998R2015");
    assertThat(named("No 2015/98")).containsExactly("31998R2015", "32015R0098");
    assertThat(named("Regulation (EC) No 2015/98")).containsExactly("31998R2015", "32015R0098");
    assertThat(named("2531/98")).containsExactly("31998R2531");
    assertThat(named("Regulation (EC) No 2531/98")).containsExactly("31998R2531");
    assertThat(named("2531/1998")).containsExactly("31998R2531");
    assertThat(named("Directive 95/46/EC")).containsExactly("31995L0046");
    assertThat(named("95/46/EC")).containsExactly("31995D0046", "31995L0046", "31995R0046");
    assertThat(named("185/2010")).containsExactly("32010R0185", "32010D0185");
    assertThat(named("2010/185")).containsExactly("32010D0185", "32010R0185");
    assertThat(named("2015/1999")).isEmpty();
    assertThat(namedActs.searched("2015/1998", Searches.Kind.ALL))
        .hasValueSatisfying(act -> assertThat(act.name().number()).isEqualTo("2015/1998"));
    var regulation = search.numbered("2531/98").orElseThrow().getFirst();
    assertThat(citations.number(regulation.id(), regulation.title())).hasValue("2531/98");
    assertThat(regulation.eli()).isNotNull();
    assertThat(regulation.title()).startsWith("Council Regulation (EC) No 2531/98");
  }

  private List<String> named(String typed) {
    return search.numbered(typed).orElseThrow().stream().map(match -> match.id().celex()).toList();
  }

  /** The acts of the catalogue: CELEX number, ELI, resource type and English title. */
  private static final String[][] NUMBERED_ACTS = {
    {
      "31995D0046",
      "dec/1995/46(1)",
      "DEC_ENTSCHEID",
      "95/46/EC: Commission Decision of 22 February 1995 authorizing Portugal to import from third"
          + " countries at a reduced levy certain quantities of raw sugar during the period 1 March"
          + " to 30 June 1995 (Only the Portuguese text is authentic)"
    },
    {
      "31995L0046",
      "dir/1995/46",
      "DIR",
      "Directive 95/46/EC of the European Parliament and of the Council of 24 October 1995 on the"
          + " protection of individuals with regard to the processing of personal data and on the"
          + " free movement of such data"
    },
    {
      "31995R0046",
      "reg/1995/46",
      "REG",
      "COMMISSION REGULATION (EC) No 46/95 of 12 January 1995 fixing the export refunds on milk and"
          + " milk products"
    },
    {
      "31998R2015",
      "reg/1998/2015",
      "REG",
      "Commission Regulation (EC) No 2015/98 of 22 September 1998 amending Regulation (EC) No"
          + " 1667/98 increasing to 108 187 tonnes the quantity of barley held by the Swedish"
          + " intervention agency for which a standing invitation to tender for export has been"
          + " opened"
    },
    {
      "31998R2531",
      "reg/1998/2531",
      "REG",
      "Council Regulation (EC) No 2531/98 of 23 November 1998 concerning the application of"
          + " minimum reserves by the European Central Bank"
    },
    {
      "32010D0185",
      "dec/2010/185",
      "DEC",
      "2010/185/CFSP: Political and Security Committee Decision Atalanta/2/2010 of 23 March 2010 on"
          + " the appointment of an EU Force Commander for the European Union military operation to"
          + " contribute to the deterrence, prevention and repression of acts of piracy and armed"
          + " robbery off the Somalia coast (Atalanta)"
    },
    {
      "32010R0185",
      "reg/2010/185",
      "REG",
      "Commission Regulation (EU) No 185/2010 of 4 March 2010 laying down detailed measures for the"
          + " implementation of the common basic standards on aviation security (Text with EEA"
          + " relevance)"
    },
    {
      "32015R0098",
      "reg_del/2015/98",
      "REG_DEL",
      "Commission Delegated Regulation (EU) 2015/98 of 18 November 2014 on the implementation of"
          + " the Union's international obligations, as referred to in Article 15(2) of Regulation"
          + " (EU) No 1380/2013 of the European Parliament and of the Council, under the"
          + " International Convention for the Conservation of Atlantic Tunas and the Convention on"
          + " Future Multilateral Cooperation in the Northwest Atlantic Fisheries"
    },
    {
      "32015R1998",
      "reg_impl/2015/1998",
      "REG_IMPL",
      "Commission Implementing Regulation (EU) 2015/1998 of 5 November 2015 laying down detailed"
          + " measures for the implementation of the common basic standards on aviation security"
          + " (Text with EEA relevance)"
    },
  };

  /**
   * Runs {@code test} in a transaction that is rolled back, so that the rows that it inserts leave
   * the index as the other tests expect it. The search joins the transaction.
   */
  private void rolledBack(Runnable test) {
    new TransactionTemplate(transactionManager)
        .executeWithoutResult(status -> {
          status.setRollbackOnly();
          test.run();
        });
  }

  private static String answer(String query) {
    boolean inPartition = query.contains("3201[5-9]");
    if (query.contains("SELECT ?celex ?eli")) {
      return "celex,eli,resource_type,document_date,in_force\n"
          + (inPartition ? "32016R0679,,,,true\n32016L0001,,,,false\n" : "");
    }
    if (query.contains("SELECT ?celex ?title")) {
      //noinspection TextBlockMigration
      return "celex,title\n"
          + (inPartition
              ? "32016R0679,Aviation safety\n"
                  + "32016L0001,Aviation safety and adequacy of Japan pursuant to Regulation (EU)"
                  + " 2016/679\n"
              : "");
    }
    if (query.contains("SELECT ?celex ?amends")) {
      return "celex,amends,amends_eli\n" + (inPartition ? "32016L0001,32016R0679,\n" : "");
    }
    if (query.contains("AS ?citations")) {
      return "celex,citations\n32016R0679,50\n";
    }
    if (query.contains("?concept ?pref_label ?alt_label")) {
      return "concept,pref_label,alt_label\n";
    }
    if (query.contains("?short_title ?alternative_title")) {
      return "celex,short_title,alternative_title\n";
    }
    if (query.contains("SELECT ?celex ?concept WHERE")) {
      return "celex,concept\n";
    }
    throw new AssertionError(query);
  }
}
