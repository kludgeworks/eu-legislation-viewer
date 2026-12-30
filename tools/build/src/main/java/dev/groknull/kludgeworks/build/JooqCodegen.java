// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.build;

import dev.groknull.kludgeworks.build.flyway.ModuleMigrations;
import dev.groknull.kludgeworks.build.flyway.PendingMigrations;
import dev.groknull.kludgeworks.build.postgres.Postgres;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.flywaydb.core.Flyway;
import org.jooq.codegen.GenerationTool;
import org.jooq.meta.jaxb.Configuration;
import org.jooq.meta.jaxb.Database;
import org.jooq.meta.jaxb.ForcedType;
import org.jooq.meta.jaxb.Generate;
import org.jooq.meta.jaxb.Generator;
import org.jooq.meta.jaxb.Jdbc;
import org.jooq.meta.jaxb.LambdaConverter;
import org.jooq.meta.jaxb.Logging;
import org.jooq.meta.jaxb.Target;
import org.jspecify.annotations.Nullable;

/**
 * A module's tables as jOOQ classes (the rule {@code jooq_sources}): its migrations run by Flyway
 * on Postgres itself ({@link Postgres}), and the schema they make read by jOOQ's generator.
 * Postgres, not an imitation of it, so that what is generated is what the app runs on. Its pending
 * migrations ({@code NEXT_001__description.sql}) run too, after the released ones ({@link
 * PendingMigrations}), and each directory gets its own Flyway history table via {@link
 * ModuleMigrations}.
 *
 * <p>Shared generator defaults ({@code WARN} logging, {@code records} without POJOs/DAOs/comments,
 * {@code java.time.Instant} for {@code timestamptz}) are supplied automatically unless the module's
 * configuration overrides them.
 *
 * <p>Each package that it generates gets a {@code package-info.java} that puts it in the
 * infrastructure ring of the sliced onion. jMolecules does not look for a ring in the parent
 * packages, so without it the generated classes would be in no ring, and the module's rules would
 * not check them.
 */
public final class JooqCodegen {
  /**
   * The tables and columns whose comment starts with {@code deprecated:}, as patterns of their
   * names: left out, so that the code can no longer use what a later release drops. Each pattern
   * starts with the schema ({@code public\.table} or {@code public\.table\.column}), because jOOQ
   * also matches a bare name against every column of that name.
   */
  static final String DEPRECATED =
      """
      select 'public\\.' || c.relname
        || case when d.objsubid = 0 then '' else '\\.' || a.attname end
      from pg_description as d
      join pg_class as c on c.oid = d.objoid and d.classoid = 'pg_class'::regclass
      join pg_namespace as n on n.oid = c.relnamespace
      left join pg_attribute as a on a.attrelid = c.oid and a.attnum = d.objsubid
      where n.nspname = 'public' and d.description like 'deprecated:%'
      """;

  private JooqCodegen() {}

  public static void main(String[] args) throws IOException {
    var options = Options.parse(args);
    var directory = SourceJar.directoryFor(options.output());
    try (var postgres = Postgres.start()) {
      for (var migrations : options.migrations()) {
        ModuleMigrations.configure(PendingMigrations.configure(Flyway.configure()), migrations)
            .dataSource(postgres.dataSource())
            .load()
            .migrate();
      }
      var configuration = loadConfiguration(options.config());
      configuration.setJdbc(
          new Jdbc()
              .withDriver("org.postgresql.Driver")
              .withUrl(postgres.jdbcUrl())
              .withUser(postgres.username())
              .withPassword(postgres.password()));
      configuration
          .getGenerator()
          .withTarget(
              new Target()
                  .withPackageName(options.packageName())
                  .withDirectory(directory.toAbsolutePath().toString()));
      generate(configuration);
    }
    inInfrastructureRing(directory);
    SourceJar.write(directory, options.output());
  }

  private static void generate(Configuration configuration) {
    try {
      GenerationTool.generate(configuration);
    } catch (Exception e) {
      throw new IllegalStateException("jOOQ could not generate the code", e);
    }
  }

  private static Configuration loadConfiguration(@Nullable Path config) throws IOException {
    Configuration configuration;
    if (config == null) {
      configuration = new Configuration();
    } else {
      try (var in = Files.newInputStream(config)) {
        configuration = GenerationTool.load(in);
      }
    }
    if (configuration.getLogging() == null) {
      configuration.setLogging(Logging.WARN);
    }
    var generator = configuration.getGenerator();
    if (generator == null) {
      generator = new Generator();
      configuration.setGenerator(generator);
    }
    var database = generator.getDatabase();
    if (database == null) {
      database = new Database();
      generator.setDatabase(database);
    }
    database
        .withName("org.jooq.meta.postgres.PostgresDatabase")
        .withInputSchema("public")
        .withOutputSchemaToDefault(true)
        .withExcludes("flyway_schema_history.*")
        .withIncludeExcludeColumns(true)
        .withExcludeSql(DEPRECATED);
    if (generator.getGenerate() == null) {
      generator.setGenerate(
          new Generate()
              .withRecords(true)
              .withPojos(false)
              .withDaos(false)
              .withJavaTimeTypes(true)
              .withGlobalObjectReferences(true)
              .withComments(false));
    }
    var hasInstant =
        database.getForcedTypes().stream()
            .anyMatch(type -> "java.time.Instant".equals(type.getUserType()));
    if (!hasInstant) {
      database
          .getForcedTypes()
          .add(
              new ForcedType()
                  .withUserType("java.time.Instant")
                  .withLambdaConverter(
                      new LambdaConverter()
                          .withFrom("java.time.OffsetDateTime::toInstant")
                          .withTo("instant -> instant.atOffset(java.time.ZoneOffset.UTC)"))
                  .withIncludeTypes("(?i:timestamptz|timestamp\\ with\\ time\\ zone)"));
    }
    return configuration;
  }

  /** Writes a {@code package-info.java} into each package under {@code directory}. */
  private static void inInfrastructureRing(Path directory) throws IOException {
    List<Path> packages;
    try (var files = Files.walk(directory)) {
      packages =
          files
              .filter(file -> file.toString().endsWith(".java"))
              .map(Path::getParent)
              .distinct()
              .sorted()
              .toList();
    }
    for (var folder : packages) {
      var name =
          directory
              .relativize(folder)
              .toString()
              .replace(folder.getFileSystem().getSeparator(), ".");
      Files.writeString(
          folder.resolve("package-info.java"),
          "@org.jmolecules.architecture.onion.simplified.InfrastructureRing\npackage "
              + name
              + ";\n");
    }
  }

  private record Options(
      String packageName, Path output, @Nullable Path config, List<Path> migrations) {

    static Options parse(String... args) {
      String packageName = null;
      Path output = null;
      Path config = null;
      var migrations = new ArrayList<Path>();
      for (int i = 0; i < args.length; i++) {
        switch (args[i]) {
          case "--package" -> packageName = value(args, ++i, "--package");
          case "--output" -> output = Path.of(value(args, ++i, "--output"));
          case "--config" -> config = Path.of(value(args, ++i, "--config"));
          case "--migrations" -> migrations.add(Path.of(value(args, ++i, "--migrations")));
          default -> throw new IllegalArgumentException("Unknown argument: " + args[i]);
        }
      }
      if (packageName == null || output == null || migrations.isEmpty()) {
        throw new IllegalArgumentException(
            "Usage: JooqCodegen --package <pkg> --output <jar> [--config <xml>] --migrations"
                + " <dir>...");
      }
      return new Options(packageName, output, config, List.copyOf(migrations));
    }

    private static String value(String[] args, int index, String flag) {
      if (index >= args.length) {
        throw new IllegalArgumentException("Missing value for " + flag);
      }
      return args[index];
    }
  }
}
