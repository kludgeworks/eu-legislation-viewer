// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.testsperline;

import io.cucumber.messages.ndjson.Json;
import io.cucumber.messages.types.Envelope;
import io.cucumber.messages.types.GherkinDocument;
import io.cucumber.messages.types.Pickle;
import io.cucumber.messages.types.Scenario;
import io.cucumber.messages.types.TestCase;
import io.cucumber.messages.types.TestCaseStarted;
import io.cucumber.messages.types.TestStepResultStatus;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import java.util.zip.ZipInputStream;
import org.jacoco.core.data.ExecutionDataReader;
import org.jacoco.core.data.ExecutionDataStore;

/**
 * The test runs of one order: what each test and each start of a test class hit, and which rule
 * examples passed. A folder of a run holds the undeclared outputs of one test target, as files or
 * as {@code outputs.zip}: the sessions of {@link PerTestListener}, and for a rules suite the
 * Cucumber messages ({@code rules.ndjson}) that {@code RulesMessages} writes.
 */
final class Runs {
  /** A test, or with the kind "fixture" the start of a test class. */
  record Test(String name, String kind, String status, ModuleCode.Hits hits) {}

  private final Map<String, Test> tests = new LinkedHashMap<>();
  private final Set<String> passedExamples = new TreeSet<>();

  static Runs read(ModuleCode code, List<Path> folders) throws IOException {
    var runs = new Runs();
    for (var folder : folders) {
      var files = files(folder);
      var ndjson = files.get("rules.ndjson");
      if (ndjson != null) {
        runs.passedExamples.addAll(readPassedExamples(ndjson));
      }
      var exec = files.get(PerTestListener.EXEC);
      var index = files.get(PerTestListener.INDEX);
      if (exec != null && index != null) {
        runs.add(code, exec, new String(index, StandardCharsets.UTF_8));
      }
    }
    return runs;
  }

  Map<String, Test> tests() {
    return tests;
  }

  /** The rule examples that passed, named by the feature and the line. */
  Set<String> passedExamples() {
    return passedExamples;
  }

  void add(ModuleCode code, byte[] exec, String index) throws IOException {
    var stores = new HashMap<String, ExecutionDataStore>();
    var reader = new ExecutionDataReader(new ByteArrayInputStream(exec));
    String[] session = {""};
    reader.setSessionInfoVisitor(info -> session[0] = info.getId());
    reader.setExecutionDataVisitor(
        data -> stores.computeIfAbsent(session[0], k -> new ExecutionDataStore()).put(data));
    reader.read();
    for (var line : index.lines().toList()) {
      var field = line.split("\t", -1);
      var store = stores.getOrDefault(field[0], new ExecutionDataStore());
      var hits = code.hits(store);
      tests.merge(
          field[2],
          new Test(field[2], field[1], field[3], hits),
          (a, b) -> {
            a.hits().methods().addAll(b.hits().methods());
            a.hits().lines().addAll(b.hits().lines());
            // The start of a class has no status. The row of its failure comes later.
            return b.status().isEmpty() ? a : new Test(a.name(), a.kind(), b.status(), a.hits());
          });
    }
  }

  private static Map<String, byte[]> files(Path folder) throws IOException {
    var files = new HashMap<String, byte[]>();
    var zip = folder.resolve("outputs.zip");
    if (Files.exists(zip)) {
      try (var in = new ZipInputStream(Files.newInputStream(zip))) {
        for (var entry = in.getNextEntry(); entry != null; entry = in.getNextEntry()) {
          files.put(
              Objects.requireNonNull(Path.of(entry.getName()).getFileName()).toString(),
              in.readAllBytes());
        }
      }
    }
    for (var name : List.of(PerTestListener.EXEC, PerTestListener.INDEX, "rules.ndjson")) {
      if (Files.exists(folder.resolve(name))) {
        files.put(name, Files.readAllBytes(folder.resolve(name)));
      }
    }
    return files;
  }

  /**
   * Reads the Cucumber messages of a rules suite. An example passes when each of its steps passes.
   */
  static Set<String> readPassedExamples(byte[] ndjson) throws IOException {
    var json = Json.instance().orElseThrow(() -> new IllegalStateException("No JSON provider"));
    var deserializer = json.deserializer(Envelope.class);
    var lines = new HashMap<String, String>();
    var pickles = new HashMap<String, Pickle>();
    var cases = new HashMap<String, TestCase>();
    var started = new HashMap<String, TestCaseStarted>();
    var results = new HashMap<String, TestStepResultStatus>();
    for (var line : new String(ndjson, StandardCharsets.UTF_8).lines().toList()) {
      if (line.isBlank()) {
        continue;
      }
      var envelope = deserializer.readValue(line);
      envelope.getGherkinDocument().ifPresent(document -> lines.putAll(lines(document)));
      envelope.getPickle().ifPresent(pickle -> pickles.put(pickle.getId(), pickle));
      envelope.getTestCase().ifPresent(test -> cases.put(test.getId(), test));
      envelope.getTestCaseStarted().ifPresent(start -> started.put(start.getId(), start));
      envelope
          .getTestStepFinished()
          .ifPresent(step -> {
            var start = started.get(step.getTestCaseStartedId());
            var test = start == null ? null : cases.get(start.getTestCaseId());
            var pickle = test == null ? null : pickles.get(test.getPickleId());
            var name = pickle == null ? null : lines.get(pickle.getAstNodeIds().getLast());
            if (name != null) {
              results.merge(
                  name,
                  step.getTestStepResult().getStatus(),
                  (a, b) -> a == TestStepResultStatus.PASSED ? b : a);
            }
          });
    }
    var passed = new TreeSet<String>();
    results.forEach((name, status) -> {
      if (status == TestStepResultStatus.PASSED) {
        passed.add(name);
      }
    });
    return passed;
  }

  /** The name of each scenario and each row of examples, by Cucumber's id: the feature and line. */
  private static Map<String, String> lines(GherkinDocument document) {
    var uri = document.getUri().orElse("").replaceFirst("^classpath:", "");
    var names = new HashMap<String, String>();
    document
        .getFeature()
        .ifPresent(feature ->
            feature.getChildren().stream()
                .flatMap(child ->
                    Stream.concat(
                        child.getScenario().stream(),
                        child.getRule().stream()
                            .flatMap(rule -> rule.getChildren().stream())
                            .flatMap(inRule -> inRule.getScenario().stream())))
                .forEach(scenario -> names.putAll(lines(uri, scenario))));
    return names;
  }

  private static Map<String, String> lines(String uri, Scenario scenario) {
    var names = new HashMap<String, String>();
    names.put(scenario.getId(), uri + ":" + scenario.getLocation().getLine());
    scenario.getExamples().stream()
        .flatMap(examples -> examples.getTableBody().stream())
        .forEach(row -> names.put(row.getId(), uri + ":" + row.getLocation().getLine()));
    return names;
  }
}
