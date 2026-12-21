// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.build.errorprone;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.json.JsonMapper;

/**
 * The part of SARIF 2.1.0 that the Error Prone tools write and read. {@link ErrorProneAction}
 * writes one run for each target, and {@link ErrorProneFix} reads these runs and writes its report
 * as one run. A null field is not written.
 */
final class Sarif {
  private static final JsonMapper JSON =
      JsonMapper.builder()
          .changeDefaultPropertyInclusion(i -> i.withValueInclusion(JsonInclude.Include.NON_NULL))
          .build();

  private Sarif() {}

  record Log(@JsonProperty("$schema") String schema, String version, List<Run> runs) {}

  record Run(Tool tool, @Nullable List<Invocation> invocations, List<Result> results) {}

  record Tool(Driver driver) {}

  record Driver(String name, @Nullable List<Rule> rules) {}

  record Rule(String id) {}

  /** For a target: false when javac failed, and javac's other output as notifications. */
  record Invocation(boolean executionSuccessful, List<Notification> toolExecutionNotifications) {}

  record Notification(String level, Message message) {}

  record Result(String ruleId, String level, Message message, List<Location> locations) {}

  record Message(String text) {}

  record Location(PhysicalLocation physicalLocation) {}

  record PhysicalLocation(ArtifactLocation artifactLocation, @Nullable Region region) {}

  record ArtifactLocation(String uri) {}

  record Region(long startLine, @Nullable Long startColumn) {}

  static Log log(List<Run> runs) {
    return new Log("https://json.schemastore.org/sarif-2.1.0.json", "2.1.0", runs);
  }

  static Run run(
      @Nullable List<Rule> rules, @Nullable Invocation invocation, List<Result> results) {
    return new Run(
        new Tool(new Driver("Error Prone", rules)),
        invocation == null ? null : List.of(invocation),
        results);
  }

  /** A location in a file. SARIF counts from 1: a line or a column below 1 is not written. */
  static Location location(String file, long line, long column) {
    Region region = line < 1 ? null : new Region(line, column < 1 ? null : column);
    return new Location(new PhysicalLocation(new ArtifactLocation(file), region));
  }

  static String write(Log log) {
    return JSON.writerWithDefaultPrettyPrinter().writeValueAsString(log) + "\n";
  }

  static Log read(String json) {
    return JSON.readValue(json, Log.class);
  }
}
