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
 * Saves a run of the rules as Cucumber's messages ({@code rules.ndjson}) and the rule records
 * ({@value RulesApplied#FILE}), from which the wiki is written.
 */
public final class RulesMessages implements ConcurrentEventListener {
  private final MessageFormatter messages;
  private final Path folder;
  private final List<RulesApplied.Applied> applied;
  private final List<GherkinDocument> documents = new CopyOnWriteArrayList<>();

  public RulesMessages() {
    var outputs = System.getenv("TEST_UNDECLARED_OUTPUTS_DIR");
    folder = outputs == null ? Path.of("") : Path.of(outputs);
    try {
      messages = new MessageFormatter(Files.newOutputStream(folder.resolve("rules.ndjson")));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    applied = RulesApplied.scan(Thread.currentThread().getContextClassLoader()).applied();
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
