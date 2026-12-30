// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.image.infra;

import dev.kludgeworks.eulaw.cellar.CellarFailures;
import dev.kludgeworks.eulaw.cellar.ContentStreams;
import dev.kludgeworks.eulaw.cellar.ContentStreams.StreamTooLargeException;
import dev.kludgeworks.eulaw.image.ImageGoneException;
import dev.kludgeworks.eulaw.image.ImageUnavailableException;
import dev.kludgeworks.eulaw.image.application.SourceFetcher;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;

/** Downloads Formex TIFF items from Cellar through {@link ContentStreams}. */
@Component
class CellarSourceFetcher implements SourceFetcher {

  private final ContentStreams streams;

  CellarSourceFetcher(ContentStreams streams) {
    this.streams = streams;
  }

  @Override
  public byte[] fetch(URI uri, long maxBytes) {
    try {
      return streams.read(
          uri,
          maxBytes,
          in -> {
            try {
              return in.readAllBytes();
            } catch (IOException e) {
              throw new UncheckedIOException(e);
            }
          });
    } catch (HttpClientErrorException e) {
      var status = e.getStatusCode();
      if (status == HttpStatus.NOT_FOUND || status == HttpStatus.GONE) {
        throw new ImageGoneException("Cellar does not have image " + uri + ": " + status, e);
      }
      throw new ImageUnavailableException("Fetching image " + uri + " failed: " + status, e);
    } catch (StreamTooLargeException e) {
      throw new ImageGoneException("Image " + uri + " rejected: " + e.getMessage(), e);
    } catch (RuntimeException e) {
      if (CellarFailures.unavailable(e)) {
        throw new ImageUnavailableException("Cellar unavailable for image " + uri, e);
      }
      throw e;
    }
  }
}
