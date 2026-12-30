// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.cellar;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchRuntimeException;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServiceUnavailable;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ResponseCreator;

/**
 * Tests which failures of the module {@link CellarFailures} counts as Cellar not answering. The
 * failures are as the callers see them.
 */
class CellarFailuresTest {
  static final URI ITEM =
      URI.create(
          "http://publications.europa.eu/resource/cellar/8f145680-d086-4e3d-b6a0-a8b83cdc04b9.0006.01/DOC_1");
  static final MediaType FORMEX = MediaType.parseMediaType("application/xml;type=fmx4");
  static final MediaType RESULTS = MediaType.parseMediaType("application/sparql-results+json");

  /**
   * Each row is a request, the answer of Cellar, and whether the failure counts as Cellar not
   * answering. A limit of rows of 4 makes the recorded answer as long as the limit, so it can be
   * cut off.
   */
  @ParameterizedTest(name = "{0}")
  @MethodSource("failures")
  void isCellarNotAnsweringOnlyWhenItIsBusyDownTooSlowOrBreaksOff(
      String answer, URI request, ResponseCreator response, int maxRows, boolean unavailable) {
    var mock = Recorded.Mock.of(Recorded.properties(maxRows));
    mock.server().expect(requestTo(request)).andRespond(response);

    var failure =
        catchRuntimeException(() -> {
          if (ITEM.equals(request)) {
            read(mock);
          } else {
            mock.sparql().select("{}");
          }
        });

    assertThat(CellarFailures.unavailable(failure)).isEqualTo(unavailable);
  }

  static Stream<Arguments> failures() {
    var all = 1_000_000;
    return Stream.of(
        arguments("busy", Recorded.SPARQL, withStatus(HttpStatus.TOO_MANY_REQUESTS), all, true),
        arguments("down", ITEM, withServiceUnavailable(), all, true),
        arguments(
            "too slow",
            Recorded.SPARQL,
            withException(new SocketTimeoutException("Read timed out")),
            all,
            true),
        arguments(
            "breaks off",
            Recorded.SPARQL,
            withSuccess(new InputStreamResource(new Broken()), RESULTS),
            all,
            true),
        arguments(
            "breaks off",
            ITEM,
            withSuccess(new InputStreamResource(new Broken()), FORMEX),
            all,
            true),
        arguments("refuses", ITEM, withResourceNotFound(), 4, false),
        arguments(
            "can be cut off",
            Recorded.SPARQL,
            withSuccess(Recorded.bytes("sparql-32009D0959.json"), RESULTS),
            4,
            false));
  }

  private static byte[] read(Recorded.Mock mock) {
    return mock.contentStreams()
        .read(
            ITEM,
            in -> {
              try {
                return in.readAllBytes();
              } catch (IOException e) {
                throw new UncheckedIOException(e);
              }
            });
  }

  /**
   * A body whose connection is lost after its first bytes. It has no multi-byte read: the one of
   * InputStream returns the bytes before the loss, as a network does.
   */
  @SuppressWarnings("InputStreamSlowMultibyteRead")
  private static final class Broken extends InputStream {
    private static final int BYTES_BEFORE_LOSS = 10;

    private int sent;

    @Override
    public int read() throws IOException {
      if (sent++ < BYTES_BEFORE_LOSS) {
        return '{';
      }
      throw new IOException("connection reset");
    }
  }
}
