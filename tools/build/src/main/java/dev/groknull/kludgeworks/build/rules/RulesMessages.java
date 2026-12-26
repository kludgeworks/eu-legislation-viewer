// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.build.rules;

import io.cucumber.core.plugin.MessageFormatter;
import io.cucumber.messages.types.Envelope;
import io.cucumber.messages.types.GherkinDocument;
import io.cucumber.plugin.ConcurrentEventListener;
import io.cucumber.plugin.event.EventPublisher;
import io.cucumber.plugin.event.TestRunFinished;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Saves a run of the rules as Cucumber's messages, in {@code rules.ndjson}, and the records that
 * apply the rules ({@link RulesApplied}) beside it, in {@value RulesApplied#FILE}, each with the
 * group of its feature in the run. It also logs where a rule reaches a different rule ({@link
 * RuleCalls}). Under {@code bazel test}, the files are with the outputs of the test ({@code
 * TEST_UNDECLARED_OUTPUTS_DIR}). Else they are in the working directory.
 */
public final class RulesMessages implements ConcurrentEventListener {
  private final MessageFormatter messages;
  private final Path folder;
  private final List<RulesApplied.Applied> applied;
  private final List<GherkinDocument> documents = new CopyOnWriteArrayList<>();

  public RulesMessages() {
    var outputs = System.getenv("TEST_UNDECLARED_OUTPUTS_DIR");
    folder = outputs == null ? Path.of("") : Path.of(outputs);
    var loader = RulesMessages.class.getClassLoader();
    try {
      messages = new MessageFormatter(Files.newOutputStream(folder.resolve("rules.ndjson")));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    applied = RulesApplied.scan(loader).applied();
    RuleCalls.report(loader);
  }

  @Override
  public void setEventPublisher(EventPublisher publisher) {
    messages.setEventPublisher(publisher);
    publisher.registerHandlerFor(
        Envelope.class, envelope -> envelope.getGherkinDocument().ifPresent(documents::add));
    publisher.registerHandlerFor(TestRunFinished.class, finished -> saveApplied());
  }

  private void saveApplied() {
    try {
      RulesApplied.save(folder.resolve(RulesApplied.FILE), applied, List.copyOf(documents));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
