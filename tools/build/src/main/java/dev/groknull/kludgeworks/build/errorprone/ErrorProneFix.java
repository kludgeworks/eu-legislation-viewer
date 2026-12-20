// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.build.errorprone;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Applies the fixes of Error Prone's checks and of Refaster's rules in the workspace, then lists
 * the findings that are still open. {@code bazel run //tools/build:errorprone_fix -- [--check
 * NAME]... [--refaster] [--list] [--format text|sarif] [--output FILE] [PATH]...}
 *
 * <p>It builds the output groups of the errorprone aspect (--config=errorprone). For each check in
 * turn, it applies the patches in passes until a pass writes none: a fix can open a finding. The
 * default checks are ERROR_PRONE_CHECKS, as the system property {@code errorprone.checks}. The exit
 * status is 0 when no finding is open, 1 when one is, 2 for another failure (a compile error, an
 * error of a check that is not selected, or Bazel failed) and 130 when stopped with Ctrl-C.
 */
public record ErrorProneFix(Path root, List<String> paths) {
  private static final String REFASTER = "Refaster";
  private static final String REFASTER_FINDING = "Refaster Rule";
  private static final String JAVA_RULES = "java_(library|binary|test) rule";
  private static final Pattern TAB = Pattern.compile("\t");
  private static final Pattern COMMA = Pattern.compile(",");
  private static final Pattern ESCAPE = Pattern.compile("\\\\([\\\\nt])");
  private static final Pattern CHECK = Pattern.compile("^\\[[^]]+\\] ");
  private static final int PASSES = 5;
  private static final JsonMapper JSON = JsonMapper.builder().build();

  /** ERROR_PRONE_CHECKS: with Refaster, checks that the build runs, so its findings have them. */
  private static final List<String> DEFAULT_CHECKS =
      COMMA.splitAsStream(System.getProperty("errorprone.checks", "")).toList();

  private static final String HELP =
      """
      Usage: mise run fix:errorprone [--check NAME]... [--refaster] [--list]
                                     [--format text|sarif] [--output FILE] [PATH]...

      Apply the fixes that Error Prone suggests, in the working tree, then list the findings that
      are still open. It never commits.

      It runs bazel run //tools/build:errorprone_fix.
      The errorprone aspect (tools/bzl/rules/errorprone.bzl) runs Error Prone apart from the
      compile: its findings, and for each check its patch, are cached outputs of the build. The
      tool applies each check's patch until a pass writes none, then google-java-format formats
      the changed files, and the tool prints their names.

      The exit status is 1 while a finding is open, 0 when none is, 2 for another failure (a
      compile error, a finding of a check that is not selected, or Bazel failed), and 130 when
      stopped with Ctrl-C.

      Flags:
        --check NAME      Apply the fixes of this Error Prone check. Without --check and
                          --refaster: each check in ERROR_PRONE_CHECKS of
                          tools/bzl/rules/errorprone_checks.bzl
        --refaster        Apply Picnic's Refaster rules that the NamePattern of the strict
                          package configuration selects
        --list            Only list the open findings: change no file
        --format FORMAT   text (default): file:line, check and message, then the counts by check
                          (by rule collection for Refaster); sarif: SARIF 2.1.0
        --output FILE     Write the findings to this file, not to the standard output
        -h, --help        Print this help
        PATH...           Only the findings in files under these paths, from the repository
                          root (default: the whole repository)

      Examples:
        See the open Refaster findings:
          mise run fix:errorprone --list --refaster
        Fix one check in one place:
          mise run fix:errorprone --check MissingBraces viewer/src/main/java
        Write the findings as SARIF:
          mise run fix:errorprone --list --refaster --format sarif --output errorprone.sarif
      """;

  /** One finding: the check (for Refaster, the rule's name), file, line, column and message. */
  record Finding(String check, String file, long line, long column, String message) {}

  /** The end of the run before its report, with the exit status and the reason. */
  static final class Exit extends RuntimeException {
    final int status;
    final String reason;

    Exit(int status, String reason) {
      super(reason);
      this.status = status;
      this.reason = reason;
    }
  }

  public static void main(String[] args) {
    int status;
    try {
      status = fix(List.of(args));
    } catch (Exit e) {
      if (!e.reason.isEmpty()) {
        System.err.println("fix: " + e.reason);
      }
      status = e.status;
    } catch (IOException | InterruptedException | RuntimeException e) {
      System.err.println("fix: " + e);
      status = 2;
    }
    System.exit(status);
  }

  private static int fix(List<String> argv) throws IOException, InterruptedException {
    if (argv.contains("--help") || argv.contains("-h")) {
      System.out.print(HELP);
      return 0;
    }
    String workspace = System.getenv("BUILD_WORKSPACE_DIRECTORY");
    if (workspace == null) {
      throw fail("run with bazel run");
    }
    Set<String> checks = new LinkedHashSet<>();
    List<String> paths = new ArrayList<>();
    boolean list = false;
    String format = "text";
    @Nullable String output = null;
    for (int i = 0; i < argv.size(); i++) {
      String arg = argv.get(i);
      switch (arg) {
        case "--check" -> checks.add(value(argv, ++i));
        case "--refaster" -> checks.add(REFASTER);
        case "--list" -> list = true;
        case "--format" -> format = value(argv, ++i);
        case "--output" -> output = value(argv, ++i);
        default -> {
          if (arg.startsWith("--")) {
            throw fail("unknown argument " + arg);
          }
          String path = relative(Path.of(workspace), arg);
          if (!path.isEmpty()) {
            paths.add(path);
          }
        }
      }
    }
    if (!Set.of("text", "sarif").contains(format)) {
      throw fail("--format is text or sarif");
    }
    if (checks.isEmpty()) {
      checks.addAll(DEFAULT_CHECKS);
    }
    ErrorProneFix fix = new ErrorProneFix(Path.of(workspace), paths);
    List<String> targets = fix.targets();
    if (!list) {
      fix.apply(checks, targets);
    }
    List<Finding> open = fix.open(checks, targets);
    String report = "sarif".equals(format) ? sarif(open) : text(open);
    if (output == null) {
      System.out.print(report);
    } else {
      Files.writeString(fix.root.resolve(output), report, StandardCharsets.UTF_8);
    }
    return open.isEmpty() ? 0 : 1;
  }

  private static String value(List<String> argv, int i) {
    if (i >= argv.size() || argv.get(i).startsWith("--")) {
      throw fail("a value is missing after " + argv.get(i - 1));
    }
    return argv.get(i);
  }

  /** The path from the workspace root, or "" for the root itself. */
  static String relative(Path root, String arg) {
    Path path = root.resolve(arg).normalize();
    if (!path.startsWith(root)) {
      throw fail("not in the workspace: " + arg);
    }
    return root.relativize(path).toString();
  }

  /** A failure that is not a finding: the exit status is 2. */
  private static Exit fail(String message) {
    return new Exit(2, message);
  }

  /** The Java targets that have a file, or a Java file below a folder. */
  private List<String> targets() throws IOException, InterruptedException {
    if (paths.isEmpty()) {
      return List.of("//...");
    }
    List<String> files = new ArrayList<>();
    for (String path : paths) {
      Path file = root.resolve(path);
      if (!Files.exists(file)) {
        throw fail("no such file or folder: " + path);
      }
      try (var walk = Files.walk(file)) {
        walk.filter(
                f -> !Files.isDirectory(f) && (f.equals(file) || f.toString().endsWith(".java")))
            .map(f -> root.relativize(f).toString())
            .forEach(files::add);
      }
    }
    if (files.isEmpty()) {
      throw fail("no Java file under " + String.join(" ", paths));
    }
    Path query = temp(".txt");
    Files.writeString(
        query,
        "kind(\"" + JAVA_RULES + "\", rdeps(//..., set(" + String.join(" ", files) + "), 1))");
    Path out = temp(".query");
    List<String> cmd =
        List.of("bazel", "query", "--keep_going", "--noshow_progress", "--query_file=" + query);
    int status = run(cmd, out);
    List<String> targets =
        Files.readAllLines(out).stream().filter(l -> l.startsWith("//")).toList();
    if ((status != 0 && status != 3) || targets.isEmpty()) {
      throw fail("no Java target under " + String.join(" ", paths));
    }
    return targets;
  }

  /** Applies the fixes one check at a time: two fixes on one line make Error Prone write none. */
  private void apply(Set<String> checks, List<String> targets)
      throws IOException, InterruptedException {
    Set<String> changed = new TreeSet<>();
    for (String check : checks) {
      int applied = 1;
      for (int pass = 1; pass <= PASSES && applied > 0; pass++) {
        applied = 0;
        for (Path patch : build(targets, check, false)) {
          if (!patch.toString().endsWith(".patch")) {
            continue;
          }
          List<String> files = patched(patch);
          if (files.stream().anyMatch(this::inScope) && gitApply(patch) == 0) {
            applied++;
            files.stream().filter(this::inScope).forEach(changed::add);
          }
        }
        System.err.printf(
            Locale.ROOT, "fix: %s, pass %d: %d patches applied%n", check, pass, applied);
      }
      if (applied > 0) {
        System.err.printf(
            Locale.ROOT, "fix: %s still wrote fixes in pass %d: run again%n", check, PASSES);
      }
    }
    if (!changed.isEmpty()) {
      List<String> format =
          new ArrayList<>(List.of("mise", "exec", "--", "google-java-format", "-i"));
      format.addAll(changed);
      if (run(format, null) != 0) {
        throw fail("google-java-format failed");
      }
      System.err.println("fix: changed files");
      changed.forEach(System.err::println);
    }
  }

  private int gitApply(Path patch) throws IOException, InterruptedException {
    List<String> cmd = new ArrayList<>(List.of("git", "apply", "-p0"));
    for (String path : paths) {
      cmd.addAll(List.of("--include=" + path, "--include=" + path + "/*"));
    }
    cmd.add(patch.toString());
    int status = run(cmd, null);
    if (status != 0) {
      System.err.println("fix: git apply failed for " + patch);
    }
    return status;
  }

  /**
   * The open findings of the checks. A check that the build does not run reports in the run with
   * fix: there the patch action runs it. A compile error, an error of a check that is not selected,
   * or a failed action with no finding of a selected check is a failure.
   */
  private List<Finding> open(Set<String> checks, List<String> targets)
      throws IOException, InterruptedException {
    Set<Finding> found =
        new TreeSet<>(
            Comparator.comparing(Finding::file)
                .thenComparingLong(Finding::line)
                .thenComparingLong(Finding::column)
                .thenComparing(Finding::check));
    List<String> errors = new ArrayList<>();
    List<String> others = new ArrayList<>();
    boolean all = checks.stream().allMatch(c -> REFASTER.equals(c) || DEFAULT_CHECKS.contains(c));
    for (Path tsv : build(targets, all ? "" : String.join(",", checks), true)) {
      boolean build = !tsv.toString().endsWith("-fix.tsv");
      boolean failed = false;
      boolean selected = false;
      for (String line : Files.readAllLines(tsv, StandardCharsets.UTF_8)) {
        String[] f = TAB.split(line, 6);
        failed |= build && "RESULT".equals(f[0]) && "failed".equals(f[1]);
        boolean error = "ERROR".equals(f[0]);
        if (!error && !"WARNING".equals(f[0])) {
          continue;
        }
        String message = CHECK.matcher(unescape(f[5])).replaceFirst("");
        boolean refaster = REFASTER_FINDING.equals(f[1]);
        boolean chosen = checks.contains(refaster ? REFASTER : f[1]);
        if (build && error) {
          String where = f[2] + ":" + f[3] + ": ";
          if ("javac".equals(f[1])) {
            errors.add(where + message);
          } else if (chosen) {
            selected = true;
          } else {
            others.add(where + f[1] + ": " + message.lines().findFirst().orElse(""));
          }
        }
        if (!chosen || (!f[2].isEmpty() && !inScope(f[2]))) {
          continue;
        }
        // Refaster's message starts with the rule's name: "CharSequenceRules.CharSequenceIsEmpty: "
        String[] rule = refaster ? message.split(": ", 2) : new String[] {f[1], message};
        message = rule.length > 1 ? rule[1] : "";
        found.add(new Finding(rule[0], f[2], Long.parseLong(f[3]), Long.parseLong(f[4]), message));
      }
      if (failed && !selected && errors.isEmpty() && others.isEmpty()) {
        others.add(tsv + ": javac failed with no finding of a selected check");
      }
    }
    if (!errors.isEmpty()) {
      errors.forEach(System.err::println);
      throw fail("the code does not compile");
    }
    if (!others.isEmpty()) {
      others.forEach(System.err::println);
      throw fail("the build fails for checks that are not selected");
    }
    return List.copyOf(found);
  }

  /**
   * Builds the aspect's findings, or with checks their patches and the patch actions' findings
   * (-fix.tsv), with both if findings. The non-empty outputs.
   */
  private List<Path> build(List<String> targets, String check, boolean findings)
      throws IOException, InterruptedException {
    Path events = temp(".json");
    Path log = temp(".log");
    List<String> cmd =
        new ArrayList<>(List.of("bazel", "build", "--keep_going", "--config=errorprone"));
    cmd.add("--build_event_json_file=" + events);
    if (!check.isEmpty()) {
      cmd.addAll(
          List.of(
              "--output_groups=" + (findings ? "+" : "") + "errorprone_patch",
              "--aspects_parameters=fix=" + check));
    }
    cmd.addAll(targets);
    int status = run(cmd, log);
    if (status != 0) {
      System.err.print(Files.readString(log));
      throw fail("bazel build failed, status " + status);
    }
    Set<Path> outputs = new LinkedHashSet<>();
    try (var lines = Files.lines(events)) {
      lines
          .map(JSON::readTree)
          .flatMap(event -> event.path("namedSetOfFiles").path("files").valueStream())
          .map(file -> file.path("uri").asString())
          .filter(uri -> uri.matches(".*\\.errorprone(-fix)?\\.(tsv|patch)"))
          .map(ErrorProneFix::local)
          .filter(file -> file.toFile().length() > 0)
          .forEach(outputs::add);
    }
    return List.copyOf(outputs);
  }

  /** The file of an output. A remote cache that did not download it gives a bytestream: URI. */
  static Path local(String uri) {
    if (!uri.startsWith("file:")) {
      throw fail("the output is not local, build with --remote_download_outputs=all: " + uri);
    }
    return Path.of(URI.create(uri));
  }

  /** A temporary file, deleted when the program exits, also on Ctrl-C. */
  private static Path temp(String suffix) throws IOException {
    Path file = Files.createTempFile("errorprone", suffix);
    file.toFile().deleteOnExit();
    return file;
  }

  /**
   * Runs a command in the workspace: its output in the log, or with no log on standard error. Bazel
   * exits 8 when stopped with Ctrl-C.
   */
  private int run(List<String> cmd, @Nullable Path log) throws IOException, InterruptedException {
    ProcessBuilder process = new ProcessBuilder(cmd).directory(root.toFile());
    if (log == null) {
      process.redirectOutput(ProcessBuilder.Redirect.DISCARD);
      process.redirectError(ProcessBuilder.Redirect.INHERIT);
    } else {
      process.redirectErrorStream(true).redirectOutput(log.toFile());
    }
    int status = process.start().waitFor();
    if (status == 8 && "bazel".equals(cmd.getFirst())) {
      throw new Exit(130, "");
    }
    return status;
  }

  private static List<String> patched(Path patch) throws IOException {
    return Files.readAllLines(patch, StandardCharsets.UTF_8).stream()
        .filter(l -> l.startsWith("+++ "))
        .map(l -> l.substring(4))
        .toList();
  }

  private boolean inScope(String file) {
    return paths.isEmpty()
        || paths.stream().anyMatch(p -> file.equals(p) || file.startsWith(p + "/"));
  }

  /** The reverse of ErrorProneAction's escape, in one pass: a backslash escapes the next char. */
  static String unescape(String text) {
    return ESCAPE
        .matcher(text)
        .replaceAll(m ->
            switch (m.group(1)) {
              case "n" -> "\n";
              case "t" -> "\t";
              default -> "\\\\";
            });
  }

  /** file:line, check and message, then the counts by check (by rule collection for Refaster). */
  private static String text(List<Finding> findings) {
    StringBuilder out = new StringBuilder();
    for (Finding f : findings) {
      String message = f.message().lines().findFirst().orElse("");
      out.append(
          String.format(Locale.ROOT, "%s:%d  %s  %s%n", f.file(), f.line(), f.check(), message));
    }
    Map<String, Long> counts = new TreeMap<>();
    findings.forEach(f -> counts.merge(f.check().split("\\.", 2)[0], 1L, Long::sum));
    counts.entrySet().stream()
        .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
        .forEach(
            e -> out.append(String.format(Locale.ROOT, "%6d  %s%n", e.getValue(), e.getKey())));
    return out.append(String.format(Locale.ROOT, "%6d  open findings%n", findings.size()))
        .toString();
  }

  /** SARIF 2.1.0: one result for each finding, one rule for each check. */
  private static String sarif(List<Finding> findings) {
    ObjectNode doc = JSON.createObjectNode();
    doc.put("$schema", "https://json.schemastore.org/sarif-2.1.0.json").put("version", "2.1.0");
    ObjectNode run = doc.putArray("runs").addObject();
    ObjectNode driver = run.putObject("tool").putObject("driver").put("name", "Error Prone");
    ArrayNode rules = driver.putArray("rules");
    findings.stream()
        .map(Finding::check)
        .distinct()
        .sorted()
        .forEach(c -> rules.addObject().put("id", c));
    ArrayNode results = run.putArray("results");
    for (Finding f : findings) {
      ObjectNode result = results.addObject().put("ruleId", f.check()).put("level", "warning");
      result.putObject("message").put("text", f.message());
      ObjectNode location = result.putArray("locations").addObject().putObject("physicalLocation");
      location.putObject("artifactLocation").put("uri", f.file());
      ObjectNode region = location.putObject("region").put("startLine", f.line());
      if (f.column() > 0) {
        region.put("startColumn", f.column());
      }
    }
    return JSON.writerWithDefaultPrettyPrinter().writeValueAsString(doc) + "\n";
  }
}
