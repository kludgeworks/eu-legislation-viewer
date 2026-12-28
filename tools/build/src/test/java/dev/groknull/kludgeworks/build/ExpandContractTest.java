// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.build;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import dev.groknull.kludgeworks.build.postgres.Postgres;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * The expand-contract check on Postgres: each test with its migrations in a module of its own, on a
 * database of its own. The released schema is a table {@code act}, made by a V file.
 */
class ExpandContractTest {
  private static final AtomicInteger DATABASES = new AtomicInteger();
  private static @Nullable Postgres postgres;

  @TempDir Path migrations;

  @BeforeAll
  static void start() {
    postgres = Postgres.start();
  }

  @AfterAll
  static void stop() {
    if (postgres != null) {
      postgres.close();
    }
  }

  static Stream<Arguments> passes() {
    return Stream.of(
        arguments(
            "an added column",
            List.of("create table act (celex text not null, title text);"),
            List.of(file("NEXT_001__act_date.sql", "alter table act add column dated date;"))),
        arguments(
            "a column dropped a release after its deprecation",
            List.of(
                "create table act (celex text not null, title text);",
                "comment on column act.title is 'deprecated: use act_title';"),
            List.of(file("NEXT_001__act_title_dropped.sql", "alter table act drop column title;"))),
        arguments(
            "a column moved to a domain of its type",
            List.of("create table act (celex text not null, title text);"),
            List.of(
                file(
                    "NEXT_001__act_celex_domain.sql",
                    "create domain celex as text;",
                    "alter table act alter column celex type celex;"))),
        arguments(
            "a deprecated column with a default",
            List.of("create table act (celex text not null, title text not null);"),
            List.of(
                file(
                    "NEXT_001__act_title_deprecated.sql",
                    "alter table act alter column title set default '';",
                    "comment on column act.title is 'deprecated: x';"))),
        arguments(
            "a table dropped a release after its deprecation",
            List.of(
                "create table act (celex text not null);",
                "create table draft (id int not null);",
                "comment on table draft is 'deprecated: nothing reads it';"),
            List.of(file("NEXT_001__draft_dropped.sql", "drop table draft;"))),
        arguments(
            "a new table with required columns",
            List.of("create table act (celex text not null);"),
            List.of(file("NEXT_001__draft.sql", "create table draft (id int not null);"))));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource
  void passes(String change, List<String> released, List<Migration> pending) throws Exception {
    released(released);
    pending.forEach(this::write);

    assertThat(check().problems()).isEmpty();
  }

  static Stream<Arguments> fails() {
    return Stream.of(
        arguments(
            "a column dropped without being deprecated",
            List.of("create table act (celex text not null, title text);"),
            List.of(file("NEXT_001__act_title.sql", "alter table act drop column title;")),
            "column act.title"),
        arguments(
            "a column deprecated and dropped in one release",
            List.of("create table act (celex text not null, title text);"),
            List.of(
                file(
                    "NEXT_001__act_title_deprecated.sql",
                    "comment on column act.title is 'deprecated: x';"),
                file("NEXT_002__act_title_dropped.sql", "alter table act drop column title;")),
            "column act.title"),
        arguments(
            "a renamed column, as the old name gone",
            List.of("create table act (celex text not null, title text);"),
            List.of(file("NEXT_001__act_name.sql", "alter table act rename column title to name;")),
            "column act.title is dropped or renamed"),
        arguments(
            "a changed type",
            List.of("create table act (celex text not null, pages int);"),
            List.of(
                file("NEXT_001__act_pages.sql", "alter table act alter column pages type bigint;")),
            "act.pages changes type from integer to bigint"),
        arguments(
            "a column moved to a domain with a check",
            List.of("create table act (celex text not null, title text);"),
            List.of(
                file(
                    "NEXT_001__act_celex_domain.sql",
                    "create domain celex as text check (value like '3%');",
                    "alter table act alter column celex type celex;")),
            "act.celex changes type from text to celex"),
        arguments(
            "a deprecated column that is still required",
            List.of("create table act (celex text not null, title text not null);"),
            List.of(
                file(
                    "NEXT_001__act_title_deprecated.sql",
                    "comment on column act.title is 'deprecated: x';")),
            "act.title is deprecated but not null without a default"),
        arguments(
            "a table dropped without being deprecated",
            List.of("create table act (celex text not null);", "create table draft (id int);"),
            List.of(file("NEXT_001__draft_dropped.sql", "drop table draft;")),
            "table draft"),
        arguments(
            "a new required column",
            List.of("create table act (celex text not null);"),
            List.of(
                file("NEXT_001__act_title.sql", "alter table act add column title text not null;")),
            "act.title is new and not null without a default"),
        arguments(
            "a column that becomes required",
            List.of("create table act (celex text not null, title text);"),
            List.of(
                file(
                    "NEXT_001__act_title.sql", "alter table act alter column title set not null;")),
            "act.title becomes not null without a default"));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource
  void fails(String change, List<String> released, List<Migration> pending, String problem)
      throws Exception {
    released(released);
    pending.forEach(this::write);

    var report = check();

    assertThat(report.passes()).isFalse();
    assertThat(report.problems()).singleElement().asString().contains(problem);
  }

  @Test
  void failsABreakingMarkOnceAReleaseAfterTheLastBreakingOneIsOut() throws Exception {
    released(List.of("create table act (celex text not null, title text);"));
    write(file("V2026_11_5_001__act_date.sql", "alter table act add column dated date;"));
    write(
        file(
            "NEXT_001__act_title.sql",
            "-- breaking: titles move to act_title",
            "alter table act drop column title;"));

    var report = check();

    assertThat(report.passes()).isFalse();
    assertThat(report.breaking()).isEmpty();
    assertThat(report.problems())
        .anySatisfy(problem -> assertThat(problem).contains("column act.title"))
        .anySatisfy(
            problem -> assertThat(problem).contains("only the release after v2026.11.4 may"));
  }

  @Test
  void passesTheLastBreakingReleaseWhenItSaysWhy() throws Exception {
    released(List.of("create table act (celex text not null, title text);"));
    write(file("V2026_11_4_001__act_date.sql", "alter table act add column dated date;"));
    write(
        file(
            "NEXT_001__act_title.sql",
            "-- breaking: titles move to act_title, the database is ingested again",
            "alter table act drop column title;"));

    var report = check();

    assertThat(report.passes()).isTrue();
    assertThat(report.problems()).singleElement().asString().contains("column act.title");
    assertThat(report.breaking())
        .containsExactly(
            "act/NEXT_001__act_title.sql: titles move to act_title, the database is ingested"
                + " again");
  }

  private ExpandContract.Report check() throws IOException, SQLException {
    var instance = Objects.requireNonNull(postgres);
    var name = "test_" + DATABASES.incrementAndGet();
    try (var connection = instance.dataSource().getConnection();
        var statement = connection.createStatement()) {
      // name is test_ and a counter: no input
      // nosemgrep: semgrep.jdbc-no-raw-sql-concatenation
      statement.execute("create database " + name);
    }
    return ExpandContract.check(instance.dataSource(name), migrations);
  }

  /** A migration file of the module and its statements. */
  record Migration(String file, List<String> statements) {}

  private static Migration file(String file, String... statements) {
    return new Migration(file, List.of(statements));
  }

  private void released(List<String> statements) {
    write(new Migration("V2026_11_0_001__act.sql", statements));
  }

  private void write(Migration migration) {
    try {
      var module = Files.createDirectories(migrations.resolve("act"));
      Files.writeString(
          module.resolve(migration.file()), String.join("\n", migration.statements()) + "\n");
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
