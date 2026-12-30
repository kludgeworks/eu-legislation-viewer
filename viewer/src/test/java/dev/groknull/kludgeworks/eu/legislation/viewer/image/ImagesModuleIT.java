// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.image;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextRemoved;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextReplaced;
import dev.groknull.kludgeworks.eu.legislation.viewer.image.Images.Rendition;
import dev.groknull.kludgeworks.eu.legislation.viewer.image.Images.Source;
import dev.groknull.kludgeworks.eu.legislation.viewer.image.Images.Variant;
import dev.groknull.kludgeworks.eu.legislation.viewer.image.application.SourceFetcher;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.Kind;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.modulith.test.Scenario;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * Tests the images of stored texts through the module's API, with the real store in Postgres and
 * the real renderer. Only the download from Cellar is a double.
 */
@Kind.ModuleIT(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestPropertySource(
    properties = {
      "viewer.image.max-fetches=1",
      "viewer.image.cache.max-bytes=4096",
      "viewer.image.cache.eviction-batch=1"
    })
class ImagesModuleIT {
  private static final String FILE = "fig_1.tif";
  private static final URI MANIFESTATION = URI.create("http://cellar/manifest");
  private static final String CELEX = "32015R1998";
  private static final Duration MINUTE = Duration.ofMinutes(1);

  @Autowired Images images;
  @MockitoBean SourceFetcher fetcher;
  private final List<Held> downloads = new ArrayList<>();

  // A test that fails must not leave a download that holds the only permit for the next test.
  @AfterEach
  void releaseTheDownloads() {
    downloads.forEach(Held::release);
  }

  @Test
  void coalescesConcurrentCacheMissesIntoOneFetch() throws Exception {
    var text = new TextId(900_011);
    var secondText = new TextId(900_012);
    var item = URI.create("http://cellar/item/coalesce");
    images.register(text, MANIFESTATION, List.of(new Source(FILE, item, "image/tiff", null)));
    images.register(secondText, MANIFESTATION, List.of(new Source(FILE, item, "image/tiff", null)));
    var tiff = noisyTiff(11);
    var download = held(tiff);
    when(fetcher.fetch(eq(item), anyLong())).thenAnswer(_ -> download.fetch());

    var first = Request.start(() -> images.rendition(text, FILE, Variant.PREVIEW).orElseThrow());
    download.entered();
    var second =
        Request.start(() -> images.rendition(secondText, FILE, Variant.PREVIEW).orElseThrow());
    second.waits();
    await()
        .during(Duration.ofMillis(30))
        .atMost(Duration.ofSeconds(1))
        .until(() -> download.count() == 1);
    download.release();

    var a = first.answer();
    var b = second.answer();
    verify(fetcher).fetch(eq(item), anyLong());
    assertThat(a.sourceSha256()).isEqualTo(b.sourceSha256()).isEqualTo(sha256(tiff));
    assertThat(a.webp()).isNotEmpty().isEqualTo(b.webp());
    assertThat(images.sourceDigest(secondText, FILE)).hasValue(sha256(tiff));
  }

  @Test
  void isolatesConcurrentMissesWhenPinnedDigestsDifferForSameItemUri() throws Exception {
    var text = new TextId(900_021);
    var otherText = new TextId(900_022);
    var item = URI.create("http://cellar/item/isolate");
    var tiff = noisyTiff(21);
    images.register(
        text,
        MANIFESTATION,
        List.of(new Source(FILE, item, "image/tiff", "0000000000000000000000000000000000000000")));
    images.register(
        otherText, MANIFESTATION, List.of(new Source(FILE, item, "image/tiff", sha1(tiff))));
    var download = held(tiff);
    when(fetcher.fetch(eq(item), anyLong())).thenAnswer(_ -> download.fetch());

    var badFirst = Request.start(() -> images.rendition(text, FILE, Variant.PREVIEW).orElseThrow());
    download.entered();
    // One download at a time: the second request waits for its own download, not for the first.
    var goodSecond =
        Request.start(() -> images.rendition(otherText, FILE, Variant.PREVIEW).orElseThrow());
    goodSecond.waits();
    download.release();

    assertThatThrownBy(badFirst::answer).hasCauseInstanceOf(ImageGoneException.class);
    assertThat(goodSecond.answer().sourceSha256()).isEqualTo(sha256(tiff));
    assertThat(download.count()).isEqualTo(2);
  }

  @Test
  void throwsGoneWhenEvictedRenditionReturnsChangedBytesFromUpstream() {
    var text = new TextId(900_031);
    var itemOne = URI.create("http://cellar/item/changed-1");
    var itemTwo = URI.create("http://cellar/item/changed-2");
    images.register(
        text,
        MANIFESTATION,
        List.of(
            new Source(FILE, itemOne, "image/tiff", null),
            new Source("fig_2.tif", itemTwo, "image/tiff", null)));
    when(fetcher.fetch(eq(itemOne), anyLong())).thenReturn(noisyTiff(31));
    when(fetcher.fetch(eq(itemTwo), anyLong())).thenReturn(noisyTiff(32));

    var first = images.rendition(text, FILE, Variant.PREVIEW).orElseThrow();
    assertThat(first.webp().length).isGreaterThan(4096);
    // A second rendition over the limit of the cache evicts the first.
    assertThat(images.rendition(text, "fig_2.tif", Variant.PREVIEW)).isPresent();
    when(fetcher.fetch(eq(itemOne), anyLong())).thenReturn(noisyTiff(33));

    assertThatThrownBy(() -> images.rendition(text, FILE, Variant.PREVIEW))
        .isInstanceOf(ImageGoneException.class)
        .hasMessageContaining("changed");
    assertThatThrownBy(() -> images.rendition(text, FILE, Variant.PREVIEW))
        .isInstanceOf(ImageGoneException.class)
        .hasMessageContaining("Source bytes changed");
    verify(fetcher, times(2)).fetch(eq(itemOne), anyLong());
  }

  @Test
  void throwsGoneOnRdfSha1MismatchAndDoesNotRetryCellar() {
    var text = new TextId(900_041);
    var item = URI.create("http://cellar/item/sha1");
    images.register(
        text,
        MANIFESTATION,
        List.of(new Source(FILE, item, "image/tiff", "0000000000000000000000000000000000000000")));
    when(fetcher.fetch(eq(item), anyLong())).thenReturn(noisyTiff(41));

    assertThatThrownBy(() -> images.rendition(text, FILE, Variant.PREVIEW))
        .isInstanceOf(ImageGoneException.class)
        .hasMessageContaining("SHA-1");
    assertThatThrownBy(() -> images.rendition(text, FILE, Variant.PREVIEW))
        .isInstanceOf(ImageGoneException.class);
    verify(fetcher).fetch(eq(item), anyLong());
  }

  @Test
  void retriesAfterTransientUnavailableWithoutMarkingGone() {
    var text = new TextId(900_051);
    var item = URI.create("http://cellar/item/retry");
    images.register(text, MANIFESTATION, List.of(new Source(FILE, item, "image/tiff", null)));
    when(fetcher.fetch(eq(item), anyLong()))
        .thenThrow(new ImageUnavailableException("timeout"))
        .thenReturn(noisyTiff(51));

    assertThatThrownBy(() -> images.rendition(text, FILE, Variant.PREVIEW))
        .isInstanceOf(ImageUnavailableException.class);
    assertThat(images.rendition(text, FILE, Variant.PREVIEW)).isPresent();
    verify(fetcher, times(2)).fetch(eq(item), anyLong());
  }

  @Test
  void limitsConcurrentCellarDownloads() throws Exception {
    var text = new TextId(900_061);
    var itemOne = URI.create("http://cellar/item/limit-1");
    var itemTwo = URI.create("http://cellar/item/limit-2");
    var fileTwo = "fig_2.tif";
    images.register(
        text,
        MANIFESTATION,
        List.of(
            new Source(FILE, itemOne, "image/tiff", null),
            new Source(fileTwo, itemTwo, "image/tiff", null)));
    var active = new AtomicInteger();
    var peak = new AtomicInteger();
    var heldOne = held(noisyTiff(61));
    var heldTwo = held(noisyTiff(62));
    when(fetcher.fetch(eq(itemOne), anyLong())).thenAnswer(_ -> counted(active, peak, heldOne));
    when(fetcher.fetch(eq(itemTwo), anyLong())).thenAnswer(_ -> counted(active, peak, heldTwo));
    heldTwo.release();

    var first = Request.start(() -> images.rendition(text, FILE, Variant.PREVIEW).orElseThrow());
    heldOne.entered();
    var second =
        Request.start(() -> images.rendition(text, fileTwo, Variant.PREVIEW).orElseThrow());
    second.waits();
    assertThat(peak.get()).isEqualTo(1);
    heldOne.release();

    first.answer();
    second.answer();
    assertThat(peak.get()).isEqualTo(1);
  }

  @Test
  void removesSourcesOnTextReplacedAndTextRemoved(Scenario scenario) {
    var replaced = new TextId(900_071);
    images.register(replaced, MANIFESTATION, List.of(source("replaced")));

    scenario
        .publish(new TextReplaced(replaced, new TextId(900_072), CELEX, Language.ENG))
        .andWaitAtMost(MINUTE)
        .andWaitForStateChange(() -> images.sourceUris(replaced), Map::isEmpty)
        .andVerify(uris -> assertThat(uris).isEmpty());

    var removed = new TextId(900_073);
    images.register(removed, MANIFESTATION, List.of(source("removed")));

    scenario
        .publish(new TextRemoved(removed, CELEX, Language.ENG))
        .andWaitAtMost(MINUTE)
        .andWaitForStateChange(() -> images.sourceUris(removed), Map::isEmpty)
        .andVerify(uris -> assertThat(uris).isEmpty());
  }

  private Held held(byte[] bytes) {
    var download = new Held(bytes);
    downloads.add(download);
    return download;
  }

  private static Source source(String name) {
    return new Source(FILE, URI.create("http://cellar/item/" + name), "image/tiff", null);
  }

  private static byte[] counted(AtomicInteger active, AtomicInteger peak, Held held)
      throws InterruptedException {
    peak.accumulateAndGet(active.incrementAndGet(), Math::max);
    try {
      return held.fetch();
    } finally {
      active.decrementAndGet();
    }
  }

  private static byte[] noisyTiff(int seed) {
    var img = new BufferedImage(128, 128, BufferedImage.TYPE_INT_RGB);
    for (int y = 0; y < 128; y++) {
      for (int x = 0; x < 128; x++) {
        int rgb = (x * 73_856_093) ^ (y * 19_349_663) ^ (seed * 83_492_791);
        img.setRGB(x, y, rgb);
      }
    }
    var out = new ByteArrayOutputStream();
    try {
      assertThat(ImageIO.write(img, "TIFF", out)).isTrue();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return out.toByteArray();
  }

  private static String sha256(byte[] bytes) {
    return digest("SHA-256", bytes);
  }

  private static String sha1(byte[] bytes) {
    return digest("SHA-1", bytes);
  }

  private static String digest(String algorithm, byte[] bytes) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance(algorithm).digest(bytes));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }

  /** A download from Cellar that does not end until the test releases it. */
  private static final class Held {
    private final byte[] bytes;
    private final CountDownLatch entered = new CountDownLatch(1);
    private final CountDownLatch released = new CountDownLatch(1);
    private final AtomicInteger count = new AtomicInteger();

    Held(byte[] bytes) {
      this.bytes = bytes.clone();
    }

    byte[] fetch() throws InterruptedException {
      count.incrementAndGet();
      entered.countDown();
      assertThat(released.await(1, TimeUnit.MINUTES)).isTrue();
      return bytes.clone();
    }

    void entered() throws InterruptedException {
      assertThat(entered.await(1, TimeUnit.MINUTES)).isTrue();
    }

    void release() {
      released.countDown();
    }

    int count() {
      return count.get();
    }
  }

  /** A request for a rendition on a thread of its own. */
  private record Request(Thread thread, FutureTask<Rendition> task) {
    static Request start(Callable<Rendition> call) {
      var task = new FutureTask<>(call);
      return new Request(Thread.ofPlatform().start(task), task);
    }

    /** Waits until the request waits with a time limit: for an image in flight or for a permit. */
    void waits() {
      await()
          .atMost(Duration.ofSeconds(10))
          .until(() -> thread.getState() == Thread.State.TIMED_WAITING);
    }

    Rendition answer() throws InterruptedException, ExecutionException, TimeoutException {
      return task.get(1, TimeUnit.MINUTES);
    }
  }
}
