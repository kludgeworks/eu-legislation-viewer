// SPDX-License-Identifier: MIT
package build.modulith;

import com.google.common.collect.Streams;
import java.io.IOException;
import java.lang.classfile.Annotation;
import java.lang.classfile.AnnotationValue;
import java.lang.classfile.AttributedElement;
import java.lang.classfile.Attributes;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.MethodModel;
import java.lang.reflect.AccessFlag;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.jar.JarFile;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.jspecify.annotations.NullMarked;

/**
 * Copies the types that a Spring Modulith module exposes from its header jar into the jar that
 * other modules compile against. It fails when a public signature shows an internal type. It counts
 * Kotlin's {@code internal} as public. It does not check the types that the annotations of a type
 * or a member name. A {@code @NamedInterface} on a nested type or on a {@code @PackageInfo} type of
 * Kotlin has no effect, and neither has {@code OPEN} on such a type.
 *
 * <p>Arguments: the header jar, the jar to write, the label of the module, its base package.
 */
@NullMarked
public final class ModulithApi {
  private static final String MODULE = "Lorg/springframework/modulith/ApplicationModule;";
  private static final String NAMED = "Lorg/springframework/modulith/NamedInterface;";
  private static final Pattern TYPE = Pattern.compile("L([\\w/$]+)");

  private final Map<String, ClassModel> types;
  private final String base;

  private ModulithApi(String basePackage, Map<String, ClassModel> types) {
    base = basePackage.replace('.', '/');
    this.types = Map.copyOf(types);
  }

  public static void main(String[] args) throws IOException {
    var problems = copy(Path.of(args[0]), Path.of(args[1]), args[2], args[3]);
    if (!problems.isEmpty()) {
      System.err.println(args[2] + " shows internal types to other modules:");
      problems.forEach(problem -> System.err.println("  - " + problem));
      System.err.println(
          "Move the type to the base package or a @NamedInterface, or remove it from the"
              + " signature.");
      System.exit(1);
    }
  }

  /**
   * Returns a line for each exposed type that shows an internal type. It writes the jar only when
   * there is none.
   */
  static Set<String> copy(Path headers, Path out, String label, String basePackage)
      throws IOException {
    var entries = new TreeMap<String, byte[]>();
    try (var jar = new JarFile(headers.toFile())) {
      for (var entry : jar.stream().toList()) {
        // META-INF/*.kotlin_module tells the Kotlin compiler where the top-level functions are.
        if (entry.getName().endsWith(".class") || entry.getName().endsWith(".kotlin_module")) {
          try (var in = jar.getInputStream(entry)) {
            entries.put(entry.getName(), in.readAllBytes());
          }
        }
      }
    }
    var types = new TreeMap<String, ClassModel>();
    entries.forEach((name, bytes) -> {
      if (isType(name)) {
        types.put(name.replace(".class", ""), ClassFile.of().parse(bytes));
      }
    });
    var api = new ModulithApi(basePackage, types);
    var problems = api.internalTypesInSignatures();
    if (problems.isEmpty()) {
      // META-INF/TRANSITIVE has the supertypes from other jars, which a header compile needs.
      entries
          .keySet()
          .removeIf(name ->
              !name.startsWith("META-INF/")
                  && !(isType(name) && api.isExposed(name.replace(".class", ""))));
      write(out, label, entries);
    }
    return problems;
  }

  /**
   * Tells if an entry is a type of the module. META-INF/TRANSITIVE has classes of other jars: they
   * are not types of this module. A class at the root, such as module-info, is in no package.
   */
  private static boolean isType(String name) {
    return !name.startsWith("META-INF/") && name.contains("/");
  }

  private Set<String> internalTypesInSignatures() {
    var problems = new TreeSet<String>();
    types.forEach((name, type) -> {
      if (isExposed(name) && isPublic(name)) {
        signatures(type)
            .flatMap(signature -> TYPE.matcher(signature).results())
            .map(match -> match.group(1))
            .filter(shown -> types.containsKey(shown) && !isExposed(shown))
            .forEach(shown -> problems.add(java(name) + " shows " + java(shown)));
      }
    });
    return problems;
  }

  private boolean isExposed(String name) {
    var folder = name.substring(0, name.lastIndexOf('/'));
    return folder.equals(base)
        || annotation(folder + "/package-info", NAMED).isPresent()
        || annotation(outermost(name), NAMED).isPresent()
        || annotation(base + "/package-info", MODULE).filter(ModulithApi::isOpen).isPresent();
  }

  private boolean isPublic(String name) {
    return Stream.of(name, outermost(name))
        .map(types::get)
        .allMatch(type -> type != null && type.flags().has(AccessFlag.PUBLIC));
  }

  private static String outermost(String name) {
    return name.contains("$") ? name.substring(0, name.indexOf('$')) : name;
  }

  /** The descriptors and generic signatures of a type and of its public and protected members. */
  private static Stream<String> signatures(ClassModel type) {
    var supertypes =
        Stream.concat(type.superclass().stream(), type.interfaces().stream())
            .map(t -> "L" + t.asInternalName());
    var fields =
        type.fields().stream()
            .filter(f -> isApi(f.flags().flags()))
            .flatMap(f -> Stream.concat(Stream.of(f.fieldType().stringValue()), generic(f)));
    var methods =
        type.methods().stream()
            .filter(m -> isApi(m.flags().flags()))
            .flatMap(m ->
                Streams.concat(Stream.of(m.methodType().stringValue()), generic(m), exceptions(m)));
    return Streams.concat(supertypes, generic(type), fields, methods);
  }

  private static Stream<String> exceptions(MethodModel method) {
    return method.findAttribute(Attributes.exceptions()).stream()
        .flatMap(found -> found.exceptions().stream())
        .map(type -> "L" + type.asInternalName());
  }

  private static Stream<String> generic(AttributedElement element) {
    return element.findAttribute(Attributes.signature()).stream()
        .map(s -> s.signature().stringValue());
  }

  private static boolean isApi(Set<AccessFlag> flags) {
    return flags.contains(AccessFlag.PUBLIC) || flags.contains(AccessFlag.PROTECTED);
  }

  private Optional<Annotation> annotation(String name, String descriptor) {
    var type = types.get(name);
    return type == null
        ? Optional.empty()
        : type.findAttribute(Attributes.runtimeVisibleAnnotations()).stream()
            .flatMap(found -> found.annotations().stream())
            .filter(found -> found.className().equalsString(descriptor))
            .findFirst();
  }

  private static boolean isOpen(Annotation module) {
    return module.elements().stream()
        .anyMatch(e ->
            e.value() instanceof AnnotationValue.OfEnum v && v.constantName().equalsString("OPEN"));
  }

  private static void write(Path out, String label, Map<String, byte[]> entries)
      throws IOException {
    try (var zip = new ZipOutputStream(Files.newOutputStream(out))) {
      // The strict dependencies of Bazel read the label of the target in this manifest.
      put(
          zip,
          "META-INF/MANIFEST.MF",
          ("Manifest-Version: 1.0\r\nTarget-Label: " + label + "\r\n\r\n")
              .getBytes(StandardCharsets.UTF_8));
      for (var entry : entries.entrySet()) {
        put(zip, entry.getKey(), entry.getValue());
      }
    }
  }

  private static void put(ZipOutputStream zip, String name, byte[] bytes) throws IOException {
    var entry = new ZipEntry(name);
    entry.setTimeLocal(LocalDateTime.of(2010, 1, 1, 0, 0));
    zip.putNextEntry(entry);
    zip.write(bytes);
    zip.closeEntry();
  }

  private static String java(String name) {
    return name.replace('/', '.').replace('$', '.');
  }
}
