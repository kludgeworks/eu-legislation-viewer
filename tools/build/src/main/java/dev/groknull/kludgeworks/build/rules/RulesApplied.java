// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.build.rules;

import io.cucumber.messages.types.GherkinDocument;
import io.cucumber.messages.types.Rule;
import io.cucumber.messages.types.Tag;
import java.io.File;
import java.io.IOException;
import java.lang.annotation.Annotation;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Modifier;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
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
 * Ties the business rules to the classes that apply them. A class that implements {@code Rule} gets
 * its group and its name from its own mark ({@code @Kludgement(group = ..., name = ...)}), else
 * from the nearest interface that it implements, and its rule point is the nearest marked interface
 * that extends {@code Rule}. The group is the rule's feature, and the name starts the rule's title
 * ({@code Rule: tags-else-cellar · ...}).
 *
 * <p>This class finds those marks on the classpath, checks them against the rules of the features
 * in both directions, checks the order and the default of each rule point, and saves the marks for
 * the wiki ({@value #FILE}, next to the run's messages). It reads the marks and {@code @Order} by
 * their names, so the tools do not depend on the viewer.
 *
 * <p>The check proves two things: a mark is only on a rule class or a rule point, and each rule of
 * a feature has a class. It does not prove that no caller of a rule point makes a decision about
 * the law that no rule states. A review of the code finds such a decision.
 *
 * <p>A rule's method reaches no other rule's method, directly or through another type. It can only
 * take a function as a parameter. {@link RuleCalls} finds where a method breaks this, from the
 * class files. Each such place fails the check.
 */
public final class RulesApplied {
  /** The mark on a rule class or a rule point. */
  static final String MARK = "dev.groknull.kludgeworks.eu.legislation.rules.Kludgement";

  /** The contract of a rule that is a value: a record whose components are its facts. */
  static final String VALUE_RULE = "dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule";

  /** The form of a rule that is a value. It is its own point, and it has no order. */
  static final String VALUE = "VALUE";

  /** The JSON file, next to a run's messages, that gives the classes that apply each rule. */
  public static final String FILE = "rules-applied.json";

  /** The packages whose classes are read: the viewer's. */
  public static final String PACKAGE = "dev.groknull.kludgeworks.eu.legislation.";

  /** The names that a scan of the viewer reads. */
  public static final Names VIEWER =
      new Names(
          PACKAGE,
          MARK,
          "dev.groknull.kludgeworks.eu.legislation.rules.Rule",
          "org.springframework.core.annotation.Order",
          "org.springframework.plugin.core.PluginRegistry",
          VALUE_RULE);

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
   * @param mark the mark of a rule class or a rule point
   * @param rule the contract that each rule class implements
   * @param order the annotation that gives the place of a class in its point
   * @param registry the registry of rule points, which a rule does not ask
   * @param valueRule the contract that each rule that is a value implements
   */
  public record Names(
      String prefix, String mark, String rule, String order, String registry, String valueRule) {
    /** Makes the names of a scan whose rules that are values have the viewer's contract. */
    public Names(String prefix, String mark, String rule, String order, String registry) {
      this(prefix, mark, rule, order, registry, VALUE_RULE);
    }
  }

  /**
   * A class that applies a rule. A file of an earlier release can also have a method, with no point
   * and no form: it reads as its class.
   *
   * @param group the rule's group, as the enum names it: {@code WHO_MADE_A_CHANGE}
   * @param name the rule's name in its group: {@code tags-else-cellar}
   * @param type the binary name of the class, for example {@code
   *     ...attribution.WhoMadeAChange$CorrigendumCorrects}
   * @param point the binary name of the rule point of the class. Null only in an earlier file.
   * @param order the number of {@code @Order} on the class, or null if it has none
   * @param form the form of the rule point, as the enum names it. Null only in an earlier file.
   */
  public record Applied(
      String group,
      String name,
      String type,
      @Nullable String point,
      @Nullable Integer order,
      @Nullable String form) {

    /** Returns the rule that it applies: its group and its name. */
    public String rule() {
      return key(group, name);
    }

    /** Returns how the wiki and the check name it: the class without its package. */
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
   * What a scan found: the marks, the classes that it could not read, and the problems of the rule
   * classes and points. A class that it could not read can hide a mark, so a check that finds such
   * a class fails.
   */
  public record Scan(List<Applied> applied, List<String> unread, List<String> problems) {
    public Scan(List<Applied> applied, List<String> unread) {
      this(applied, unread, List.of());
    }
  }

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

  /** Finds the marks on the classes of the viewer that {@code loader} has. */
  public static Scan scan(ClassLoader loader) {
    return scan(loader, VIEWER);
  }

  /** Finds the marks and the rule classes that {@code loader} has, by {@code names}. */
  static Scan scan(ClassLoader loader, Names names) {
    var applied = new ArrayList<Applied>();
    var unread = new ArrayList<String>();
    var problems = new ArrayList<String>();
    var defaults = new HashSet<String>();
    var rule = load(names.rule(), loader);
    var valueRule = load(names.valueRule(), loader);
    for (var name : classes(names.prefix())) {
      try {
        var type = Class.forName(name, false, loader);
        if (annotation(type, names.mark()) != null
            && (rule == null || !rule.isAssignableFrom(type))) {
          problems.add(
              simple(name)
                  + " has @Kludgement, but it is not a Rule: a stated decision is outside a rule"
                  + " class: move it into a class that implements Rule");
        }
        if (valueRule != null && isRuleClass(type, valueRule)) {
          applied.add(new Applied("", valueName(type), name, name, null, VALUE));
        }
        if (rule != null && isRuleClass(type, rule)) {
          applied.add(ruleClass(type, rule, names, problems));
          if (Arrays.stream(type.getDeclaredMethods())
              .noneMatch(each -> each.getName().equals("supports"))) {
            defaults.add(name);
          }
        }
      } catch (ClassNotFoundException | LinkageError e) {
        unread.add(name + ": " + e);
      }
    }
    applied.sort(Comparator.comparing(Applied::rule).thenComparing(Applied::shown));
    problems.addAll(points(applied, defaults));
    return new Scan(List.copyOf(applied), List.copyOf(unread), List.copyOf(problems));
  }

  private static @Nullable Class<?> load(String name, ClassLoader loader) {
    try {
      return Class.forName(name, false, loader);
    } catch (ClassNotFoundException | LinkageError e) {
      return null;
    }
  }

  /**
   * Returns the name of a rule that is a value: its type in kebab case, without "Rule" at the end.
   */
  static String valueName(Class<?> type) {
    var simple = type.getSimpleName().replaceFirst("(?<=.)Rule$", "");
    return simple.replaceAll("(?<=.)(?=\\p{Lu})", "-").toLowerCase(Locale.ROOT);
  }

  /**
   * Returns {@code applied}, with the group of each rule that is a value: the feature that has a
   * rule of its name. A rule of no feature or of two features keeps no group.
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
          var groups = byName.getOrDefault(each.name(), Set.of());
          // A rule with the name of its feature is the rule of the whole feature.
          var feature = each.name().toUpperCase(Locale.ROOT).replace('-', '_');
          if (groups.isEmpty() && features.contains(feature)) {
            groups = Set.of(feature);
          }
          return VALUE.equals(each.form()) && each.group().isEmpty() && groups.size() == 1
              ? new Applied(
                  groups.iterator().next(), each.name(), each.type(), each.point(), null, VALUE)
              : each;
        })
        .toList();
  }

  /** Returns whether a rule that is a value has the name of its feature: the feature's rule. */
  public static boolean isFeatureRule(Applied applied) {
    return VALUE.equals(applied.form())
        && applied.group().equals(applied.name().toUpperCase(Locale.ROOT).replace('-', '_'));
  }

  private static boolean isRuleClass(Class<?> type, Class<?> rule) {
    return rule.isAssignableFrom(type)
        && !type.isInterface()
        && !Modifier.isAbstract(type.getModifiers());
  }

  /**
   * Returns the mark of a rule class: its group and its name from the nearest level that has them,
   * its point, its order and the form of its point. Adds a problem for a mark with more than one
   * group, for a group or a name that no level has or that two marks of one level have, and for two
   * marked points at the nearest level.
   */
  private static Applied ruleClass(
      Class<?> type, Class<?> rule, Names names, List<String> problems) {
    var levels = levels(type);
    for (var each : levels.stream().flatMap(List::stream).toList()) {
      var mark = annotation(each, names.mark());
      var groups = mark == null ? List.<String>of() : names(value(mark, "group"));
      if (groups.size() > 1) {
        problems.add(
            "the mark on "
                + simple(each.getName())
                + " has "
                + groups.size()
                + " groups ("
                + String.join(", ", groups)
                + "): give a mark exactly one group");
      }
    }
    var group = nearest(levels, names.mark(), "group", type, problems);
    var name = nearest(levels, names.mark(), "name", type, problems);
    Class<?> point = type;
    for (var level : levels.subList(1, levels.size())) {
      var points =
          level.stream()
              .filter(each -> each.isInterface() && !each.equals(rule))
              .filter(each -> rule.isAssignableFrom(each) && annotation(each, names.mark()) != null)
              .toList();
      if (points.size() > 1) {
        problems.add(
            simple(type.getName())
                + " is in "
                + points.size()
                + " rule points ("
                + String.join(", ", points.stream().map(each -> simple(each.getName())).toList())
                + "): a rule class implements exactly one nearest marked point");
      }
      if (!points.isEmpty()) {
        point = points.getFirst();
        break;
      }
    }
    var pointMark = annotation(point, names.mark());
    var form = pointMark == null ? "FIRST" : ((Enum<?>) value(pointMark, "form")).name();
    var orderMark = annotation(type, names.order());
    var order = orderMark == null ? null : (Integer) value(orderMark, "value");
    return new Applied(group, name, type.getName(), point.getName(), order, form);
  }

  /** Returns the class, then its supertypes by their distance from it. */
  private static List<List<Class<?>>> levels(Class<?> type) {
    var levels = new ArrayList<List<Class<?>>>();
    var seen = new HashSet<Class<?>>();
    List<Class<?>> level = List.of(type);
    while (!level.isEmpty()) {
      levels.add(level);
      seen.addAll(level);
      var next = new ArrayList<Class<?>>();
      for (var each : level) {
        var parent = each.getSuperclass();
        if (parent != null && !parent.equals(Object.class) && !seen.contains(parent)) {
          next.add(parent);
        }
        Arrays.stream(each.getInterfaces()).filter(i -> !seen.contains(i)).forEach(next::add);
      }
      level = next.stream().distinct().toList();
    }
    return levels;
  }

  /** Returns the value of {@code element} on the nearest level that has one, or "" if none has. */
  private static String nearest(
      List<List<Class<?>>> levels,
      String mark,
      String element,
      Class<?> type,
      List<String> problems) {
    for (var level : levels) {
      var found = new LinkedHashMap<String, String>();
      for (var each : level) {
        var annotation = annotation(each, mark);
        if (annotation != null) {
          // A mark with two groups is a problem of its own: count its first group only.
          names(value(annotation, element)).stream()
              .limit(1)
              .forEach(one -> found.put(simple(each.getName()) + ": " + one, one));
        }
      }
      var distinct = found.values().stream().distinct().count();
      if (distinct > 1) {
        problems.add(
            simple(type.getName())
                + " has "
                + distinct
                + " rule "
                + element
                + "s ("
                + String.join(", ", found.keySet())
                + "): keep one "
                + element
                + " on the nearest level, or put the "
                + element
                + " on the class");
      }
      if (!found.isEmpty()) {
        return found.values().iterator().next();
      }
    }
    problems.add(
        simple(type.getName())
            + " has no rule "
            + element
            + ": put @Kludgement("
            + element
            + (element.equals("group") ? " = RuleGroup...." : " = \"...\"")
            + ") on the class or on its rule point");
    return "";
  }

  /** Returns the names in the value of a group or a name: an enum, an array of enums or a text. */
  private static List<String> names(Object value) {
    return switch (value) {
      case Enum<?> one -> List.of(one.name());
      case Object[] many -> Arrays.stream(many).flatMap(one -> names(one).stream()).toList();
      case String text when !text.isEmpty() -> List.of(text);
      default -> List.of();
    };
  }

  private static @Nullable Annotation annotation(Class<?> type, String name) {
    return Arrays.stream(type.getDeclaredAnnotations())
        .filter(each -> each.annotationType().getName().equals(name))
        .findFirst()
        .orElse(null);
  }

  /**
   * Returns the problems of the rule points: in a point with two or more classes, each class has
   * its own {@code @Order}; a FIRST point has one default, the class that does not declare {@code
   * supports}, and it has the largest number; a FIRST_OR_NONE point has no default. The checks of
   * the form apply also to a class that is its own point.
   */
  static List<String> points(List<Applied> applied, Set<String> defaults) {
    var problems = new ArrayList<String>();
    var byPoint = new TreeMap<String, List<Applied>>();
    applied.stream()
        .filter(each -> each.point() != null)
        .forEach(each ->
            byPoint
                .computeIfAbsent(Objects.requireNonNull(each.point()), key -> new ArrayList<>())
                .add(each));
    for (var each : byPoint.entrySet()) {
      var point = simple(each.getKey());
      var classes = each.getValue();
      if (classes.size() > 1) {
        var numbers = new TreeMap<Integer, List<String>>();
        for (var one : classes) {
          if (one.order() == null) {
            problems.add(
                point
                    + " has "
                    + classes.size()
                    + " classes, and "
                    + one.shown()
                    + " has no @Order: give each class of a point @Order(n): 10, 20, 30");
          } else {
            numbers.computeIfAbsent(one.order(), key -> new ArrayList<>()).add(one.shown());
          }
        }
        numbers.forEach((number, same) -> {
          if (same.size() > 1) {
            problems.add(
                String.join(" and ", same)
                    + " of "
                    + point
                    + " have one @Order("
                    + number
                    + "): give each class of a point its own number");
          }
        });
      }
      var fallbacks = classes.stream().filter(one -> defaults.contains(one.type())).toList();
      switch (Objects.requireNonNullElse(classes.getFirst().form(), "FIRST")) {
        case "FIRST" -> {
          if (fallbacks.size() != 1) {
            problems.add(
                point
                    + " is FIRST and has "
                    + fallbacks.size()
                    + " defaults"
                    + (fallbacks.isEmpty()
                        ? ""
                        : " ("
                            + String.join(", ", fallbacks.stream().map(Applied::shown).toList())
                            + ")")
                    + ": exactly one class does not declare supports, and it has the largest"
                    + " @Order");
            continue;
          }
          var fallback = fallbacks.getFirst();
          var largest =
              classes.stream()
                  .map(Applied::order)
                  .filter(Objects::nonNull)
                  .max(Comparator.naturalOrder());
          if (fallback.order() != null
              && largest.isPresent()
              && largest.orElseThrow() > fallback.order()) {
            problems.add(
                "the default "
                    + fallback.shown()
                    + " of "
                    + point
                    + " does not have the largest @Order: give it a number larger than "
                    + largest.orElseThrow());
          }
        }
        case "FIRST_OR_NONE" ->
            fallbacks.forEach(one ->
                problems.add(
                    one.shown()
                        + " of "
                        + point
                        + " does not declare supports, but a FIRST_OR_NONE point has no"
                        + " default: declare supports, or make the point FIRST"));
        default -> {}
      }
    }
    return problems;
  }

  /**
   * Checks the marks against the rules of {@code documents}, in both directions. Each rule has a
   * class that applies it, unless all its examples are known bugs: the domain does not apply such a
   * rule yet. Each mark names a rule that a feature has. The classes of one rule are in one point.
   * The problems of the rule classes and points fail also.
   */
  public static List<String> check(List<GherkinDocument> documents, Scan scan) {
    var errors = new ArrayList<String>();
    scan.unread().forEach(each -> errors.add("could not read " + each));
    errors.addAll(scan.problems());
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
        .filter(each -> VALUE.equals(each.form()) && each.group().isEmpty())
        .forEach(each ->
            errors.add(
                each.shown()
                    + " is the rule "
                    + each.name()
                    + ", but no feature has a rule of that name: rename the record"));
    var marked = new LinkedHashMap<String, List<Applied>>();
    applied.forEach(
        each -> marked.computeIfAbsent(each.rule(), rule -> new ArrayList<>()).add(each));
    for (var each : rules.entrySet()) {
      var text = each.getValue();
      var marks = marked.get(each.getKey());
      if (marks == null) {
        if (!onlyKnownBugs(text.rule())) {
          errors.add(
              text.id()
                  + " ("
                  + text.feature()
                  + ") has no class that applies it: put @Kludgement(group = RuleGroup."
                  + text.group()
                  + ", name = \""
                  + text.id()
                  + "\") on the rule class that does");
        }
        continue;
      }
      var points = marks.stream().map(Applied::point).distinct().toList();
      if (points.size() > 1) {
        errors.add(
            text.id()
                + " has classes in "
                + points.size()
                + " rule points: "
                + String.join(", ", marks.stream().map(Applied::shown).toList())
                + ": the classes of one rule are in one point");
      }
    }
    for (var each : marked.entrySet()) {
      // A class with no group or no name is a problem of the scan already.
      var blank =
          each.getValue().stream()
              .anyMatch(one -> one.group().isEmpty() || one.name().isEmpty() || isFeatureRule(one));
      if (!blank && !rules.containsKey(each.getKey())) {
        errors.add(
            "@Kludgement names "
                + each.getKey()
                + " on "
                + String.join(", ", each.getValue().stream().map(Applied::shown).toList())
                + ", but no feature has that rule");
      }
    }
    return errors;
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

  /** Saves the marks for the wiki as a JSON array, one object for each mark. */
  public static void write(Path file, List<Applied> applied) throws IOException {
    try (var out = Files.newOutputStream(file)) {
      MAPPER.writeValue(out, applied);
    } catch (JacksonException e) {
      throw new IOException("Cannot write " + file, e);
    }
  }

  /** Reads the marks that {@link #write} saved. A file that is not there has none. */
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

  /** Returns the classes that apply each rule, by {@link #key}, each once. */
  static Map<String, List<Applied>> byRule(Collection<Applied> applied) {
    var byRule = new LinkedHashMap<String, Set<Applied>>();
    applied.forEach(
        each -> byRule.computeIfAbsent(each.rule(), rule -> new LinkedHashSet<>()).add(each));
    var result = new LinkedHashMap<String, List<Applied>>();
    byRule.forEach((rule, each) -> result.put(rule, List.copyOf(each)));
    return result;
  }

  private static Object value(Annotation annotation, String element) {
    try {
      return annotation.annotationType().getMethod(element).invoke(annotation);
    } catch (NoSuchMethodException | IllegalAccessException | InvocationTargetException e) {
      throw new IllegalStateException("Cannot read " + element + " of " + annotation, e);
    }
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
