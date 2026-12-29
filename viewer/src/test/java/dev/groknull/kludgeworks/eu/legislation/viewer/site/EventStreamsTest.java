// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class EventStreamsTest {
  private final OpenStreams open = new OpenStreams();
  private final List<String> sent = new ArrayList<>();

  private EventStreams<String> streams(EventStreams.Sender<String> sender) {
    return new EventStreams<>(open, Duration.ofMinutes(1), sender);
  }

  @Test
  void sendsTheStateWhenItOpensAndAgainOnlyWhenItsKeyChanges() {
    var streams =
        streams((emitter, key) -> {
          sent.add(key);
          return false;
        });

    streams.open("a");
    streams.open("b");
    streams.changed("a"::equals);

    assertThat(sent).containsExactly("a", "b", "a");
    assertThat(open.count()).isEqualTo(2);
  }

  @Test
  void endsAStreamWhoseStateIsFinal() {
    var streams =
        streams((emitter, key) -> {
          sent.add(key);
          return true;
        });

    streams.open("a");
    streams.changed("a"::equals);

    assertThat(sent).containsExactly("a");
    assertThat(open.count()).isZero();
  }

  @Test
  void forgetsAStreamWhoseClientWentAway() {
    var streams =
        streams((emitter, key) -> {
          sent.add(key);
          throw new IOException("The client went away.");
        });

    streams.open("a");
    streams.changed("a"::equals);

    assertThat(sent).containsExactly("a");
  }
}
