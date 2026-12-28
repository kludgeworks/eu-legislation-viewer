// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.image.infra;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.image.Images.Source;
import dev.groknull.kludgeworks.eu.legislation.viewer.image.Images.Variant;
import dev.groknull.kludgeworks.eu.legislation.viewer.image.application.ImageStore;
import dev.groknull.kludgeworks.eu.legislation.viewer.image.model.ImageSource;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.Kind;
import java.net.URI;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Tests the Postgres store of image sources and renditions, and its eviction at the limit. */
@Kind.AdapterIT
class ImageStoreAdapterIT {
  private static final String RECIPE = "test";
  private static final String FILE = "fig_1.tif";
  private static final URI MANIFESTATION = URI.create("http://cellar/manifest");
  private static final byte[] FIRST = {1};
  private static final byte[] SECOND = {2};
  private static final byte[] THIRD = {3};

  @Autowired ImageStore store;
  @Autowired JdbcClient jdbc;

  // The limit of the cache counts every rendition in the table.
  @BeforeEach
  void emptyTheCache() {
    jdbc.sql("delete from image_rendition").update();
  }

  @Test
  void evictsTheOldestRenditionAtTheLimit() {
    store(FIRST, 7000);
    store(SECOND, 7000);
    store(THIRD, 7000);

    assertThat(store.findRendition(FIRST, Variant.PREVIEW, RECIPE)).isEmpty();
    assertThat(store.findRendition(SECOND, Variant.PREVIEW, RECIPE)).isPresent();
    assertThat(store.findRendition(THIRD, Variant.PREVIEW, RECIPE)).isPresent();
    assertThat(jdbc.sql("select count(*) from image_rendition").query(Integer.class).single())
        .isEqualTo(2);
  }

  @Test
  void keepsTheDigestOfASourcePinnedAfterItsRenditionIsEvicted() {
    var text = new TextId(900_101);
    store.replaceSources(text, MANIFESTATION, List.of(source()));
    store.recordSourceDigest(text, FILE, FIRST);
    store(FIRST, 4096);

    store(SECOND, 4096);

    assertThat(store.findRendition(FIRST, Variant.PREVIEW, RECIPE)).isEmpty();
    assertThat(store.findSourceDigest(text, FILE))
        .hasValueSatisfying(digest -> assertThat(digest).isEqualTo(FIRST));
  }

  @Test
  void storesTheReasonThatASourceIsGone() {
    var text = new TextId(900_102);
    store.replaceSources(text, MANIFESTATION, List.of(source()));

    store.markGone(text, FILE, "Source bytes changed for " + FILE);

    var goneReason =
        jdbc.sql("select gone_reason from image_source where text_id = ? and file_name = ?")
            .param(text.value())
            .param(FILE)
            .query(String.class)
            .single();
    assertThat(goneReason).contains("Source bytes changed");
    assertThat(store.findSource(text, FILE).map(ImageSource::goneReason)).hasValue(goneReason);
  }

  /** Stores a rendition of 3000 bytes with the limit of the cache at {@code maxBytes}. */
  private void store(byte[] sha256, long maxBytes) {
    store.storeRendition(sha256, Variant.PREVIEW, RECIPE, 10, 10, new byte[3000], maxBytes, 1);
  }

  private static Source source() {
    return new Source(FILE, URI.create("http://cellar/item/1"), "image/tiff", null);
  }
}
