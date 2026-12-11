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
import org.jspecify.annotations.Nullable;

/**
 * Finds where a method that applies a rule reaches another such method. The rule of the owner: a
 * rule's method reaches no other rule's method, directly or through any type. It can take a
 * function as a parameter and call it.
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
 * <p>A mark on a constructor marks that constructor. A mark on a type marks each method that the
 * type declares, as one unit. A mark on a field marks no method. A call inside one unit is not a
 * finding.
 *
 * <p>A finding is a call from a rule method to another rule method (direct), or to a method without
 * a mark that reaches one (indirect). An indirect finding gives one shortest path, which stops at
 * the first rule method. The check fails on findings only if {@value #FAIL} is {@code true}.
 */
public final class RuleCalls {
  /** The system property that makes the findings fail the check. It is {@code false} if not set. */
  public static final String FAIL = "rules.calls.fail";

  private static final System.Logger LOG = System.getLogger(RuleCalls.class.getName());

  private static final String METAFACTORY = "Ljava/lang/invoke/LambdaMetafactory;";

  private RuleCalls() {}

  /**
   * A call from a rule method that reaches another rule method.
   *
   * @param caller the marks of the method that calls
   * @param callerMethod the method that calls, as {@code Class.method}
   * @param direct whether the called method has a mark itself
   * @param reached the marks of the rule method that the call reaches
   * @param reachedMethod the rule method that the call reaches
   * @param path the methods from the caller to the reached method, both included
   */
  public record Call(
      List<RulesApplied.Applied> caller,
      String callerMethod,
      boolean direct,
      List<RulesApplied.Applied> reached,
      String reachedMethod,
      List<String> path) {
    public Call {
      caller = List.copyOf(caller);
      reached = List.copyOf(reached);
      path = List.copyOf(path);
    }

    /** Returns {@code direct} or {@code indirect}. */
    public String kind() {
      return direct ? "direct" : "indirect";
    }

    /** Returns the finding as one line for a person. */
    public String describe() {
      return rules(caller)
          + " ("
          + callerMethod
          + ") reaches "
          + rules(reached)
          + " ("
          + reachedMethod
          + "), "
          + kind()
          + ": "
          + String.join(" -> ", path);
    }
  }

  /**
   * What a scan found: the findings, and the classes that it could not read.
   *
   * @param calls the findings
   * @param unread the classes that it could not read, which can hide a finding
   */
  public record Scan(List<Call> calls, List<String> unread) {
    public Scan {
      calls = List.copyOf(calls);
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
          + (unread.isEmpty() ? "" : ", " + unread.size() + " classes not read");
    }
  }

  /** Scans the classes of the viewer that {@code loader} has. */
  public static Scan scan(ClassLoader loader) {
    return scan(loader, RulesApplied.PACKAGE, RulesApplied.MARK, RulesApplied.MARKS);
  }

  /**
   * Scans the classes whose binary names start with {@code prefix}, and reads the marks {@code
   * mark} and their holder {@code marks}, by their binary names.
   */
  static Scan scan(ClassLoader loader, String prefix, String mark, String marks) {
    return new Graph(descriptor(mark), descriptor(marks)).read(loader, prefix).calls();
  }

  /** Returns whether the findings fail the check: the system property {@value #FAIL}. */
  public static boolean failing() {
    return Boolean.parseBoolean(System.getProperty(FAIL, "false"));
  }

  /**
   * Returns the errors of a scan: none if {@code failing} is false, else one for each finding and
   * for each class that it could not read.
   */
  public static List<String> check(Scan scan, boolean failing) {
    if (!failing) {
      return List.of();
    }
    var errors = new ArrayList<String>();
    scan.unread().forEach(each -> errors.add("could not read " + each));
    scan.calls().forEach(each -> errors.add(each.describe()));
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
  }

  private static String rules(List<RulesApplied.Applied> applied) {
    return String.join(",", applied.stream().map(RulesApplied.Applied::rule).toList());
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

  /**
   * The graph of calls between the methods of the scanned classes. The unit of a marked method is
   * the method, or the type if the mark is on the type.
   */
  private static final class Graph {
    private final String mark;
    private final String marks;
    private final Map<String, Type> types = new TreeMap<>();
    private final Map<String, Set<String>> subtypes = new HashMap<>();
    private final Map<Method, List<Site>> sites = new LinkedHashMap<>();
    private final Map<Method, Set<Method>> edges = new HashMap<>();
    private final Map<Method, List<RulesApplied.Applied>> marked = new LinkedHashMap<>();
    private final Map<Method, String> units = new HashMap<>();
    private final List<String> unread = new ArrayList<>();

    Graph(String mark, String marks) {
      this.mark = mark;
      this.marks = marks;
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
      var typeMarks =
          model
              .findAttribute(Attributes.runtimeVisibleAnnotations())
              .map(each -> marks(each.annotations(), name, ""))
              .orElseGet(List::of);
      for (var method : model.methods()) {
        var each =
            new Method(name, method.methodName().stringValue(), method.methodType().stringValue());
        declared.put(each.signature(), each);
        var own =
            method
                .findAttribute(Attributes.runtimeVisibleAnnotations())
                .map(attribute -> marks(attribute.annotations(), name, each.name()))
                .orElseGet(List::of);
        if (!own.isEmpty()) {
          marked.computeIfAbsent(each, key -> new ArrayList<>()).addAll(own);
          units.put(each, each.owner() + "." + each.signature());
        }
        if (!typeMarks.isEmpty()) {
          marked.computeIfAbsent(each, key -> new ArrayList<>()).addAll(typeMarks);
          units.put(each, name);
        }
        var calls = new ArrayList<Site>();
        method.code().ifPresent(code -> code.forEach(element -> site(element, calls)));
        sites.put(each, calls);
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

    /** Returns the marks in {@code annotations}: one, or those that their holder has. */
    private List<RulesApplied.Applied> marks(
        List<java.lang.classfile.Annotation> annotations, String type, String member) {
      var found = new ArrayList<RulesApplied.Applied>();
      for (var annotation : annotations) {
        var name = annotation.classSymbol().descriptorString();
        if (name.equals(mark)) {
          found.add(applied(annotation, type, member));
        } else if (name.equals(marks)) {
          for (var element : annotation.elements()) {
            if (element.value() instanceof AnnotationValue.OfArray array) {
              for (var each : array.values()) {
                if (each instanceof AnnotationValue.OfAnnotation nested) {
                  found.add(applied(nested.annotation(), type, member));
                }
              }
            }
          }
        }
      }
      return found;
    }

    private static RulesApplied.Applied applied(
        java.lang.classfile.Annotation annotation, String type, String member) {
      var group = "";
      var name = "";
      var revision = 1;
      for (var element : annotation.elements()) {
        switch (element.value()) {
          case AnnotationValue.OfEnum value when element.name().equalsString("group") ->
              group = value.constantName().stringValue();
          case AnnotationValue.OfString value when element.name().equalsString("name") ->
              name = value.stringValue();
          case AnnotationValue.OfInt value when element.name().equalsString("revision") ->
              revision = value.intValue();
          default -> {}
        }
      }
      return new RulesApplied.Applied(group, name, revision, type.replace('/', '.'), member);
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
      for (var each : marked.entrySet()) {
        var caller = each.getKey();
        var shownCaller = caller.show();
        var unit = Objects.requireNonNull(units.get(caller));
        for (var callee : edges.getOrDefault(caller, Set.of())) {
          if (unit.equals(units.get(callee))) {
            continue;
          }
          var path = path(callee, unit);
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
      return new Scan(calls, unread);
    }

    /**
     * Returns a shortest path from {@code start} to a marked method that is not of {@code unit}, or
     * an empty path if it reaches none. The path does not go through {@code unit}.
     */
    private List<Method> path(Method start, String unit) {
      var from = new HashMap<Method, Method>();
      var queue = new ArrayDeque<Method>(List.of(start));
      var seen = new HashSet<Method>(List.of(start));
      while (!queue.isEmpty()) {
        var method = queue.removeFirst();
        if (marked.containsKey(method)) {
          var path = new ArrayList<Method>();
          for (Method step = method; step != null; step = from.get(step)) {
            path.addFirst(step);
          }
          return path;
        }
        for (var next : edges.getOrDefault(method, Set.of())) {
          if (!unit.equals(units.get(next)) && seen.add(next)) {
            from.put(next, method);
            queue.addLast(next);
          }
        }
      }
      return List.of();
    }
  }
}
