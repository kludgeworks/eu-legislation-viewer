// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.testsperline;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.junit.platform.engine.TestExecutionResult;
import org.junit.platform.engine.UniqueId;
import org.junit.platform.engine.support.descriptor.ClassSource;
import org.junit.platform.engine.support.descriptor.ClasspathResourceSource;
import org.junit.platform.engine.support.descriptor.FilePosition;
import org.junit.platform.engine.support.descriptor.MethodSource;
import org.junit.platform.launcher.TestExecutionListener;
import org.junit.platform.launcher.TestIdentifier;
import org.junit.platform.launcher.TestPlan;

/**
 * Gives each test its own JaCoCo session, in a JVM that starts with the JaCoCo agent ({@code
 * output=none}). All sessions go to {@value #EXEC} in the undeclared outputs of the test, and
 * {@value #INDEX} names them.
 *
 * <p>A test is a session {@code t<n>}. The start of a test class (its Spring context, its
 * {@code @BeforeAll}) is a session {@code fix<n>}. What runs between two tests is {@code gap<n>}. A
 * parametrised method starts a new gap, in which JUnit makes the arguments of its first call: that
 * gap is a part of the call. A container that fails is a row of the kind "fixture" with its status.
 * The JaCoCo probes are global in a JVM, so the run has one thread.
 */
// The methods of the interface start with "test": they are not tests.
@SuppressWarnings("PMD.UnitTestShouldUseTestAnnotation")
public final class PerTestListener implements TestExecutionListener {
  static final String EXEC = "testsperline.exec";
  static final String INDEX = "testsperline.tsv";

  /** A kind of test, and how the name of its class or suite ends. */
  private record Kind(String suffix, String name) {}

  /** The first match wins. */
  private static final List<Kind> KINDS =
      List.of(
          new Kind("KnownBugs", "known-bugs"),
          new Kind("Rules", "feature"),
          new Kind("ModuleIT", "module"),
          new Kind("AdapterIT", "adapter"),
          new Kind("ControllerIT", "web"),
          new Kind("ApiDocumentationIT", "api-docs"),
          new Kind("ApplicationIT", "application"),
          new Kind("Test", "domain"));

  private final @Nullable Sessions agent;
  private final Path exec;
  private final Path index;
  private int count;
  private String session = "start";

  /** Gives the probes of a session. The tests give a stand-in for the agent. */
  @FunctionalInterface
  interface Sessions {
    /** Returns the probes of the session {@code name}, resets them and starts {@code next}. */
    byte[] take(String name, String next) throws ReflectiveOperationException;
  }

  /** The JaCoCo agent, which the listener reaches by reflection: it is not on the classpath. */
  private record Agent(Object agent, Method setSessionId, Method getExecutionData)
      implements Sessions {
    static @Nullable Agent find() {
      try {
        var api = Class.forName("org.jacoco.agent.rt.IAgent");
        return new Agent(
            Class.forName("org.jacoco.agent.rt.RT").getMethod("getAgent").invoke(null),
            api.getMethod("setSessionId", String.class),
            api.getMethod("getExecutionData", boolean.class));
      } catch (ReflectiveOperationException | LinkageError | IllegalStateException e) {
        return null;
      }
    }

    @Override
    public byte[] take(String name, String next) throws ReflectiveOperationException {
      setSessionId.invoke(agent, name);
      var probes = (byte[]) getExecutionData.invoke(agent, true);
      setSessionId.invoke(agent, next);
      return probes;
    }
  }

  public PerTestListener() {
    this(Agent.find(), outputs());
  }

  PerTestListener(@Nullable Sessions agent, Path folder) {
    this.agent = agent;
    exec = folder.resolve(EXEC);
    index = folder.resolve(INDEX);
  }

  private static Path outputs() {
    var outputs = System.getenv("TEST_UNDECLARED_OUTPUTS_DIR");
    return outputs == null ? Path.of("") : Path.of(outputs);
  }

  @Override
  public void executionStarted(TestIdentifier id) {
    if (agent == null) {
      return;
    }
    if (id.isContainer() && id.getSource().orElse(null) instanceof ClassSource source) {
      switchTo(next("fix"));
      record("fixture", fixture(id, source), "");
    } else if (id.isContainer() && id.getSource().orElse(null) instanceof MethodSource) {
      switchTo(next("gap")); // The setup of the class stays with the fixture.
    } else if (id.isTest()) {
      var call = id.getUniqueIdObject().getLastSegment().getType().endsWith("-template-invocation");
      if (call && session.startsWith("gap")) {
        session = next("t"); // The probes of the gap stay, under the name of the call.
      } else {
        switchTo(next("t"));
      }
    }
  }

  @Override
  public void executionFinished(TestIdentifier id, TestExecutionResult result) {
    if (agent == null) {
      return;
    }
    if (id.isTest()) {
      record(kind(id), name(id), result.getStatus().name());
      switchTo(next("gap"));
    } else if (result.getStatus() != TestExecutionResult.Status.SUCCESSFUL) {
      var name =
          id.getSource().orElse(null) instanceof ClassSource source
              ? fixture(id, source)
              : name(id);
      record("fixture", name, result.getStatus().name());
    }
  }

  @Override
  public void testPlanExecutionFinished(TestPlan testPlan) {
    if (agent != null) {
      switchTo("end");
    }
  }

  private String next(String prefix) {
    count++;
    return String.format(Locale.ROOT, "%s%05d", prefix, count);
  }

  /** Writes the probes of the current session, and starts the session {@code name}. */
  private void switchTo(String name) {
    var jacoco = Objects.requireNonNull(agent);
    try {
      var probes = jacoco.take(session, name);
      Files.write(exec, probes, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    } catch (ReflectiveOperationException e) {
      throw new IllegalStateException("The JaCoCo agent refused the session " + name, e);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    session = name;
  }

  private void record(String kind, String name, String status) {
    var line = String.join("\t", session, kind, name.replace('\t', ' '), status) + "\n";
    try {
      Files.writeString(
          index,
          line,
          StandardCharsets.UTF_8,
          StandardOpenOption.CREATE,
          StandardOpenOption.APPEND);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /**
   * The name of a test: its class and method, with the index of each call of a parametrised method
   * or class, or the feature and line of a Cucumber example. A display name can hold the text of
   * the arguments, which can change from run to run, so the name does not use it.
   */
  static String name(TestIdentifier id) {
    return switch (id.getSource().orElse(null)) {
      case MethodSource method ->
          simple(method.getClassName()) + "#" + method.getMethodName() + invocations(id);
      case ClasspathResourceSource resource ->
          resource.getClasspathResourceName() + line(resource.getPosition().orElse(null));
      case null, default -> id.getUniqueId();
    };
  }

  private static String fixture(TestIdentifier id, ClassSource source) {
    return "fixture:" + simple(source.getClassName()) + invocations(id);
  }

  private static String line(@Nullable FilePosition position) {
    return position == null ? "" : ":" + position.getLine();
  }

  private static String invocations(TestIdentifier id) {
    var text = new StringBuilder();
    for (var segment : id.getUniqueIdObject().getSegments()) {
      // A call of a parametrised method or class, a repetition and a dynamic test: "#<index>".
      if (segment.getValue().startsWith("#")) {
        text.append('[').append(segment.getValue().replace("#", "")).append(']');
      }
    }
    return text.toString();
  }

  private static String simple(String type) {
    return type.substring(type.lastIndexOf('.') + 1);
  }

  /** The kind of a test, from the end of the name of its class or of its suite. */
  static String kind(TestIdentifier id) {
    var type =
        id.getSource().orElse(null) instanceof MethodSource method
            ? method.getClassName()
            : suite(id.getUniqueIdObject());
    return KINDS.stream()
        .filter(kind -> type.endsWith(kind.suffix()))
        .findFirst()
        .map(Kind::name)
        .orElse("other");
  }

  private static String suite(UniqueId id) {
    return id.getSegments().stream()
        .filter(segment -> segment.getType().equals("suite"))
        .findFirst()
        .map(UniqueId.Segment::getValue)
        .orElse("");
  }
}
