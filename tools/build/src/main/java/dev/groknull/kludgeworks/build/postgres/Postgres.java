// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.build.postgres;

import com.google.devtools.build.runfiles.AutoBazelRepository;
import com.google.devtools.build.runfiles.Runfiles;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.sql.SQLException;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.sql.DataSource;
import org.postgresql.ds.PGSimpleDataSource;

/**
 * The Postgres that the build and the tests run on: real Postgres 18.7 binaries
 * (theseus-rs/postgresql-binaries), started ephemerally in a temporary directory without Docker.
 * jOOQ's code generation, the expand/contract check, Flyway migration tests, and the schema's lint
 * run the migrations on it.
 *
 * <p>Postgres itself, not an imitation of it, so that what is generated and checked is what the app
 * runs on (including {@code lz4}, {@code pg_trgm}, and {@code unaccent}).
 */
@AutoBazelRepository
public final class Postgres implements AutoCloseable {
  private static final String HOST = InetAddress.getLoopbackAddress().getHostAddress();
  private static final String USERNAME = "postgres";
  private static final String PASSWORD = "postgres";
  private static final String DATABASE = "postgres";
  private static final long COMMAND_TIMEOUT_SECONDS = 60;

  private final Path root;
  private final Path data;
  private final Path pgCtl;
  private final int port;
  private final AtomicBoolean closed = new AtomicBoolean();
  private final Thread shutdownHook;

  private Postgres(Path root, Path data, Path pgCtl, int port) {
    this.root = root;
    this.data = data;
    this.pgCtl = pgCtl;
    this.port = port;
    this.shutdownHook = new Thread(this::stopQuietly, "postgres-stop");
    Runtime.getRuntime().addShutdownHook(shutdownHook);
  }

  /**
   * Starts a fresh ephemeral Postgres 18.7 cluster. Closing it stops it and deletes its files.
   *
   * <p>When {@code POSTGRES_INITDB} and {@code POSTGRES_PG_CTL} are set in the environment (as
   * supplied by the {@code postgresql} Bazel toolchain), those binaries are used directly;
   * otherwise they are located from Bazel runfiles for the current platform.
   */
  public static Postgres start() {
    try {
      var initdb = resolveBinary("POSTGRES_INITDB", "bin/initdb");
      var pgCtl = resolveBinary("POSTGRES_PG_CTL", "bin/pg_ctl");
      var root = Files.createTempDirectory("postgres-");
      var data = root.resolve("data");
      var log = root.resolve("postgres.log");
      var port = freePort();
      var instance = new Postgres(root, data, pgCtl, port);
      try {
        run(
            log,
            Map.of(),
            List.of(
                initdb.toString(),
                "-D",
                data.toString(),
                "-U",
                USERNAME,
                "-A",
                "trust",
                "-E",
                "UTF8",
                "--locale=C",
                "--no-sync"));
        Files.writeString(
            data.resolve("postgresql.conf"),
            String.join(
                "\n",
                "listen_addresses = '" + HOST + "'",
                "port = " + port,
                "unix_socket_directories = ''",
                "fsync = off",
                "synchronous_commit = off",
                "full_page_writes = off",
                ""),
            StandardOpenOption.APPEND);
        run(
            log,
            Map.of("PGHOST", HOST, "PGPORT", Integer.toString(port)),
            List.of(pgCtl.toString(), "-D", data.toString(), "-l", log.toString(), "-w", "start"));
        return instance;
      } catch (IOException | RuntimeException e) {
        instance.close();
        throw e;
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        instance.close();
        throw new IllegalStateException("Interrupted while starting Postgres", e);
      }
    } catch (IOException e) {
      throw new UncheckedIOException("Failed to start Postgres", e);
    }
  }

  /** Makes a database with the name {@code name}. */
  public void createDatabase(String name) throws SQLException {
    try (var connection = dataSource().getConnection();
        var statement = connection.createStatement()) {
      // CREATE DATABASE takes no parameter for the name, so the driver quotes it
      statement.execute("create database " + statement.enquoteIdentifier(name, true));
    }
  }

  /** Returns a {@link DataSource} for {@code database} in this Postgres cluster. */
  public DataSource dataSource(String database) {
    var source = new PGSimpleDataSource();
    source.setServerNames(new String[] {HOST});
    source.setPortNumbers(new int[] {port});
    source.setDatabaseName(database);
    source.setUser(USERNAME);
    source.setPassword(PASSWORD);
    return source;
  }

  /** Returns a {@link DataSource} for the default {@code postgres} database. */
  public DataSource dataSource() {
    return dataSource(DATABASE);
  }

  /** Returns the JDBC URL for {@code database} in this Postgres cluster. */
  public String jdbcUrl(String database) {
    return "jdbc:postgresql://" + HOST + ":" + port + "/" + database;
  }

  /** Returns the JDBC URL for the default {@code postgres} database. */
  public String jdbcUrl() {
    return jdbcUrl(DATABASE);
  }

  /** Returns the loopback host Postgres is listening on. */
  public String host() {
    return HOST;
  }

  /** Returns the TCP port Postgres is listening on. */
  public int port() {
    return port;
  }

  /** Returns the superuser name ({@code postgres}). */
  public String username() {
    return USERNAME;
  }

  /** Returns the password accepted under local {@code trust} authentication. */
  public String password() {
    return PASSWORD;
  }

  /** Returns the default database name ({@code postgres}). */
  public String databaseName() {
    return DATABASE;
  }

  @Override
  public void close() {
    try {
      Runtime.getRuntime().removeShutdownHook(shutdownHook);
    } catch (IllegalStateException ignored) {
      // Shutdown is already in progress.
    }
    stopQuietly();
  }

  private void stopQuietly() {
    if (!closed.compareAndSet(false, true)) {
      return;
    }
    try {
      if (Files.exists(data.resolve("postmaster.pid"))) {
        var process =
            new ProcessBuilder(
                    pgCtl.toString(), "-D", data.toString(), "-m", "immediate", "-w", "stop")
                .redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .start();
        if (!process.waitFor(COMMAND_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
          process.destroyForcibly();
          process.waitFor(5, TimeUnit.SECONDS);
        }
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    } catch (IOException ignored) {
      // Best-effort shutdown on close.
    }
    deleteRecursively(root);
  }

  private static void deleteRecursively(Path directory) {
    if (!Files.exists(directory)) {
      return;
    }
    try (var walk = Files.walk(directory)) {
      for (var path : walk.sorted(Comparator.reverseOrder()).toList()) {
        Files.deleteIfExists(path);
      }
    } catch (IOException ignored) {
      // Best-effort cleanup of temp directory.
    }
  }

  private static Path resolveBinary(String envVar, String binarySubpath) throws IOException {
    var configured = System.getenv(envVar);
    if (configured != null && !configured.isBlank()) {
      return configuredBinary(configured);
    }
    var runfiles = Runfiles.preload().withSourceRepository(AutoBazelRepository_Postgres.NAME);
    return binary(runfiles, "postgresql_" + platform() + "/" + binarySubpath);
  }

  private static Path configuredBinary(String configured) throws IOException {
    var direct = Path.of(configured);
    if (Files.isExecutable(direct)) {
      return direct;
    }
    var rlocationPath = configured.startsWith("../") ? configured.substring(3) : configured;
    var resolved = Runfiles.preload().unmapped().rlocation(rlocationPath);
    if (resolved != null) {
      var path = Path.of(resolved);
      if (Files.isExecutable(path)) {
        return path;
      }
    }
    throw new IllegalStateException("Configured Postgres binary not executable: " + configured);
  }

  private static Path binary(Runfiles runfiles, String rlocationPath) {
    var resolved = runfiles.rlocation(rlocationPath);
    if (resolved == null) {
      throw new IllegalStateException("Postgres binary not in runfiles: " + rlocationPath);
    }
    var path = Path.of(resolved);
    if (!Files.isExecutable(path)) {
      throw new IllegalStateException("Postgres binary not executable: " + path);
    }
    return path;
  }

  private static String platform() {
    var os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
    var arch = System.getProperty("os.arch", "").toLowerCase(Locale.ROOT);
    String osName;
    if (os.contains("mac") || os.contains("darwin")) {
      osName = "darwin";
    } else if (os.contains("linux")) {
      osName = "linux";
    } else {
      throw new IllegalStateException("Unsupported OS for Postgres binaries: " + os);
    }
    var archName =
        switch (arch) {
          case "aarch64", "arm64" -> "arm64";
          case "x86_64", "amd64" -> "amd64";
          default -> throw new IllegalStateException("Unsupported architecture: " + arch);
        };
    return osName + "_" + archName;
  }

  private static int freePort() throws IOException {
    // Ephemeral loopback bind only probes an unused TCP port; no traffic crosses this socket.
    // nosemgrep: java.lang.security.audit.crypto.unencrypted-socket.unencrypted-socket
    try (var socket = new ServerSocket(0, 0, InetAddress.getLoopbackAddress())) {
      socket.setReuseAddress(true);
      return socket.getLocalPort();
    }
  }

  private static void run(Path log, Map<String, String> environment, List<String> command)
      throws IOException, InterruptedException {
    var outputFile = log.resolveSibling("command.log");
    var builder =
        new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(outputFile.toFile());
    builder.environment().putAll(environment);
    try {
      var process = builder.start();
      if (!process.waitFor(COMMAND_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
        process.destroyForcibly();
        process.waitFor(5, TimeUnit.SECONDS);
        throw new IllegalStateException(
            "Timed out running " + command + failureDetails(outputFile, log));
      }
      if (process.exitValue() != 0) {
        throw new IllegalStateException(
            "Command failed (exit "
                + process.exitValue()
                + "): "
                + command
                + failureDetails(outputFile, log));
      }
    } finally {
      Files.deleteIfExists(outputFile);
    }
  }

  private static String failureDetails(Path outputFile, Path log) throws IOException {
    var details = new StringBuilder(256);
    if (Files.isRegularFile(outputFile)) {
      var output = Files.readString(outputFile);
      if (!output.isBlank()) {
        details.append('\n').append(output);
      }
    }
    if (Files.isRegularFile(log)) {
      details.append("\n--- postgres.log ---\n").append(Files.readString(log));
    }
    return details.toString();
  }
}
