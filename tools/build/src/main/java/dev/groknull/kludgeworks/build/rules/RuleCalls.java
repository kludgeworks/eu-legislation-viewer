// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.build.rules;

import java.io.IOException;
import java.io.InputStream;
import java.lang.classfile.AnnotationValue;
import java.lang.classfile.Attributes;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.CodeElement;
import java.lang.classfile.Opcode;
import java.lang.classfile.instruction.InvokeDynamicInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
import java.lang.constant.DirectMethodHandleDesc;
import java.lang.reflect.AccessFlag;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;

/**
 * Finds where a method that applies a rule reaches another such method. The rule of the owner: a
 * rule's method reaches no other rule's method, directly or through any type. It can take a
 * function as a parameter and call it.
 *
 * <p>The methods of a rule are a marked method, and {@code supports} and {@code answer} of a rule
 * class, not its bridges. The cases of one point are one rule. A rule method that reaches a call of
 * the registry ({@link RulesApplied.Names#registry}) asks a rule point: a finding.
 *
 * <p>The scan reads the class files of the viewer ({@link RulesApplied#PACKAGE}) with {@code
 * java.lang.classfile}, and makes a graph of the calls:
 *
 * <ul>
 *   <li>Each {@code invoke} instruction to a class of the scan is an edge.
 *   <li>A lambda or a method reference ({@code LambdaMetafactory}) is an edge to the method that it
 *       names. The body of a lambda is a method of the same class.
 *   <li>A virtual or interface call goes to the method that the type or its nearest supertype
 *       declares, and to that method in each subtype of the scan.
 *   <li>A call to a type outside the scan is not an edge. So a call through {@code Function} on a
 *       parameter goes nowhere: that is the exception.
 * </ul>
 *
 * <p>A call from a rule method to a method of the same rule is not a finding.
 *
 * <p>A finding is a call from a rule method to a method of a different rule (direct), or to a
 * method that is not of a rule and reaches one (indirect). An indirect finding gives one shortest
 * path, which stops at the first rule method. Each finding fails the check.
 */
public final class RuleCalls {
  private static final System.Logger LOG = System.getLogger(RuleCalls.class.getName());

  private static final String METAFACTORY = "Ljava/lang/invoke/LambdaMetafactory;";

  private RuleCalls() {}

  /**
   * A call from a rule method that reaches another rule method.
   *
   * @param caller the mark of the method that calls
   * @param callerMethod the method that calls, as {@code Class.method}
   * @param direct whether the called method has a mark itself
   * @param reached the mark of the rule method that the call reaches
   * @param reachedMethod the rule method that the call reaches
   * @param path the methods from the caller to the reached method, both included
   */
  public record Call(
      RulesApplied.Applied caller,
      String callerMethod,
      boolean direct,
      RulesApplied.Applied reached,
      String reachedMethod,
      List<String> path) {
    public Call {
      path = List.copyOf(path);
    }

    /** Returns {@code direct} or {@code indirect}. */
    public String kind() {
      return direct ? "direct" : "indirect";
    }

    /** Returns the finding as one line for a person. */
    public String describe() {
      return caller.rule()
          + " ("
          + callerMethod
          + ") reaches "
          + reached.rule()
          + " ("
          + reachedMethod
          + "), "
          + kind()
          + ": "
          + String.join(" -> ", path);
    }
  }

  /**
   * A rule method that reaches a call of the registry of rule points.
   *
   * @param caller the mark of the rule
   * @param callerMethod the rule method, as {@code Class.method}
   * @param path the methods from the rule method to the call of the registry, both included
   */
  public record Ask(RulesApplied.Applied caller, String callerMethod, List<String> path) {
    public Ask {
      path = List.copyOf(path);
    }

    /** Returns the finding as one line for a person. */
    public String describe() {
      return caller.rule()
          + " ("
          + callerMethod
          + ") asks a rule point: "
          + String.join(" -> ", path)
          + ": a rule asks no point: give the rule the answer as a fact";
    }
  }

  /**
   * What a scan found: the findings, and the classes that it could not read.
   *
   * @param calls the findings of rules that reach a different rule
   * @param asks the findings of rules that ask a rule point
   * @param unread the classes that it could not read, which can hide a finding
   */
  public record Scan(List<Call> calls, List<Ask> asks, List<String> unread) {
    public Scan {
      calls = List.copyOf(calls);
      asks = List.copyOf(asks);
      unread = List.copyOf(unread);
    }

    /** Returns how many findings are direct. */
    public long direct() {
      return calls.stream().filter(Call::direct).count();
    }

    /** Returns how many findings are indirect. */
    public long indirect() {
      return calls.size() - direct();
    }

    /** Returns the line that a run logs: the counts. */
    public String summary() {
      return "Rule methods that reach another rule method: "
          + direct()
          + " direct, "
          + indirect()
          + " indirect"
          + (asks.isEmpty() ? "" : ", " + asks.size() + " that ask a rule point")
          + (unread.isEmpty() ? "" : ", " + unread.size() + " classes not read");
    }
  }

  /** Scans the classes of the viewer that {@code loader} has. */
  public static Scan scan(ClassLoader loader) {
    return scan(loader, RulesApplied.VIEWER);
  }

  /** Scans the classes and reads the mark, the rule classes and the registry by {@code names}. */
  static Scan scan(ClassLoader loader, RulesApplied.Names names) {
    var classes = new HashMap<String, RulesApplied.Applied>();
    RulesApplied.scan(loader, names).applied().stream()
        .filter(each -> each.point() != null)
        .forEach(each -> classes.put(each.type().replace('.', '/'), each));
    return new Graph(descriptor(names.mark()), classes, registry(loader, names.registry()))
        .read(loader, names.prefix())
        .calls();
  }

  /** Returns a test of whether an internal name is the registry or a subtype of it. */
  private static Predicate<String> registry(ClassLoader loader, String registry) {
    var known = new HashMap<String, Boolean>();
    Class<?> type;
    try {
      type = Class.forName(registry, false, loader);
    } catch (ClassNotFoundException | LinkageError e) {
      return owner -> owner.equals(registry.replace('.', '/'));
    }
    return owner ->
        known.computeIfAbsent(
            owner,
            name -> {
              try {
                return type.isAssignableFrom(Class.forName(name.replace('/', '.'), false, loader));
              } catch (ClassNotFoundException | LinkageError e) {
                return false;
              }
            });
  }

  /**
   * Returns the errors of a scan: one for each finding and for each class that it could not read.
   */
  public static List<String> check(Scan scan) {
    var errors = new ArrayList<String>();
    scan.unread().forEach(each -> errors.add("could not read " + each));
    scan.calls().forEach(each -> errors.add(each.describe()));
    scan.asks().forEach(each -> errors.add(each.describe()));
    return errors;
  }

  /** Scans the classes of the viewer, and logs the counts and then each finding, at INFO. */
  public static Scan report(ClassLoader loader) {
    var scan = scan(loader);
    log(scan);
    return scan;
  }

  /** Logs the counts of a scan and then each finding, at INFO. */
  static void log(Scan scan) {
    LOG.log(System.Logger.Level.INFO, scan.summary());
    scan.calls().forEach(each -> LOG.log(System.Logger.Level.INFO, each.describe()));
    scan.asks().forEach(each -> LOG.log(System.Logger.Level.INFO, each.describe()));
  }

  private static String descriptor(String binaryName) {
    return "L" + binaryName.replace('.', '/') + ";";
  }

  /** A method: its class (an internal name), its name and its descriptor. */
  private record Method(String owner, String name, String descriptor) {
    String signature() {
      return name + descriptor;
    }

    String show() {
      var simple = owner.substring(owner.lastIndexOf('/') + 1).replace('$', '.');
      return simple + "." + name;
    }
  }

  /** A call in the code, before it goes to the methods that it can run. */
  private record Site(Kind kind, String owner, String name, String descriptor) {}

  private enum Kind {
    EXACT,
    VIRTUAL
  }

  /** A type of the scan: its supertypes, and the methods that it declares, by signature. */
  private record Type(String name, List<String> supertypes, Map<String, Method> declared) {}

  /** The graph of calls between the methods of the scanned classes. */
  private static final class Graph {
    private final String mark;
    private final Map<String, RulesApplied.Applied> classes;
    private final Predicate<String> registry;
    private final Map<Method, String> asks = new HashMap<>();
    private final Map<String, Type> types = new TreeMap<>();
    private final Map<String, Set<String>> subtypes = new HashMap<>();
    private final Map<Method, List<Site>> sites = new LinkedHashMap<>();
    private final Map<Method, Set<Method>> edges = new HashMap<>();
    private final Map<Method, RulesApplied.Applied> marked = new LinkedHashMap<>();
    private final List<String> unread = new ArrayList<>();

    Graph(String mark, Map<String, RulesApplied.Applied> classes, Predicate<String> registry) {
      this.mark = mark;
      this.classes = classes;
      this.registry = registry;
    }

    Graph read(ClassLoader loader, String prefix) {
      for (var name : RulesApplied.classes(prefix)) {
        var resource = name.replace('.', '/') + ".class";
        try (InputStream in = loader.getResourceAsStream(resource)) {
          if (in == null) {
            unread.add(name + ": not on the classpath");
            continue;
          }
          add(ClassFile.of().parse(in.readAllBytes()));
        } catch (IOException | IllegalArgumentException e) {
          unread.add(name + ": " + e);
        }
      }
      for (var each : sites.entrySet()) {
        var to = new LinkedHashSet<Method>();
        each.getValue().forEach(site -> to.addAll(resolve(site)));
        edges.put(each.getKey(), to);
      }
      return this;
    }

    private void add(ClassModel model) {
      var name = model.thisClass().asInternalName();
      var supertypes = new ArrayList<String>();
      model.superclass().ifPresent(each -> supertypes.add(each.asInternalName()));
      model.interfaces().forEach(each -> supertypes.add(each.asInternalName()));
      supertypes.forEach(each -> subtypes.computeIfAbsent(each, key -> new HashSet<>()).add(name));
      var declared = new LinkedHashMap<String, Method>();
      for (var method : model.methods()) {
        var each =
            new Method(name, method.methodName().stringValue(), method.methodType().stringValue());
        declared.put(each.signature(), each);
        // A bridge method of a generic rule point has a copy of the mark. It is not a rule.
        if (!method.flags().has(AccessFlag.BRIDGE)) {
          method
              .findAttribute(Attributes.runtimeVisibleAnnotations())
              .flatMap(attribute -> mark(attribute.annotations(), name, each.name()))
              .ifPresent(found -> marked.put(each, found));
          var rule = classes.get(name);
          if (rule != null && (each.name().equals("supports") || each.name().equals("answer"))) {
            marked.put(each, rule);
          }
        }
        var calls = new ArrayList<Site>();
        method.code().ifPresent(code -> code.forEach(element -> site(element, calls)));
        sites.put(each, calls);
        // The owner of a call to the registry is outside the scan: see it before resolve drops it.
        calls.stream()
            .filter(site -> registry.test(site.owner()))
            .findFirst()
            .ifPresent(site ->
                asks.put(
                    each,
                    site.owner().substring(site.owner().lastIndexOf('/') + 1).replace('$', '.')
                        + "."
                        + site.name()));
      }
      types.put(name, new Type(name, supertypes, declared));
    }

    private static void site(CodeElement element, List<Site> calls) {
      switch (element) {
        case InvokeInstruction invoke -> calls.add(site(invoke));
        case InvokeDynamicInstruction dynamic -> lambda(dynamic).ifPresent(calls::add);
        default -> {}
      }
    }

    private static Site site(InvokeInstruction invoke) {
      var kind =
          invoke.opcode() == Opcode.INVOKEVIRTUAL || invoke.opcode() == Opcode.INVOKEINTERFACE
              ? Kind.VIRTUAL
              : Kind.EXACT;
      return new Site(
          kind,
          invoke.owner().asInternalName(),
          invoke.name().stringValue(),
          invoke.type().stringValue());
    }

    /** Returns the method that a lambda or a method reference names, if it is one. */
    private static Optional<Site> lambda(InvokeDynamicInstruction dynamic) {
      var arguments = dynamic.bootstrapArgs();
      if (!dynamic.bootstrapMethod().owner().descriptorString().equals(METAFACTORY)
          || arguments.size() < 2
          || !(arguments.get(1) instanceof DirectMethodHandleDesc target)) {
        return Optional.empty();
      }
      var kind =
          switch (target.kind()) {
            case VIRTUAL, INTERFACE_VIRTUAL -> Kind.VIRTUAL;
            default -> Kind.EXACT;
          };
      var owner = target.owner().descriptorString();
      return Optional.of(
          new Site(
              kind,
              owner.substring(1, owner.length() - 1),
              target.methodName(),
              target.lookupDescriptor()));
    }

    /** Returns the mark in {@code annotations}, if they have it. */
    private Optional<RulesApplied.Applied> mark(
        List<java.lang.classfile.Annotation> annotations, String type, String member) {
      return annotations.stream()
          .filter(annotation -> annotation.classSymbol().descriptorString().equals(mark))
          .findFirst()
          .map(annotation -> applied(annotation, type, member));
    }

    private static RulesApplied.Applied applied(
        java.lang.classfile.Annotation annotation, String type, String member) {
      var group = "";
      var name = "";
      for (var element : annotation.elements()) {
        switch (element.value()) {
          case AnnotationValue.OfEnum value when element.name().equalsString("group") ->
              group = value.constantName().stringValue();
          case AnnotationValue.OfArray value when element.name().equalsString("group") ->
              group =
                  String.join(
                      ",",
                      value.values().stream()
                          .filter(AnnotationValue.OfEnum.class::isInstance)
                          .map(one -> ((AnnotationValue.OfEnum) one).constantName().stringValue())
                          .toList());
          case AnnotationValue.OfString value when element.name().equalsString("name") ->
              name = value.stringValue();
          default -> {}
        }
      }
      return new RulesApplied.Applied(group, name, type.replace('/', '.'), member);
    }

    /** Returns the methods of the scan that a call can run. */
    private Set<Method> resolve(Site site) {
      var found = new LinkedHashSet<Method>();
      if (!types.containsKey(site.owner())) {
        return found;
      }
      var signature = site.name() + site.descriptor();
      var nearest = nearest(site.owner(), signature);
      if (nearest != null) {
        found.add(nearest);
      }
      if (site.kind() == Kind.VIRTUAL) {
        var queue = new ArrayDeque<String>(List.of(site.owner()));
        var seen = new HashSet<String>();
        while (!queue.isEmpty()) {
          var type = queue.removeFirst();
          if (!seen.add(type)) {
            continue;
          }
          var known = types.get(type);
          if (known != null && known.declared().containsKey(signature)) {
            found.add(known.declared().get(signature));
          }
          queue.addAll(subtypes.getOrDefault(type, Set.of()));
        }
      }
      return found;
    }

    /** Returns the method that {@code type} or its nearest scanned supertype declares. */
    private @Nullable Method nearest(String type, String signature) {
      var queue = new ArrayDeque<String>(List.of(type));
      var seen = new HashSet<String>();
      while (!queue.isEmpty()) {
        var known = types.get(queue.removeFirst());
        if (known == null || !seen.add(known.name())) {
          continue;
        }
        var method = known.declared().get(signature);
        if (method != null) {
          return method;
        }
        queue.addAll(known.supertypes());
      }
      return null;
    }

    Scan calls() {
      var calls = new ArrayList<Call>();
      var asked = new ArrayList<Ask>();
      for (var each : marked.entrySet()) {
        var caller = each.getKey();
        var shownCaller = caller.show();
        var rule = each.getValue().rule();
        var ask = ask(caller, rule);
        if (!ask.isEmpty()) {
          var shown = new ArrayList<String>();
          ask.forEach(step -> shown.add(step.show()));
          shown.add(Objects.requireNonNull(asks.get(ask.getLast())));
          asked.add(new Ask(each.getValue(), shownCaller, shown));
        }
        for (var callee : edges.getOrDefault(caller, Set.of())) {
          if (callee.equals(caller)) {
            continue;
          }
          var path = path(callee, caller, rule);
          if (path.isEmpty()) {
            continue;
          }
          var reached = path.getLast();
          var shown = new ArrayList<String>(List.of(shownCaller));
          path.forEach(step -> shown.add(step.show()));
          calls.add(
              new Call(
                  each.getValue(),
                  shownCaller,
                  path.size() == 1,
                  Objects.requireNonNull(marked.get(reached)),
                  reached.show(),
                  shown));
        }
      }
      return new Scan(calls, asked, unread);
    }

    /**
     * Returns a shortest path from {@code caller} to a method that calls the registry, or an empty
     * path if it reaches none. The path stops at a method of a different rule: that is a finding of
     * its own.
     */
    private List<Method> ask(Method caller, String rule) {
      var from = new HashMap<Method, Method>();
      var queue = new ArrayDeque<Method>(List.of(caller));
      var seen = new HashSet<Method>(List.of(caller));
      while (!queue.isEmpty()) {
        var method = queue.removeFirst();
        if (asks.containsKey(method)) {
          var path = new ArrayList<Method>();
          for (Method step = method; step != null; step = from.get(step)) {
            path.addFirst(step);
          }
          return path;
        }
        var reached = marked.get(method);
        if (reached != null && !reached.rule().equals(rule)) {
          continue;
        }
        for (var next : edges.getOrDefault(method, Set.of())) {
          if (seen.add(next)) {
            from.put(next, method);
            queue.addLast(next);
          }
        }
      }
      return List.of();
    }

    /**
     * Returns a shortest path from {@code start} to a method of a rule that is not {@code rule}, or
     * an empty path if it reaches none. The path does not go through {@code caller}.
     */
    private List<Method> path(Method start, Method caller, String rule) {
      var from = new HashMap<Method, Method>();
      var queue = new ArrayDeque<Method>(List.of(start));
      var seen = new HashSet<Method>(List.of(start));
      while (!queue.isEmpty()) {
        var method = queue.removeFirst();
        var reached = marked.get(method);
        if (reached != null && !reached.rule().equals(rule)) {
          var path = new ArrayList<Method>();
          for (Method step = method; step != null; step = from.get(step)) {
            path.addFirst(step);
          }
          return path;
        }
        for (var next : edges.getOrDefault(method, Set.of())) {
          if (!next.equals(caller) && seen.add(next)) {
            from.put(next, method);
            queue.addLast(next);
          }
        }
      }
      return List.of();
    }
  }
}
