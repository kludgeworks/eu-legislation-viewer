// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import androidx.compose.runtime.Composer;
import androidx.compose.runtime.CompositionTracer;
import java.io.IOException;
import java.lang.classfile.Attributes;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.MethodModel;
import java.lang.classfile.constantpool.StringEntry;
import java.lang.classfile.instruction.ConstantInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
import java.lang.constant.ConstantDescs;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.jspecify.annotations.Nullable;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.mock.web.MockHttpServletRequest;

/**
 * Renders the Kotlin fixtures of a package in the pseudo-language and records which composables
 * ran. A module's {@code ComposeViewsTest} asks it for components with no fixture and for words
 * that are not from the bundle.
 */
public final class ComposeViews {
  private static final String ROOT = "dev/groknull/kludgeworks/eu/legislation/viewer/";
  private static final String COMPOSABLE = "Landroidx/compose/runtime/Composable;";
  private static final String TRACE_OWNER = "androidx/compose/runtime/ComposerKt";
  private static final String TRACE = "traceEventStart";
  private static final String VIEWS = "/src/main/kotlin/";
  private static final String FIXTURES = "/src/test/kotlin/";

  /** A letter with no mark of the pseudo-language after it. */
  private static final Pattern NOT_MARKED = Pattern.compile("\\p{L}(?!\u0301)");

  /** A slot of a word of a script, which the script fills: {@code {act}}. */
  private static final Pattern SLOT = Pattern.compile("\\{\\w+}");

  /** The attributes that a reader sees or hears. */
  private static final List<String> READ_ATTRIBUTES =
      List.of("aria-label", "title", "placeholder", "alt");

  /**
   * The elements whose text is code or data for a machine, never words: an example of the API, the
   * import map, a style.
   */
  private static final Set<String> MACHINE_TEXT = Set.of("code", "pre", "script", "style");

  /**
   * The {@code meta} elements whose content is a value for the browser, not words: {@code viewport}
   * and {@code color-scheme}.
   */
  private static final Set<String> MACHINE_META = Set.of("viewport", "color-scheme");

  /** The shortest string of data that is removed from a text before it is checked. */
  private static final int SHORTEST = 2;

  private static final Words WORDS = Words.pseudo();
  private static final ApiExamples EXAMPLES = RecordedApiExamples.all();

  /** The values that a fixture can take, by type. Each fixture runs with each combination. */
  private static final Map<Class<?>, List<?>> SAMPLES =
      Map.of(
          Words.class,
          List.of(WORDS),
          ApiExamples.class,
          List.of(EXAMPLES),
          ApiExample.class,
          List.copyOf(EXAMPLES.byName().values()),
          Frame.class,
          frames());

  private final List<String> components;
  private final Set<String> ran;
  private final List<Run> runs;
  private final List<String> prose;

  private ComposeViews(
      List<String> components, Set<String> ran, List<Run> runs, List<String> prose) {
    this.components = components;
    this.ran = ran;
    this.runs = runs;
    this.prose = prose;
  }

  /**
   * Reads the views and fixtures of the package of {@code test}, and runs each fixture. A fixture
   * can also take a value of the type of one of {@code views}: a view of the module, whose strings
   * are data.
   */
  public static ComposeViews of(Class<?> test, Object... views) {
    var path = test.getPackageName().replace('.', '/') + "/";
    var components = new ArrayList<String>();
    var fixtureClasses = new ArrayList<ClassModel>();
    for (var model : classes("classpath*:" + path + "*.class", VIEWS, FIXTURES)) {
      if (model.location.contains(VIEWS)) {
        components.addAll(components(model.model));
      } else if (model.location.contains(FIXTURES)) {
        fixtureClasses.add(model.model);
      }
    }
    var data = new HashSet<String>();
    fixtureClasses.forEach(model -> data.addAll(constants(model)));

    var tracer = new Tracer();
    Composer.Companion.setTracer(tracer);
    var runs = new ArrayList<Run>();
    try {
      for (var model : fixtureClasses) {
        runs.addAll(run(load(model), data, List.of(views)));
      }
    } finally {
      tracer.recording = false;
    }
    if (components.isEmpty() || runs.isEmpty()) {
      throw new IllegalStateException("No Kotlin views or no fixtures in " + path);
    }
    return new ComposeViews(List.copyOf(components), Set.copyOf(tracer.ran), runs, prose());
  }

  /** Returns each component that no fixture rendered, by its trace name. */
  public List<String> componentsWithoutFixture() {
    return components.stream().filter(component -> !ran.contains(component)).toList();
  }

  /**
   * Returns each text and each read attribute of a fixture that has a letter with no mark of the
   * pseudo-language: words that a view wrote as a literal. Data that the fixture gave is not
   * checked, nor the authored prose of the documentation of the API: the content of a section
   * ({@link ApiDocSection}) or of an {@link ApiDocProse}, in English by design.
   */
  public List<String> wordsNotFromTheBundle() {
    var found = new ArrayList<String>();
    for (var run : runs) {
      var html = run.html;
      for (var section : prose) {
        html = html.replace(section, "");
      }
      var page = Jsoup.parse(html);
      for (var element : page.getAllElements()) {
        if (isMachineText(element)) {
          continue;
        }
        for (var node : element.textNodes()) {
          check(run, "text", node.getWholeText(), found);
        }
        for (var name : READ_ATTRIBUTES) {
          if (element.hasAttr(name)) {
            check(run, name, element.attr(name), found);
          }
        }
        if (element.nameIs("meta")
            && element.hasAttr("content")
            && !MACHINE_META.contains(element.attr("name"))) {
          check(
              run,
              "meta " + element.attr("name"),
              SLOT.matcher(element.attr("content")).replaceAll(""),
              found);
        }
      }
    }
    return found;
  }

  private static boolean isMachineText(Element element) {
    for (var each = element; each != null; each = each.parent()) {
      if (MACHINE_TEXT.contains(each.normalName())) {
        return true;
      }
    }
    return false;
  }

  private static void check(Run run, String where, String text, List<String> found) {
    if (!NOT_MARKED.matcher(text).find()) {
      return;
    }
    var rest = text;
    for (var each : run.data) {
      if (rest.contains(each)) {
        rest =
            rest.replaceAll(
                "(?<![\\p{L}\\p{N}])" + Pattern.quote(each) + "(?![\\p{L}\\p{N}\u0301])", " ");
      }
    }
    if (NOT_MARKED.matcher(rest).find()) {
      found.add(run.name + ", " + where + ": " + text.strip());
    }
  }

  /** The public and internal composables of a class of views that return nothing. */
  private static List<String> components(ClassModel model) {
    if ((model.flags().flagsMask() & ClassFile.ACC_PUBLIC) == 0) {
      return List.of(); // a lambda, or a private object: its caller is the component
    }
    var found = new ArrayList<String>();
    for (var method : model.methods()) {
      var flags = method.flags().flagsMask();
      if ((flags & (ClassFile.ACC_PRIVATE | ClassFile.ACC_SYNTHETIC)) != 0
          || !isComposable(method)
          || !method.methodTypeSymbol().returnType().equals(ConstantDescs.CD_void)) {
        continue;
      }
      found.add(
          traceName(method)
              .orElseThrow(() ->
                  new IllegalStateException(
                      "No trace marker in "
                          + model.thisClass().asInternalName().replace('/', '.')
                          + "."
                          + method.methodName().stringValue())));
    }
    return found;
  }

  private static boolean isComposable(MethodModel method) {
    return method
        .findAttribute(Attributes.runtimeInvisibleAnnotations())
        .map(found ->
            found.annotations().stream()
                .anyMatch(each -> each.className().stringValue().equals(COMPOSABLE)))
        .orElse(false);
  }

  /**
   * Returns the name that the Compose compiler gives the function in its trace marker. For example,
   * {@code ...site.SiteBar (SiteBar.kt:25)}.
   */
  private static Optional<String> traceName(MethodModel method) {
    @Nullable String last = null;
    for (var element : method.code().orElseThrow()) {
      switch (element) {
        case ConstantInstruction constant when constant.constantValue() instanceof String text ->
            last = text;
        case InvokeInstruction invoke
            when invoke.owner().asInternalName().equals(TRACE_OWNER)
                && invoke.name().stringValue().equals(TRACE) -> {
          return Optional.ofNullable(last);
        }
        default -> {}
      }
    }
    return Optional.empty();
  }

  /** Runs each fixture of a class with each combination of samples. */
  private static List<Run> run(Class<?> fixtures, Set<String> fixtureData, List<Object> views) {
    var runs = new ArrayList<Run>();
    for (var method : fixtures.getMethods()) {
      if (!Modifier.isStatic(method.getModifiers())
          || method.getReturnType() != String.class
          || method.getParameterCount() == 0) {
        continue;
      }
      var choices = new ArrayList<List<?>>();
      for (var type : method.getParameterTypes()) {
        var values = samples(type, views);
        if (values == null) {
          choices = null;
          break;
        }
        choices.add(values);
      }
      if (choices == null) {
        continue; // it takes a value that only its own test can give
      }
      for (var arguments : combinations(choices)) {
        var data = new HashSet<>(fixtureData);
        arguments.forEach(argument -> data(argument, data));
        runs.add(new Run(name(method, arguments), invoke(method, arguments), sorted(data)));
      }
    }
    return runs;
  }

  private static @Nullable List<?> samples(Class<?> type, List<Object> views) {
    if (type.isEnum()) {
      return List.of(type.getEnumConstants());
    }
    // A fixture that takes any value (Object) takes one that only its own test can give
    var ofTheModule =
        type == Object.class ? List.of() : views.stream().filter(type::isInstance).toList();
    return ofTheModule.isEmpty() ? SAMPLES.get(type) : ofTheModule;
  }

  private static List<List<Object>> combinations(List<List<?>> choices) {
    List<List<Object>> all = List.of(List.of());
    for (var values : choices) {
      var next = new ArrayList<List<Object>>();
      for (var start : all) {
        for (var value : values) {
          var one = new ArrayList<>(start);
          one.add(value);
          next.add(one);
        }
      }
      all = next;
    }
    return all;
  }

  private static String name(Method method, List<Object> arguments) {
    var shown =
        arguments.stream()
            .map(each ->
                each instanceof Enum<?> choice ? choice.name() : each.getClass().getSimpleName())
            .toList();
    return method.getDeclaringClass().getSimpleName() + "." + method.getName() + shown;
  }

  private static String invoke(Method method, List<Object> arguments) {
    try {
      return (String) method.invoke(null, arguments.toArray());
    } catch (IllegalAccessException | InvocationTargetException e) {
      throw new IllegalStateException("The fixture " + method + " failed", e);
    }
  }

  /** Adds each string in {@code value}, a value that the test gave a fixture, to {@code data}. */
  private static void data(@Nullable Object value, Set<String> data) {
    switch (value) {
      case null -> {}
      case String text -> data.add(text);
      case Map<?, ?> map -> map.values().forEach(each -> data(each, data));
      case Collection<?> each -> each.forEach(one -> data(one, data));
      case Record part -> {
        for (var component : part.getClass().getRecordComponents()) {
          try {
            data(component.getAccessor().invoke(part), data);
          } catch (IllegalAccessException | InvocationTargetException e) {
            throw new IllegalStateException(e);
          }
        }
      }
      default -> {}
    }
  }

  /** The strings of data, the longest first, so that a short one does not cut a long one. */
  private static List<String> sorted(Set<String> data) {
    return data.stream()
        .map(String::strip)
        .filter(each -> each.length() >= SHORTEST)
        .distinct()
        .sorted(Comparator.comparingInt(String::length).reversed())
        .toList();
  }

  /** The string literals of a class: the data that a fixture gives its component. */
  private static Set<String> constants(ClassModel model) {
    var found = new TreeSet<String>();
    for (var entry : model.constantPool()) {
      if (entry instanceof StringEntry literal) {
        found.add(literal.stringValue());
      }
    }
    return found;
  }

  /**
   * The HTML of the authored prose of the documentation of the API: the content of each section
   * ({@link ApiDocSection}) and of each piece of prose outside the sections ({@link ApiDocProse}).
   * The prose is a static property of the Kotlin views, public or internal: a {@code
   * List<ApiDocSection>} or an {@code ApiDocProse}.
   */
  private static List<String> prose() {
    var found = new ArrayList<String>();
    for (var model : classes("classpath*:" + ROOT + "**/*.class", VIEWS)) {
      if ((model.model.flags().flagsMask() & ClassFile.ACC_PUBLIC) == 0) {
        continue;
      }
      for (var method : load(model.model).getMethods()) {
        if (!Modifier.isStatic(method.getModifiers()) || method.getParameterCount() != 0) {
          continue;
        }
        if (method.getReturnType() == ApiDocProse.class) {
          found.add(Rendering.prose(WORDS, (ApiDocProse) invokeQuietly(method), EXAMPLES));
        } else if (method.getGenericReturnType() instanceof ParameterizedType list
            && list.getRawType() == List.class
            && list.getActualTypeArguments()[0] == ApiDocSection.class) {
          for (var section : (List<?>) invokeQuietly(method)) {
            found.add(Rendering.prose(WORDS, (ApiDocSection) section, EXAMPLES));
          }
        }
      }
    }
    return found;
  }

  private static Object invokeQuietly(Method method) {
    try {
      return method.invoke(null);
    } catch (IllegalAccessException | InvocationTargetException e) {
      throw new IllegalStateException(e);
    }
  }

  /** The classes that match {@code pattern}, in a jar whose path holds one of {@code places}. */
  private static List<Located> classes(String pattern, String... places) {
    var found = new ArrayList<Located>();
    try {
      for (Resource resource : new PathMatchingResourcePatternResolver().getResources(pattern)) {
        var location = resource.getURL().toExternalForm();
        if (List.of(places).stream().noneMatch(location::contains)) {
          continue;
        }
        try (var in = resource.getInputStream()) {
          found.add(new Located(location, ClassFile.of().parse(in.readAllBytes())));
        }
      }
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
    return found;
  }

  private static Class<?> load(ClassModel model) {
    try {
      return Class.forName(model.thisClass().asInternalName().replace('/', '.'));
    } catch (ClassNotFoundException e) {
      throw new IllegalStateException(e);
    }
  }

  private static List<Frame> frames() {
    var assets = Frame.Assets.of(new MockHttpServletRequest());
    var here = "/?q=rail&type=regulation";
    return List.of(
        new Frame(Theme.DARK, here, assets, new Frame.Results("rail", here), WORDS),
        new Frame(Theme.SYSTEM, here, assets, null, WORDS));
  }

  private record Located(String location, ClassModel model) {}

  /** A fixture run once: its name with its arguments, its HTML, and the data that it was given. */
  private record Run(String name, String html, List<String> data) {}

  /** Records the trace name of each composable that runs. */
  private static final class Tracer implements CompositionTracer {
    private final Set<String> ran = ConcurrentHashMap.newKeySet();
    private volatile boolean recording = true;

    @Override
    public void traceEventStart(int key, int dirty1, int dirty2, String info) {
      ran.add(info);
    }

    @Override
    public void traceEventEnd() {}

    @Override
    public boolean isTraceInProgress() {
      return recording;
    }
  }
}
