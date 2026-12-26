// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.build.rules;

import io.cucumber.messages.types.GherkinDocument;
import io.cucumber.messages.types.Rule;
import io.cucumber.messages.types.Tag;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.jar.Attributes;
import java.util.jar.JarFile;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import org.jspecify.annotations.Nullable;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Ties the business rules to the records that apply them. A rule is a record that implements the
 * contract {@code Rule} of the viewer. Its name is the name of its type in kebab case, without a
 * final "Rule". Its group is the feature that has a rule of that name, and the name starts the
 * title of that rule ({@code Rule: tags-else-cellar · ...}). A record with the name of a feature is
 * the rule of that feature.
 *
 * <p>This class finds the rule records on the classpath, checks them against the rules of the
 * features in both directions, and saves them for the wiki ({@value #FILE}, next to the run's
 * messages). It reads the contract by its name, so the tools do not depend on the viewer.
 *
 * <p>The check proves that each rule of a feature has one record, and that each record has a rule.
 * It does not prove that the code that asks a rule makes no decision about the law that no rule
 * states. A review of the code finds such a decision.
 *
 * <p>A rule's method reaches no other rule's method, directly or through another type. It can only
 * take a function as a parameter. {@link RuleCalls} finds where a method breaks this, from the
 * class files. Each such place fails the check.
 */
public final class RulesApplied {
  /** The contract of a rule: a record whose components are its facts. */
  static final String RULE = "dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule";

  /** The JSON file, next to a run's messages, that gives the records that apply each rule. */
  public static final String FILE = "rules-applied.json";

  /** The packages whose classes are read: the viewer's. */
  public static final String PACKAGE = "dev.groknull.kludgeworks.eu.legislation.";

  /** The names that a scan of the viewer reads. */
  public static final Names VIEWER = new Names(PACKAGE, RULE);

  private static final JsonMapper MAPPER =
      JsonMapper.builder()
          .enable(SerializationFeature.INDENT_OUTPUT)
          .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
          .build();

  private static final TypeReference<List<Applied>> APPLIED_LIST = new TypeReference<>() {};

  private RulesApplied() {}

  /**
   * The names that a scan reads, as binary names.
   *
   * @param prefix the start of the names of the classes that it reads
   * @param rule the contract that each rule record implements
   */
  public record Names(String prefix, String rule) {}

  /**
   * A record that applies a rule. A file of an earlier release can have more fields: the reader
   * ignores them.
   *
   * @param group the rule's group, from the name of its feature file: {@code WHO_MADE_A_CHANGE}.
   *     Empty until {@link #grouped} finds the feature.
   * @param name the rule's name in its group: {@code tags-else-cellar}
   * @param type the binary name of the record, for example {@code
   *     ...attribution.WhoMadeAChange$CorrigendumCorrects}
   */
  public record Applied(String group, String name, String type) {

    /** Returns the rule that it applies: its group and its name. */
    public String rule() {
      return key(group, name);
    }

    /** Returns how the wiki and the check name it: the record without its package. */
    public String shown() {
      return simple(type);
    }

    /** Returns the path of its source file, from the root of the sources. */
    public String source() {
      var outer = type.contains("$") ? type.substring(0, type.indexOf('$')) : type;
      return outer.replace('.', '/') + ".java";
    }
  }

  /**
   * What a scan found: the rule records, the classes that it could not read, and the types that
   * implement the contract but are not records. A class that it could not read can hide a rule, so
   * a check that finds such a class fails.
   *
   * @param notRecords the types that implement the contract and are not records, as {@link #simple}
   *     names them
   */
  public record Scan(List<Applied> applied, List<String> unread, List<String> notRecords) {}

  /** Returns a binary name without its package, as {@code Outer.Inner}. */
  static String simple(String binaryName) {
    return binaryName.substring(binaryName.lastIndexOf('.') + 1).replace('$', '.');
  }

  /** Returns how a rule is known across the features: its group and its name. */
  public static String key(String group, String name) {
    return group + "/" + name;
  }

  /** Returns the group of the rules of a feature, from the name of its file. */
  public static String group(GherkinDocument document) {
    var uri = document.getUri().orElse("");
    var file = uri.substring(uri.lastIndexOf('/') + 1).replaceFirst("\\.feature$", "");
    return file.toUpperCase(Locale.ROOT).replace('-', '_');
  }

  /** Finds the rule records of the viewer that {@code loader} has. */
  public static Scan scan(ClassLoader loader) {
    return scan(loader, VIEWER);
  }

  /** Finds the rule records that {@code loader} has, by {@code names}. */
  static Scan scan(ClassLoader loader, Names names) {
    var applied = new ArrayList<Applied>();
    var unread = new ArrayList<String>();
    var notRecords = new ArrayList<String>();
    var rule = load(names.rule(), loader);
    for (var name : classes(names.prefix())) {
      try {
        var type = Class.forName(name, false, loader);
        if (rule == null || !rule.isAssignableFrom(type) || type.isInterface()) {
          continue;
        }
        if (type.isRecord()) {
          applied.add(new Applied("", ruleName(type), name));
        } else {
          notRecords.add(simple(name));
        }
      } catch (ClassNotFoundException | LinkageError e) {
        unread.add(name + ": " + e);
      }
    }
    applied.sort(Comparator.comparing(Applied::name).thenComparing(Applied::shown));
    return new Scan(List.copyOf(applied), List.copyOf(unread), List.copyOf(notRecords));
  }

  private static @Nullable Class<?> load(String name, ClassLoader loader) {
    try {
      return Class.forName(name, false, loader);
    } catch (ClassNotFoundException | LinkageError e) {
      return null;
    }
  }

  /** Returns the name of a rule: its type in kebab case, without "Rule" at the end. */
  static String ruleName(Class<?> type) {
    var simple = type.getSimpleName().replaceFirst("(?<=.)Rule$", "");
    return simple.replaceAll("(?<=.)(?=\\p{Lu})", "-").toLowerCase(Locale.ROOT);
  }

  /**
   * Returns {@code applied}, with the group of each record that has none: the feature that has a
   * rule of its name, or the feature of its name. A rule of no feature or of two features keeps no
   * group.
   */
  public static List<Applied> grouped(List<Applied> applied, List<GherkinDocument> documents) {
    var byName = new LinkedHashMap<String, Set<String>>();
    RulesWiki.rules(documents)
        .values()
        .forEach(
            each -> byName.computeIfAbsent(each.id(), id -> new TreeSet<>()).add(each.group()));
    var features = documents.stream().map(RulesApplied::group).collect(Collectors.toSet());
    return applied.stream()
        .map(each -> {
          if (!each.group().isEmpty()) {
            return each;
          }
          var groups = byName.getOrDefault(each.name(), Set.of());
          // A rule with the name of its feature is the rule of the whole feature.
          var feature = feature(each.name());
          if (groups.isEmpty() && features.contains(feature)) {
            groups = Set.of(feature);
          }
          return groups.size() == 1
              ? new Applied(groups.iterator().next(), each.name(), each.type())
              : each;
        })
        .toList();
  }

  /** Returns whether a record has the name of its feature: the feature's rule. */
  public static boolean isFeatureRule(Applied applied) {
    return applied.group().equals(feature(applied.name()));
  }

  private static String feature(String name) {
    return name.toUpperCase(Locale.ROOT).replace('-', '_');
  }

  /**
   * Checks the rule records against the rules of {@code documents}, in both directions. Each rule
   * has one record that applies it, unless all its examples are known bugs: the domain does not
   * apply such a rule yet. Each record has the name of a rule that one feature has, or the name of
   * a feature. A rule name is in one feature only.
   */
  public static List<String> check(List<GherkinDocument> documents, Scan scan) {
    var errors = new ArrayList<String>();
    scan.unread().forEach(each -> errors.add("could not read " + each));
    scan.notRecords().forEach(each -> errors.add(each + " implements Rule: a rule is a record"));
    var rules = RulesWiki.rules(documents);
    var names = new TreeMap<String, List<String>>();
    rules
        .values()
        .forEach(
            each -> names.computeIfAbsent(each.id(), id -> new ArrayList<>()).add(each.feature()));
    names.forEach((name, features) -> {
      if (features.size() > 1) {
        errors.add(
            "the features "
                + String.join(", ", features)
                + " each have a rule "
                + name
                + ": give each rule a name that no other feature has");
      }
    });
    var applied = grouped(scan.applied(), documents);
    applied.stream()
        .filter(each -> each.group().isEmpty())
        .forEach(each ->
            errors.add(
                each.shown()
                    + " is the rule "
                    + each.name()
                    + ", but no feature has a rule of that name: rename the record"));
    var byRule = new LinkedHashMap<String, List<Applied>>();
    applied.forEach(
        each -> byRule.computeIfAbsent(each.rule(), rule -> new ArrayList<>()).add(each));
    for (var each : rules.entrySet()) {
      var text = each.getValue();
      var records = byRule.get(each.getKey());
      if (records == null) {
        if (!onlyKnownBugs(text.rule())) {
          errors.add(
              text.id()
                  + " ("
                  + text.feature()
                  + ") has no record that applies it: make a record "
                  + type(text.id())
                  + " that implements Rule");
        }
      } else if (records.size() > 1) {
        errors.add(
            text.id()
                + " has "
                + records.size()
                + " records: "
                + String.join(", ", records.stream().map(Applied::shown).toList())
                + ": one record applies a rule");
      }
    }
    return errors;
  }

  /** Returns the type name of a rule name: {@code TagsElseCellar} for {@code tags-else-cellar}. */
  private static String type(String name) {
    var type = new StringBuilder();
    for (var word : name.split("-", -1)) {
      if (!word.isEmpty()) {
        type.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
      }
    }
    return type.toString();
  }

  /** Returns whether each example of {@code rule} is a known bug. */
  static boolean onlyKnownBugs(Rule rule) {
    if (tagged(rule.getTags())) {
      return true;
    }
    var examples =
        rule.getChildren().stream().flatMap(child -> child.getScenario().stream()).toList();
    return !examples.isEmpty() && examples.stream().allMatch(each -> tagged(each.getTags()));
  }

  private static boolean tagged(List<Tag> tags) {
    return tags.stream().anyMatch(tag -> tag.getName().equals(RulesWiki.KNOWN_BUG));
  }

  /** Saves the rule records for the wiki as a JSON array, one object for each record. */
  public static void write(Path file, List<Applied> applied) throws IOException {
    try (var out = Files.newOutputStream(file)) {
      MAPPER.writeValue(out, applied);
    } catch (JacksonException e) {
      throw new IOException("Cannot write " + file, e);
    }
  }

  /**
   * Saves the rule records for the wiki ({@link #write}), each with the group of the feature in
   * {@code documents} that has its name ({@link #grouped}).
   */
  public static void save(Path file, List<Applied> applied, List<GherkinDocument> documents)
      throws IOException {
    write(file, grouped(applied, documents));
  }

  /** Reads the rule records that {@link #write} saved. A file that is not there has none. */
  public static List<Applied> read(Path file) throws IOException {
    if (!Files.exists(file)) {
      return List.of();
    }
    try (var in = Files.newInputStream(file)) {
      return MAPPER.readValue(in, APPLIED_LIST);
    } catch (JacksonException e) {
      throw new IOException("Cannot read " + file, e);
    }
  }

  /** Returns the records that apply each rule, by {@link #key}, each once. */
  static Map<String, List<Applied>> byRule(Collection<Applied> applied) {
    var byRule = new LinkedHashMap<String, Set<Applied>>();
    applied.forEach(
        each -> byRule.computeIfAbsent(each.rule(), rule -> new LinkedHashSet<>()).add(each));
    var result = new LinkedHashMap<String, List<Applied>>();
    byRule.forEach((rule, each) -> result.put(rule, List.copyOf(each)));
    return result;
  }

  /**
   * Returns the binary names of the classes on the classpath that start with {@code prefix}. Bazel
   * can give a classpath as one jar whose manifest names the others, so the manifest's Class-Path
   * is read too.
   */
  static Set<String> classes(String prefix) {
    var names = new TreeSet<String>();
    var seen = new LinkedHashSet<Path>();
    var queue = new ArrayList<Path>();
    for (var entry : System.getProperty("java.class.path", "").split(File.pathSeparator, -1)) {
      if (!entry.isBlank()) {
        queue.add(Path.of(entry).toAbsolutePath().normalize());
      }
    }
    var start = prefix.replace('.', '/');
    while (!queue.isEmpty()) {
      var path = queue.removeFirst();
      if (!seen.add(path) || !Files.exists(path)) {
        continue;
      }
      if (Files.isDirectory(path)) {
        try (Stream<Path> files = Files.walk(path)) {
          files
              .map(file -> path.relativize(file).toString().replace(File.separatorChar, '/'))
              .filter(file -> file.startsWith(start) && file.endsWith(".class"))
              .filter(file -> !file.endsWith("-info.class"))
              .forEach(file -> names.add(className(file)));
        } catch (IOException e) {
          throw new IllegalStateException("Cannot read " + path, e);
        }
        continue;
      }
      if (!path.toString().endsWith(".jar")) {
        continue;
      }
      try (var jar = new JarFile(path.toFile())) {
        var manifest = jar.getManifest();
        if (manifest != null) {
          var classPath = manifest.getMainAttributes().getValue(Attributes.Name.CLASS_PATH);
          if (classPath != null) {
            var base = path.getParent();
            for (var each : classPath.trim().split("\\s+", -1)) {
              var next =
                  each.startsWith("file:")
                      ? Path.of(URI.create(each))
                      : base == null ? Path.of(each) : base.resolve(each);
              queue.add(next.toAbsolutePath().normalize());
            }
          }
        }
        jar.stream()
            .map(ZipEntry::getName)
            .filter(file -> file.startsWith(start) && file.endsWith(".class"))
            .filter(file -> !file.endsWith("-info.class"))
            .forEach(file -> names.add(className(file)));
      } catch (IOException e) {
        throw new IllegalStateException("Cannot read " + path, e);
      }
    }
    return names;
  }

  private static String className(String file) {
    return file.substring(0, file.length() - ".class".length()).replace('/', '.');
  }
}
