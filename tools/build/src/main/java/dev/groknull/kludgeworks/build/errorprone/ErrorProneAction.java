// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.build.errorprone;

import com.sun.tools.javac.api.ClientCodeWrapper.DiagnosticSourceUnwrapper;
import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import org.jspecify.annotations.Nullable;

/**
 * One action of the errorprone aspect: javac with Error Prone as a javac plugin, over one target's
 * sources, with the target's classpath, processors and options. It writes the diagnostics as one
 * SARIF run, and with --patch the patch that Error Prone writes for the checks in --patch-checks,
 * with paths from the execution root. A finding is data, not a failure: the action fails only when
 * it cannot run javac.
 *
 * <p>Arguments, one per line in a parameter file (the only argument, @FILE): --diagnostics FILE,
 * --patch FILE, --patch-checks A,B, then --cp, --pp, --processor, --javacopt and --src, each as
 * often as needed.
 */
public final class ErrorProneAction {

  /** The javac option that makes a warning fail the build. */
  private static final String WARNINGS_AS_ERRORS = "-Werror";

  private static final Pattern COMMA = Pattern.compile(",");
  private static final Pattern CHECK = Pattern.compile("^\\[([A-Za-z0-9_ ]+)\\] ", Pattern.DOTALL);
  private static final Path ROOT = Path.of("").toAbsolutePath();

  private @Nullable Path diagnosticsOut;
  private @Nullable Path patchOut;
  private String patchChecks = "";
  private final List<String> classpath = new ArrayList<>();
  private final List<String> processorpath = new ArrayList<>();
  private final List<String> processors = new ArrayList<>();
  private final List<String> javacopts = new ArrayList<>();
  private final List<Path> sources = new ArrayList<>();
  private boolean werror;

  private ErrorProneAction(List<String> args) {
    for (int i = 0; i + 1 < args.size(); i += 2) {
      String value = args.get(i + 1);
      switch (args.get(i)) {
        case "--diagnostics" -> diagnosticsOut = Path.of(value);
        case "--patch" -> patchOut = Path.of(value);
        case "--patch-checks" -> patchChecks = value;
        case "--cp" -> classpath.add(value);
        case "--pp" -> processorpath.add(value);
        case "--processor" -> processors.add(value);
        case "--javacopt" -> javacopts.add(value);
        case "--src" -> sources.add(Path.of(value));
        default -> throw new IllegalArgumentException("unknown argument " + args.get(i));
      }
    }
  }

  public static void main(String[] argv) throws IOException {
    new ErrorProneAction(Files.readAllLines(Path.of(argv[0].substring(1)))).run();
  }

  private void run() throws IOException {
    Path diagnosticsFile = diagnosticsOut;
    if (diagnosticsFile == null) {
      throw new IllegalArgumentException("--diagnostics is required");
    }
    Path work = Files.createTempDirectory("errorprone");
    // The resource is the finally block: a failure to delete is suppressed in the first failure.
    try (Closeable _ = () -> delete(work)) {
      compile(work, diagnosticsFile);
    }
  }

  private void compile(Path work, Path diagnosticsFile) throws IOException {
    Path patchDir = Files.createDirectories(work.resolve("patch"));
    JavaCompiler javac = ToolProvider.getSystemJavaCompiler();
    DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
    StringWriter javacOut = new StringWriter();
    List<String> options = options(work, patchDir);
    boolean ok;
    try (StandardJavaFileManager files =
        javac.getStandardFileManager(diagnostics, Locale.ROOT, StandardCharsets.UTF_8)) {
      var units = files.getJavaFileObjectsFromPaths(sources);
      ok = javac.getTask(javacOut, files, diagnostics, options, null, units).call();
    }
    Sarif.Run run = sarif(diagnostics.getDiagnostics(), javacOut.toString(), ok);
    Files.writeString(
        diagnosticsFile, Sarif.write(Sarif.log(List.of(run))), StandardCharsets.UTF_8);
    Path patchFile = patchOut;
    if (patchFile != null) {
      Files.writeString(patchFile, patch(patchDir), StandardCharsets.UTF_8);
    }
  }

  /**
   * javac's options: Error Prone's go into -Xplugin. -Werror goes, because javac fails on any
   * warning and Error Prone writes no patch when javac fails; {@link #werror} applies the rule of
   * JavaBuilder in its place. The generated sources go under _javac, which -XepExcludedPaths leaves
   * out, as in JavaBuilder. The findings action disables Error Prone's warnings, so that it reports
   * only the checks that the build turns on; a check named at WARN or ERROR still reports.
   */
  private List<String> options(Path work, Path patchDir) throws IOException {
    List<String> plugin = new ArrayList<>(List.of("ErrorProne"));
    if (patchChecks.isEmpty()) {
      plugin.add("-XepDisableAllWarnings");
    }
    List<String> options = new ArrayList<>();
    for (String opt : javacopts) {
      if (opt.startsWith("-Xep")) {
        plugin.add(opt);
      } else if (WARNINGS_AS_ERRORS.equals(opt)) {
        werror = true;
      } else {
        options.add(opt);
      }
    }
    if (!patchChecks.isEmpty()) {
      for (String check : COMMA.splitAsStream(patchChecks).toList()) {
        String enabled = "-Xep:" + Pattern.quote(check) + "(:(ERROR|WARN))?";
        if (plugin.stream().noneMatch(p -> p.matches(enabled))) {
          plugin.add("-Xep:" + check + ":WARN");
        }
      }
      plugin.add("-XepPatchChecks:" + patchChecks);
      plugin.add("-XepPatchLocation:" + patchDir.toAbsolutePath());
    }
    Path classes = Files.createDirectories(work.resolve("classes"));
    Path generated = Files.createDirectories(work.resolve("_javac/generated"));
    options.addAll(List.of("-d", classes.toString(), "-s", generated.toString(), "-implicit:none"));
    options.addAll(List.of("-XDcompilePolicy=simple", "--should-stop=ifError=FLOW"));
    options.addAll(List.of("-Xmaxerrs", "100000", "-Xmaxwarns", "100000"));
    options.addAll(List.of("-cp", String.join(File.pathSeparator, classpath)));
    options.addAll(List.of("-processorpath", String.join(File.pathSeparator, processorpath)));
    if (processors.isEmpty()) {
      options.add("-proc:none");
    } else {
      options.addAll(List.of("-processor", String.join(",", processors)));
    }
    options.add("-Xplugin:" + String.join(" ", plugin));
    return options;
  }

  /**
   * JavaBuilder's -Werror (WerrorCustomOption): a warning is an error only when it has a lint
   * category, so Error Prone's warnings and javac's other notes stay warnings.
   */
  private boolean werror(Diagnostic<? extends JavaFileObject> d) {
    return werror
        && (d.getKind() == Diagnostic.Kind.WARNING
            || d.getKind() == Diagnostic.Kind.MANDATORY_WARNING)
        && d instanceof DiagnosticSourceUnwrapper unwrapped
        && unwrapped.d.getLintCategory() != null;
  }

  /**
   * One result for each diagnostic, with the check as its rule ("javac" for javac's own). The
   * invocation is not successful when javac or JavaBuilder's -Werror fails; javac's other output is
   * a notification.
   */
  private Sarif.Run sarif(List<Diagnostic<? extends JavaFileObject>> all, String out, boolean ok) {
    List<Sarif.Result> results = new ArrayList<>(all.size());
    boolean failed = !ok;
    for (Diagnostic<? extends JavaFileObject> d : all) {
      boolean error = werror(d);
      failed |= error;
      String message = d.getMessage(Locale.ROOT);
      Matcher m = CHECK.matcher(message);
      boolean named = m.find();
      String check = named ? m.group(1) : "javac";
      JavaFileObject source = d.getSource();
      List<Sarif.Location> at =
          source == null
              ? List.of()
              : List.of(
                  Sarif.location(
                      relative(Path.of(source.toUri())), d.getLineNumber(), d.getColumnNumber()));
      String level = level(error ? Diagnostic.Kind.ERROR : d.getKind());
      String text = named ? message.substring(m.end()) : message;
      results.add(new Sarif.Result(check, level, new Sarif.Message(text), at));
    }
    List<Sarif.Notification> notes =
        out.isBlank()
            ? List.of()
            : List.of(new Sarif.Notification("note", new Sarif.Message(out.strip())));
    return Sarif.run(null, new Sarif.Invocation(!failed, notes), results);
  }

  private static String level(Diagnostic.Kind kind) {
    return switch (kind) {
      case ERROR -> "error";
      case WARNING, MANDATORY_WARNING -> "warning";
      case NOTE, OTHER -> "note";
    };
  }

  /**
   * Error Prone's patch, with each path relative to the execution root (the workspace root, for a
   * source file) in place of the patch's folder.
   */
  private static String patch(Path patchDir) throws IOException {
    Path patch = patchDir.resolve("error-prone.patch");
    if (!Files.exists(patch)) {
      return "";
    }
    StringBuilder text = new StringBuilder();
    for (String line : Files.readAllLines(patch, StandardCharsets.UTF_8)) {
      boolean header = line.startsWith("--- ") || line.startsWith("+++ ");
      String path = header ? relative(patchDir.resolve(line.substring(4)).normalize()) : "";
      text.append(header ? line.substring(0, 4) + path : line).append('\n');
    }
    return text.toString();
  }

  private static String relative(Path file) {
    Path abs = file.toAbsolutePath();
    return abs.startsWith(ROOT) ? ROOT.relativize(abs).toString() : abs.toString();
  }

  private static void delete(Path dir) throws IOException {
    try (Stream<Path> walk = Files.walk(dir)) {
      for (Path path : walk.sorted(Comparator.reverseOrder()).toList()) {
        Files.delete(path);
      }
    }
  }
}
