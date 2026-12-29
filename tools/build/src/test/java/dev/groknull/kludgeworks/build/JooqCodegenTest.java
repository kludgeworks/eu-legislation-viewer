// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.build;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** jOOQ's code generation leaves out what the schema deprecates and applies shared defaults. */
class JooqCodegenTest {
  @TempDir Path directory;

  @Test
  void leavesOutDeprecatedTablesAndColumns() throws Exception {
    var migrations = Files.createDirectories(directory.resolve("act"));
    Files.writeString(
        migrations.resolve("V2026_11_0_001__act.sql"),
        """
        create table act (celex text not null, title text);
        create table draft (id int);
        comment on column act.title is 'deprecated: use act_title';
        comment on table draft is 'deprecated: nothing reads it';
        """);
    var jar = directory.resolve("act.srcjar");

    JooqCodegen.main(
        new String[] {
          "--package", "act.jooq", "--output", jar.toString(), "--migrations", migrations.toString()
        });

    try (var sources = FileSystems.newFileSystem(URI.create("jar:" + jar.toUri()), Map.of())) {
      var tables = sources.getPath("act/jooq/tables");
      assertThat(tables.resolve("Draft.java")).doesNotExist();
      assertThat(tables.resolve("Act.java"))
          .content(UTF_8)
          .contains("DSL.name(\"celex\")")
          .doesNotContain("DSL.name(\"title\")");
    }
  }

  @Test
  void keepsColumnsNamedLikeDeprecatedTables() throws Exception {
    var migrations = Files.createDirectories(directory.resolve("preparation"));
    Files.writeString(
        migrations.resolve("V2026_11_0_001__preparation.sql"),
        """
        create table act (celex text not null);
        create table preparation (act text not null);
        comment on table act is 'deprecated: nothing reads it';
        """);
    var jar = directory.resolve("preparation.srcjar");

    JooqCodegen.main(
        new String[] {
          "--package",
          "preparation.jooq",
          "--output",
          jar.toString(),
          "--migrations",
          migrations.toString()
        });

    try (var sources = FileSystems.newFileSystem(URI.create("jar:" + jar.toUri()), Map.of())) {
      var tables = sources.getPath("preparation/jooq/tables");
      assertThat(tables.resolve("Act.java")).doesNotExist();
      assertThat(tables.resolve("Preparation.java")).content(UTF_8).contains("DSL.name(\"act\")");
    }
  }

  @Test
  void runsMultipleMigrationDirectoriesAndMapsInstantsByDefault() throws Exception {
    var shared = Files.createDirectories(directory.resolve("shared"));
    Files.writeString(
        shared.resolve("V2026_11_0_001__shared.sql"),
        "create table act (celex text primary key, published_at timestamptz not null);");
    var child = Files.createDirectories(directory.resolve("child"));
    Files.writeString(
        child.resolve("V2026_11_0_001__child.sql"),
        "create table act_note (celex text references act(celex), noted_at timestamptz not null);");
    var jar = directory.resolve("child.srcjar");

    JooqCodegen.main(
        new String[] {
          "--package",
          "child.jooq",
          "--output",
          jar.toString(),
          "--migrations",
          shared.toString(),
          "--migrations",
          child.toString()
        });

    try (var sources = FileSystems.newFileSystem(URI.create("jar:" + jar.toUri()), Map.of())) {
      var tables = sources.getPath("child/jooq/tables");
      assertThat(tables.resolve("FlywaySchemaHistoryShared.java")).doesNotExist();
      assertThat(tables.resolve("FlywaySchemaHistoryChild.java")).doesNotExist();
      assertThat(tables.resolve("ActNote.java"))
          .content(UTF_8)
          .contains("java.time.Instant")
          .contains("OffsetDateTime::toInstant");
    }
  }
}
