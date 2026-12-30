// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.image.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.groknull.kludgeworks.eu.legislation.viewer.image.ImageGoneException;
import dev.groknull.kludgeworks.eu.legislation.viewer.image.Images.Variant;
import dev.matrixlab.webp4j.WebPCodec;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.metadata.IIOMetadataNode;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Tests TIFF decoding, sRGB conversion, pixel-limit enforcement, and lossless WebP encoding. */
class TiffWebpRendererTest {
  private final TiffWebpRenderer renderer = new TiffWebpRenderer();

  @Test
  void rendersGrayscaleAndRgbTiffsAsLosslessWebp() throws IOException {
    var rgb = rgbWithARectangle();

    var rendered = renderer.render(tiffBytes(rgb), Variant.PREVIEW);

    assertThat(rendered.width()).isEqualTo(120);
    assertThat(rendered.height()).isEqualTo(80);
    var decoded = WebPCodec.decodeImage(rendered.webp());
    assertThat(decoded.getWidth()).isEqualTo(120);
    assertThat(decoded.getHeight()).isEqualTo(80);

    var gray = new BufferedImage(60, 40, BufferedImage.TYPE_BYTE_GRAY);
    var grayRendered = renderer.render(tiffBytes(gray), Variant.ORIGINAL);
    assertThat(grayRendered.width()).isEqualTo(60);
    assertThat(grayRendered.height()).isEqualTo(40);
  }

  /**
   * Each row is a TIFF, with its resolution in dots per inch if it has one, a variant and the size
   * of that variant.
   */
  @ParameterizedTest
  @CsvSource({
    "RGB,    2400, 1200,    ,    , PREVIEW,  1600,  800",
    "RGB,    2400, 1200,    ,    , ORIGINAL, 2400, 1200",
    "RGB,     557,  568, 400, 400, PREVIEW,   167,  170",
    "RGB,     557,  568, 400, 400, ORIGINAL,  557,  568",
    "BINARY,  868,  150, 400, 400, PREVIEW,   260,   45",
    "BINARY, 6000, 1500, 400, 400, PREVIEW,  1600,  400",
    "RGB,     120,   80,  96,  96, PREVIEW,   120,   80",
    "BINARY,  400,  200, 400, 200, PREVIEW,   120,  120"
  })
  void scalesEachVariantToItsSize(
      String type,
      int width,
      int height,
      @Nullable Double dpiX,
      @Nullable Double dpiY,
      Variant variant,
      int expectedWidth,
      int expectedHeight)
      throws IOException {
    var tiff = tiff(image(type, width, height), dpiX, dpiY);

    var rendered = renderer.render(tiff, variant);

    assertThat(rendered.width()).isEqualTo(expectedWidth);
    assertThat(rendered.height()).isEqualTo(expectedHeight);
  }

  @Test
  void rejectsTiffsExceedingPixelLimitFromHeaderMetadata() {
    var oversizedHeader = minimalTiffHeader(5000, 5000);

    assertThatThrownBy(() -> renderer.render(oversizedHeader, Variant.PREVIEW))
        .isInstanceOf(ImageGoneException.class)
        .hasMessageContaining("exceeds limit");
  }

  private static BufferedImage rgbWithARectangle() {
    var rgb = new BufferedImage(120, 80, BufferedImage.TYPE_INT_RGB);
    var graphics = rgb.createGraphics();
    try {
      graphics.setColor(Color.WHITE);
      graphics.fillRect(0, 0, 120, 80);
      graphics.setColor(new Color(12, 34, 56));
      graphics.fillRect(10, 10, 40, 20);
    } finally {
      graphics.dispose();
    }
    return rgb;
  }

  private static BufferedImage image(String type, int width, int height) {
    return new BufferedImage(
        width,
        height,
        "RGB".equals(type) ? BufferedImage.TYPE_INT_RGB : BufferedImage.TYPE_BYTE_BINARY);
  }

  private static byte[] tiff(BufferedImage image, @Nullable Double dpiX, @Nullable Double dpiY)
      throws IOException {
    return dpiX == null || dpiY == null ? tiffBytes(image) : tiffBytesWithDpi(image, dpiX, dpiY);
  }

  private static byte[] tiffBytes(BufferedImage image) throws IOException {
    var out = new ByteArrayOutputStream();
    assertThat(ImageIO.write(image, "TIFF", out)).isTrue();
    return out.toByteArray();
  }

  private static byte[] tiffBytesWithDpi(BufferedImage image, double dpiX, double dpiY)
      throws IOException {
    var writer = ImageIO.getImageWritersByFormatName("TIFF").next();
    var out = new ByteArrayOutputStream();
    try (var imageOut = ImageIO.createImageOutputStream(out)) {
      writer.setOutput(imageOut);
      var param = writer.getDefaultWriteParam();
      var metadata =
          writer.getDefaultImageMetadata(
              ImageTypeSpecifier.createFromBufferedImageType(image.getType()), param);
      var root = new IIOMetadataNode("javax_imageio_1.0");
      var dimension = new IIOMetadataNode("Dimension");
      var hps = new IIOMetadataNode("HorizontalPixelSize");
      hps.setAttribute("value", Double.toString(25.4 / dpiX));
      var vps = new IIOMetadataNode("VerticalPixelSize");
      vps.setAttribute("value", Double.toString(25.4 / dpiY));
      dimension.appendChild(hps);
      dimension.appendChild(vps);
      root.appendChild(dimension);
      metadata.mergeTree("javax_imageio_1.0", root);
      writer.write(new IIOImage(image, null, metadata));
    } finally {
      writer.dispose();
    }
    return out.toByteArray();
  }

  private static byte[] minimalTiffHeader(int width, int height) {
    // Minimal little-endian TIFF header + 2-entry IFD (ImageWidth=256, ImageLength=257).
    var buf = ByteBuffer.allocate(8 + 2 + 2 * 12 + 4).order(ByteOrder.LITTLE_ENDIAN);
    buf.put((byte) 'I').put((byte) 'I').putShort((short) 42).putInt(8);
    buf.putShort((short) 2);
    buf.putShort((short) 256).putShort((short) 4).putInt(1).putInt(width);
    buf.putShort((short) 257).putShort((short) 4).putInt(1).putInt(height);
    buf.putInt(0);
    return buf.array();
  }
}
