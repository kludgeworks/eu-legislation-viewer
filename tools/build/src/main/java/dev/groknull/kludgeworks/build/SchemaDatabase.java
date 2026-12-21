// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.build;

import dev.groknull.kludgeworks.build.flyway.ModuleMigrations;
import dev.groknull.kludgeworks.build.flyway.PendingMigrations;
import dev.groknull.kludgeworks.build.postgres.Postgres;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Locale;
import org.flywaydb.core.Flyway;

/**
 * Runs a command on a database with the app's schema, for tools that read a schema from a live
 * database, such as tbls ({@code mise run gen:db-diagram}).
 *
 * <p>The database is Postgres itself ({@link Postgres}), as for jOOQ's code generation ({@code
 * JooqCodegen}). The modules' migrations run as Spring Modulith runs them ({@link
 * ModuleMigrations}), and the migrations not released yet run too, after the released ones ({@link
 * PendingMigrations}). The command gets the database's address in {@code DATABASE_URL}, and
 * Postgres stops when it ends.
 *
 * <p>Arguments: the directory of the modules' migrations, then the command. The command runs in the
 * workspace when run by {@code bazel run}, so its relative paths are the workspace's. Its program,
 * when given as a path, is a tool in the runfiles, for example tbls: it is found before the command
 * moves to the workspace.
 */
public final class SchemaDatabase {
  private SchemaDatabase() {}

  public static void main(String[] args) throws IOException, InterruptedException {
    if (args.length < 2) {
      throw new IllegalArgumentException("Usage: SchemaDatabase <migrations> <command…>");
    }
    var workspace = Path.of(System.getenv().getOrDefault("BUILD_WORKSPACE_DIRECTORY", "."));
    var migrations = workspace.resolve(args[0]);
    var command = new ArrayList<>(Arrays.asList(args).subList(1, args.length));
    if (command.getFirst().contains("/")) {
      command.set(0, Path.of(command.getFirst()).toAbsolutePath().toString());
    }
    try (var postgres = Postgres.start()) {
      for (var module : ModuleMigrations.modules(migrations)) {
        ModuleMigrations.configure(PendingMigrations.configure(Flyway.configure()), module)
            .dataSource(postgres.dataSource())
            .load()
            .migrate();
      }
      var process = new ProcessBuilder(command).directory(workspace.toFile()).inheritIO();
      process
          .environment()
          .put(
              "DATABASE_URL",
              String.format(
                  Locale.ROOT,
                  "postgres://%s:%s@%s:%d/%s?sslmode=disable",
                  postgres.username(),
                  postgres.password(),
                  postgres.host(),
                  postgres.port(),
                  postgres.databaseName()));
      var exit = process.start().waitFor();
      if (exit != 0) {
        System.exit(exit);
      }
    }
  }
}
