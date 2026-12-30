// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.testsperline;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.testsperline.sample.Sample;
import dev.groknull.kludgeworks.testsperline.sample.SampleBuilder;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jacoco.core.data.ExecutionDataWriter;
import org.jacoco.core.instr.Instrumenter;
import org.jacoco.core.runtime.LoggerRuntime;
import org.jacoco.core.runtime.RuntimeData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The reader on a made-up class with a known answer. The test instruments {@link Sample} as the
 * agent does, and runs its methods in sessions as the listener names them.
 */
class TestsPerMethodTest {
  private static final String PREFIX = "dev/groknull/kludgeworks/testsperline/sample/";

  @Test
  void countsTheTestsOfEachMethodWithItsLambdaAndWithoutTheStaticInitialiser(@TempDir Path run)
      throws Exception {
    var report = report(run);

    assertThat(report.methods())
        .extracting(Report.MethodRow::method)
        .containsExactly(
            "Sample.one(int)",
            "Sample.two(int)"); // JaCoCo leaves out an empty private constructor.
    assertThat(method(report, "Sample.one(int)").tests()).isEqualTo(3);
    assertThat(method(report, "Sample.one(int)").kinds())
        .containsExactlyInAnyOrderEntriesOf(Map.of("domain", 2, "feature", 1));
    assertThat(method(report, "Sample.one(int)").lines())
        .isNotEmpty()
        .allSatisfy((line, tests) -> assertThat(tests).isEqualTo(3));
    assertThat(method(report, "Sample.two(int)").names()).containsExactly("SampleTest#second");
  }

  @Test
  void leavesOutAClassWhoseSourceFileIsNotInTheSourceFolders(@TempDir Path run) throws Exception {
    var report = report(run);

    assertThat(report.generated()).containsExactly("SampleBuilder");
    assertThat(report.methods())
        .extracting(Report.MethodRow::method)
        .noneMatch(m -> m.startsWith("SampleBuilder"));
  }

  @Test
  void flagsAJUnitTestWhoseLinesAPassingExampleHits(@TempDir Path run) throws Exception {
    var rows = report(run);

    assertThat(test(rows, "SampleTest#first").onlyMethods()).isEmpty();
    assertThat(test(rows, "SampleTest#first").byExamples()).isTrue();
    assertThat(test(rows, "SampleTest#second").onlyMethods()).containsExactly("Sample.two(int)");
    assertThat(test(rows, "SampleTest#second").byExamples()).isFalse();
    assertThat(test(rows, "rules/sample.feature:3").byExamples()).isNull();
    assertThat(test(rows, "fixture:SampleTest").kind()).isEqualTo("fixture");
  }

  @Test
  void readsWhichExamplesPassedFromTheCucumberMessages() throws IOException {
    assertThat(Runs.readPassedExamples(ndjson())).containsExactly("rules/sample.feature:3");
  }

  @Test
  void leavesOutAKotlinLineOfOnlyBrackets() {
    assertThat(ModuleCode.onlyBrackets("    ) {")).isTrue();
    assertThat(ModuleCode.onlyBrackets("    Text(title)")).isFalse();
  }

  private static Report.MethodRow method(Report report, String name) {
    return report.methods().stream().filter(m -> m.method().equals(name)).findFirst().orElseThrow();
  }

  private static Report.TestRow test(Report report, String name) {
    return report.tests().stream().filter(t -> t.test().equals(name)).findFirst().orElseThrow();
  }

  private static Report report(Path run) throws IOException, ReflectiveOperationException {
    var bytes = bytes(Sample.class);
    var name = PREFIX + "Sample";
    var runtime = new LoggerRuntime();
    var instrumented = new Instrumenter(runtime).instrument(bytes, name);
    var data = new RuntimeData();
    start(runtime, data);
    var type =
        new OneClassLoader(name.replace('/', '.'), instrumented).loadClass(name.replace('/', '.'));
    Method one = type.getMethod("one", int.class);
    Method two = type.getMethod("two", int.class);
    var exec = new ByteArrayOutputStream();
    var writer = new ExecutionDataWriter(exec);
    session(data, writer, "fix00001");
    session(data, writer, "t00002");
    two.invoke(null, 1);
    one.invoke(null, 2);
    session(data, writer, "t00003");
    one.invoke(null, 3);
    session(data, writer, "t00004");
    one.invoke(null, 1);
    session(data, writer, "end");
    runtime.shutdown();
    Files.write(run.resolve(PerTestListener.EXEC), exec.toByteArray());
    Files.writeString(
        run.resolve(PerTestListener.INDEX),
        """
        fix00001\tfixture\tfixture:SampleTest\t
        t00002\tdomain\tSampleTest#second\tSUCCESSFUL
        t00003\tfeature\trules/sample.feature:3\tSUCCESSFUL
        t00004\tdomain\tSampleTest#first\tSUCCESSFUL\
        """);
    Files.write(run.resolve("rules.ndjson"), ndjson());
    var sources = Files.createDirectories(run.resolve("src").resolve(PREFIX));
    Files.writeString(sources.resolve("Sample.java"), "");
    var code = new ModuleCode(PREFIX, List.of(run.resolve("src")));
    code.addClass(bytes);
    code.addClass(bytes(SampleBuilder.class));
    return Report.of("sample", code, Runs.read(code, List.of(run)), null);
  }

  private static void start(LoggerRuntime runtime, RuntimeData data) {
    try {
      runtime.startup(data);
    } catch (Exception e) {
      throw new IllegalStateException("JaCoCo's runtime did not start", e);
    }
  }

  private static byte[] bytes(Class<?> type) throws IOException {
    try (InputStream in = type.getResourceAsStream(type.getSimpleName() + ".class")) {
      return Objects.requireNonNull(in).readAllBytes();
    }
  }

  private static void session(RuntimeData data, ExecutionDataWriter writer, String name)
      throws IOException {
    data.collect(writer, writer, true);
    data.setSessionId(name);
  }

  static byte[] ndjson() {
    var document =
        """
        {"gherkinDocument":{"uri":"classpath:rules/sample.feature","comments":[],"feature":{"location":{"line":1,"column":1},"tags":[],"language":"en","keyword":"Feature","name":"S","description":"","children":[\
        {"scenario":{"id":"s1","location":{"line":3,"column":3},"tags":[],"keyword":"Example","name":"one","description":"","steps":[],"examples":[]}},\
        {"scenario":{"id":"s2","location":{"line":5,"column":3},"tags":[],"keyword":"Example","name":"two","description":"","steps":[],"examples":[]}}]}}}
        """;
    var text = new StringBuilder(document);
    for (var example : List.of("1:PASSED", "2:FAILED")) {
      var n = example.substring(0, 1);
      text.append(
          """
          {"pickle":{"id":"p%1$s","uri":"classpath:rules/sample.feature","name":"x","language":"en","steps":[],"tags":[],"astNodeIds":["s%1$s"]}}
          {"testCase":{"id":"c%1$s","pickleId":"p%1$s","testSteps":[]}}
          {"testCaseStarted":{"id":"r%1$s","testCaseId":"c%1$s","attempt":0,"timestamp":{"seconds":0,"nanos":0}}}
          {"testStepFinished":{"testCaseStartedId":"r%1$s","testStepId":"x","testStepResult":{"status":"%2$s","duration":{"seconds":0,"nanos":0}},"timestamp":{"seconds":0,"nanos":0}}}
          """
              .formatted(n, example.substring(2)));
    }
    return text.toString().getBytes(StandardCharsets.UTF_8);
  }

  /** Defines one instrumented class and leaves the others to its parent. */
  private static final class OneClassLoader extends ClassLoader {
    private final String name;
    private final byte[] bytes;

    OneClassLoader(String name, byte[] bytes) {
      super(Thread.currentThread().getContextClassLoader());
      this.name = name;
      this.bytes = bytes.clone();
    }

    @Override
    protected Class<?> loadClass(String className, boolean resolve) throws ClassNotFoundException {
      if (className.equals(name)) {
        var loaded = findLoadedClass(className);
        return loaded != null ? loaded : defineClass(name, bytes, 0, bytes.length);
      }
      return super.loadClass(className, resolve);
    }
  }
}
