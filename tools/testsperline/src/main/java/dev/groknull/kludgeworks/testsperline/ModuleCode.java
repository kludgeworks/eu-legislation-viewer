// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.testsperline;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.zip.ZipInputStream;
import org.jacoco.core.analysis.Analyzer;
import org.jacoco.core.analysis.CoverageBuilder;
import org.jacoco.core.analysis.IClassCoverage;
import org.jacoco.core.analysis.ICounter;
import org.jacoco.core.analysis.IMethodCoverage;
import org.jacoco.core.data.ExecutionDataStore;
import org.jacoco.core.internal.data.CRC64;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Type;

/**
 * The production classes of one module: their methods and the lines of each method. A lambda counts
 * with the method around it. A static initialiser is left out: it runs one time in a JVM, for the
 * first test that needs its class. A line of Kotlin that holds only brackets is left out: the
 * Compose compiler puts its group code there. The prefix is the folder of the module in a jar.
 *
 * <p>Generated code is left out. A class is generated when its source file is not in the source
 * folders: an annotation processor (the builders of record-builder) or the build (the jOOQ tables,
 * the version classes) wrote it. JaCoCo's filters already leave out synthetic and bridge methods,
 * but not lambdas.
 */
final class ModuleCode {
  private static final Pattern JAVA_LAMBDA = Pattern.compile("lambda\\$(.+)\\$\\d+");
  private static final Pattern KOTLIN_LAMBDA = Pattern.compile("(.+?)\\$lambda\\$\\d+.*");
  private static final Pattern ONLY_BRACKETS = Pattern.compile("[\\s{}()]*");

  /** A method of the module. A line is {@code <file>:<number>}, the file from the package down. */
  record Method(String key, String ring, SortedSet<String> lines) {}

  /** What one test hits: the keys of the methods and the lines. */
  record Hits(Set<String> methods, Set<String> lines) {}

  private final String prefix;
  private final List<Path> sources;
  private final Map<Long, byte[]> classes = new HashMap<>();
  private final Set<String> names = new HashSet<>();
  private final SortedMap<String, Method> methods = new TreeMap<>();
  private final Map<String, String> keys = new HashMap<>();
  private final Map<Path, List<String>> texts = new HashMap<>();
  private final SortedSet<String> generated = new TreeSet<>();

  ModuleCode(String prefix, List<Path> sources) {
    this.prefix = prefix;
    this.sources = List.copyOf(sources);
  }

  void addJar(Path jar) throws IOException {
    try (var zip = new ZipInputStream(Files.newInputStream(jar))) {
      for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
        if (entry.getName().startsWith(prefix) && entry.getName().endsWith(".class")) {
          addClass(zip.readAllBytes());
        }
      }
    }
  }

  void addClass(byte[] bytes) throws IOException {
    var reader = new ClassReader(bytes);
    var name = reader.getClassName();
    var builder = new CoverageBuilder();
    new Analyzer(new ExecutionDataStore(), builder).analyzeClass(bytes, name);
    if (builder.getClasses().stream().anyMatch(type -> !hasSource(type))) {
      generated.add(name.substring(Math.min(prefix.length(), name.length())));
      return;
    }
    classes.put(CRC64.classId(bytes), bytes);
    names.add(name);
    var ring = ring(name, reader.getInterfaces());
    for (var type : builder.getClasses()) {
      var all = type.getMethods();
      for (var method : all) {
        enclosing(method, all)
            .ifPresent(around -> {
              var key = key(type, around);
              keys.put(name + "." + method.getName() + method.getDesc(), key);
              methods
                  .computeIfAbsent(key, k -> new Method(k, ring, new TreeSet<>()))
                  .lines()
                  .addAll(lines(type, method, false));
            });
      }
    }
  }

  SortedMap<String, Method> methods() {
    return methods;
  }

  /** The generated classes that are left out, from the package of the module down. */
  SortedSet<String> generated() {
    return generated;
  }

  /** Returns what the probes of one test hit in this module. */
  Hits hits(ExecutionDataStore store) throws IOException {
    var builder = new CoverageBuilder();
    var analyzer = new Analyzer(store, builder);
    for (var data : store.getContents()) {
      var bytes = classes.get(data.getId());
      if (bytes != null && data.hasHits()) {
        analyzer.analyzeClass(bytes, data.getName());
      } else if (bytes == null && data.hasHits() && names.contains(data.getName())) {
        System.err.println(
            "testsperline: the test ran another class file than the jar's: " + data.getName());
      }
    }
    var hit = new Hits(new TreeSet<>(), new TreeSet<>());
    for (var type : builder.getClasses()) {
      for (var method : type.getMethods()) {
        var key = keys.get(type.getName() + "." + method.getName() + method.getDesc());
        if (key != null && method.getMethodCounter().getCoveredCount() > 0) {
          hit.methods().add(key);
          hit.lines().addAll(lines(type, method, true));
        }
      }
    }
    return hit;
  }

  private static final String CLASS_INITIALIZER = "<clinit>";
  // In the name of a lambda, the method around it when that is the static initializer.
  private static final String STATIC_LAMBDA = "static";

  /** The method that a method counts with: itself, or for a lambda the method around it. */
  private static Optional<IMethodCoverage> enclosing(
      IMethodCoverage method, Collection<IMethodCoverage> all) {
    if (CLASS_INITIALIZER.equals(method.getName())) {
      return Optional.empty();
    }
    var java = JAVA_LAMBDA.matcher(method.getName());
    var kotlin = KOTLIN_LAMBDA.matcher(method.getName());
    String around;
    if (java.matches()) {
      around = "new".equals(java.group(1)) ? "<init>" : java.group(1);
    } else if (kotlin.matches()) {
      around = kotlin.group(1);
    } else {
      return Optional.of(method);
    }
    if (STATIC_LAMBDA.equals(around)) {
      return Optional.empty();
    }
    var named = all.stream().filter(m -> m.getName().equals(around)).toList();
    return named.stream()
        .filter(m ->
            m.getFirstLine() <= method.getFirstLine() && method.getFirstLine() <= m.getLastLine())
        .findFirst()
        .or(() -> named.stream().findFirst())
        .or(() -> Optional.of(method));
  }

  private String key(IClassCoverage type, IMethodCoverage method) {
    var arguments =
        Arrays.stream(Type.getArgumentTypes(method.getDesc()))
            .map(t -> {
              var className = t.getClassName();
              return className.substring(className.lastIndexOf('.') + 1);
            })
            .collect(Collectors.joining(","));
    return type.getName().substring(prefix.length())
        + "."
        + method.getName()
        + "("
        + arguments
        + ")";
  }

  /** The lines of a method with code, or with code that ran when {@code covered}. */
  private Set<String> lines(IClassCoverage type, IMethodCoverage method, boolean covered) {
    var lines = new TreeSet<String>();
    var file = type.getPackageName() + "/" + type.getSourceFileName();
    for (int number = method.getFirstLine();
        number > 0 && number <= method.getLastLine();
        number++) {
      var line = method.getLine(number);
      var counts =
          covered
              ? line.getStatus() == ICounter.FULLY_COVERED
                  || line.getStatus() == ICounter.PARTLY_COVERED
              : line.getInstructionCounter().getTotalCount() > 0;
      if (counts && !onlyBrackets(file, number)) {
        lines.add(file.substring(Math.min(prefix.length(), file.length())) + ":" + number);
      }
    }
    return lines;
  }

  private boolean hasSource(IClassCoverage type) {
    var file = type.getSourceFileName();
    return file != null
        && sources.stream()
            .anyMatch(
                folder -> Files.isRegularFile(folder.resolve(type.getPackageName()).resolve(file)));
  }

  private boolean onlyBrackets(String file, int number) {
    if (!file.endsWith(".kt")) {
      return false;
    }
    var text = texts.computeIfAbsent(Path.of(file), this::read);
    return number <= text.size() && onlyBrackets(text.get(number - 1));
  }

  static boolean onlyBrackets(String line) {
    return ONLY_BRACKETS.matcher(line).matches();
  }

  private List<String> read(Path file) {
    for (var folder : sources) {
      var path = folder.resolve(file);
      if (Files.isRegularFile(path)) {
        try {
          return Files.readAllLines(path);
        } catch (IOException e) {
          throw new UncheckedIOException(e);
        }
      }
    }
    return List.of();
  }

  /**
   * The ring of a class: "rule" for a rule record, "domain" for the base package of the module and
   * its packages {@code model} and {@code attribution} (the domain ring), else "other".
   */
  private String ring(String name, String... interfaces) {
    if (Arrays.stream(interfaces).anyMatch(type -> type.endsWith("/rules/Rule"))) {
      return "rule";
    }
    var rest = name.substring(prefix.length());
    return !rest.contains("/") || rest.startsWith("model/") || rest.startsWith("attribution/")
        ? "domain"
        : "other";
  }
}
