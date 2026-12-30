package com.sareestore.support;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Objects;
import java.util.zip.CRC32;
import java.util.zip.DeflaterOutputStream;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;

/** Photo files, good and bad, for upload tests. */
public final class SamplePhotos {

  public static final int WEBP_WIDTH = 64;
  public static final int WEBP_HEIGHT = 48;

  private static final short SHORT_TYPE = 3;
  private static final short LONG_TYPE = 4;
  private static final short RATIONAL_TYPE = 5;
  private static final short ORIENTATION_TAG = 0x0112;
  private static final short GPS_TAG = (short) 0x8825;
  private static final short LATITUDE_TAG = 2;

  /** After the signature and the IHDR chunk. */
  private static final int PNG_HEADER_END = 33;

  private SamplePhotos() {}

  public static byte[] jpeg(int width, int height) {
    return encoded("jpeg", width, height);
  }

  public static byte[] png(int width, int height) {
    return encoded("png", width, height);
  }

  /** A file in {@code photos}. They are 64 by 48, except {@code one-colour.webp}: 50 by 50. */
  public static byte[] webp(String name) {
    try (InputStream file = SamplePhotos.class.getResourceAsStream("/photos/" + name)) {
      return Objects.requireNonNull(file).readAllBytes();
    } catch (IOException exception) {
      throw new UncheckedIOException(exception);
    }
  }

  /** A JPEG with an EXIF orientation, 1 to 8. */
  public static byte[] jpegTurned(int width, int height, int orientation) {
    return withSegment(jpeg(width, height), "Exif\0\0", exifTurned(orientation));
  }

  /** A progressive JPEG, 40 by 30, whose last scan is there this many more times. */
  public static byte[] progressiveJpeg(int extraScans) {
    return progressiveJpeg(extraScans, new byte[0], new byte[0]);
  }

  /** Like {@link #progressiveJpeg(int)}, with the extra scans where only the decoder finds them. */
  public static byte[] progressiveJpegHiding(int extraScans) {
    byte[] restartInterval = {(byte) 0xFF, (byte) 0xDD, 0, 4, 0, 1};
    byte[] reservedMarker = {(byte) 0xFF, 2, 0x7F, (byte) 0xFF};
    return progressiveJpeg(extraScans, restartInterval, reservedMarker);
  }

  private static byte[] progressiveJpeg(
      int extraScans, byte[] beforeScans, byte[] beforeExtraScans) {
    BufferedImage image = picture(40, 30);
    ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
    ByteArrayOutputStream written = new ByteArrayOutputStream();
    try (ImageOutputStream output = ImageIO.createImageOutputStream(written)) {
      ImageWriteParam progressive = writer.getDefaultWriteParam();
      progressive.setProgressiveMode(ImageWriteParam.MODE_DEFAULT);
      writer.setOutput(output);
      writer.write(null, new IIOImage(image, null, null), progressive);
    } catch (IOException exception) {
      throw new UncheckedIOException(exception);
    } finally {
      writer.dispose();
    }
    byte[] jpeg = written.toByteArray();
    int end = jpeg.length - 2;
    int firstScan = 0;
    while (!isScan(jpeg, firstScan)) {
      firstScan++;
    }
    int lastScan = end;
    while (!isScan(jpeg, lastScan)) {
      lastScan--;
    }
    ByteArrayOutputStream file = new ByteArrayOutputStream();
    file.write(jpeg, 0, firstScan);
    file.writeBytes(beforeScans);
    file.write(jpeg, firstScan, end - firstScan);
    file.writeBytes(beforeExtraScans);
    for (int scan = 0; scan < extraScans; scan++) {
      file.write(jpeg, lastScan, end - lastScan);
    }
    file.write(jpeg, end, 2);
    return file.toByteArray();
  }

  /** A PNG with two sets of EXIF data. */
  public static byte[] pngWithExif(byte[] first, byte[] second) {
    byte[] one = pngWithChunk("eXIf", second);
    int chunkEnd = PNG_HEADER_END + 12 + second.length;
    byte[] other = Arrays.copyOf(pngWithExif(first), PNG_HEADER_END + 12 + first.length);
    ByteArrayOutputStream file = new ByteArrayOutputStream();
    file.writeBytes(other);
    file.write(one, PNG_HEADER_END, chunkEnd - PNG_HEADER_END);
    file.write(one, chunkEnd, one.length - chunkEnd);
    return file.toByteArray();
  }

  /** A WebP with two sets of EXIF data. */
  public static byte[] webpWithExif(byte[] first, byte[] second) {
    byte[] webp = webpWithExif(first);
    byte[] file = Arrays.copyOf(webp, webp.length + 8 + second.length);
    ByteBuffer target = ByteBuffer.wrap(file).order(ByteOrder.LITTLE_ENDIAN);
    target.putInt(4, file.length - 8);
    target.position(webp.length).put(ascii("EXIF")).putInt(second.length).put(second);
    return file;
  }

  /** EXIF data with this many entries, each pointing to the same empty list of locations. */
  public static byte[] exifWithLocationLists(int entries) {
    byte[] exif = new byte[10 + entries * 12 + 2];
    ByteBuffer tiff = tiffWithOneEntry(exif);
    tiff.putShort(8, (short) entries);
    for (int entry = 0; entry < entries; entry++) {
      tiff.putShort(GPS_TAG).putShort(LONG_TYPE).putInt(1).putInt(exif.length - 2);
    }
    return exif;
  }

  /** A 40 by 30 JPEG with this many empty segments of a type, such as 0xE1 for APP1. */
  public static byte[] jpegWithEmptySegments(int type, int segments) {
    byte[] jpeg = jpeg(40, 30);
    ByteArrayOutputStream file = new ByteArrayOutputStream();
    file.write(jpeg, 0, 2);
    for (int segment = 0; segment < segments; segment++) {
      file.writeBytes(new byte[] {(byte) 0xFF, (byte) type, 0, 2});
    }
    file.write(jpeg, 2, jpeg.length - 2);
    return file.toByteArray();
  }

  /** A 40 by 30 PNG with EXIF data. */
  public static byte[] pngWithExif(byte[] exif) {
    return pngWithChunk("eXIf", exif);
  }

  /** The 64 by 48 lossy WebP with EXIF data. */
  public static byte[] webpWithExif(byte[] exif) {
    return extendedWebp("lossy.webp", WEBP_WIDTH, WEBP_HEIGHT, exif);
  }

  /** A WebP whose outer header claims another size than its picture has. */
  public static byte[] webpClaiming(String name, int width, int height) {
    return extendedWebp(name, width, height, new byte[0]);
  }

  /** A small PNG with a compressed chunk that unpacks to this many zeros. */
  public static byte[] pngUnpackingTo(String chunkType, int bytes) {
    ByteArrayOutputStream contents = new ByteArrayOutputStream();
    // The name, and for iTXt also its flags and two empty texts, before the compressed part.
    byte[] start =
        "iTXt".equals(chunkType) ? new byte[] {'a', 0, 1, 0, 0, 0} : new byte[] {'a', 0, 0};
    contents.writeBytes(start);
    try (DeflaterOutputStream compressed = new DeflaterOutputStream(contents)) {
      byte[] zeros = new byte[1_000_000];
      for (int left = bytes; left > 0; left -= zeros.length) {
        compressed.write(zeros, 0, Math.min(left, zeros.length));
      }
    } catch (IOException exception) {
      throw new UncheckedIOException(exception);
    }
    return pngWithChunk(chunkType, contents.toByteArray());
  }

  /** EXIF data with an orientation, 1 to 8. */
  public static byte[] exifTurned(int orientation) {
    byte[] exif = new byte[26];
    ByteBuffer tiff = tiffWithOneEntry(exif);
    tiff.putShort(ORIENTATION_TAG).putShort(SHORT_TYPE).putInt(1);
    tiff.putShort((short) orientation).putShort((short) 0);
    tiff.putInt(0);
    return exif;
  }

  /** A JPEG whose EXIF data has a latitude. */
  public static byte[] jpegWithGps() {
    return withSegment(jpeg(40, 30), "Exif\0\0", exifWithGps());
  }

  /** EXIF data with a latitude. */
  public static byte[] exifWithGps() {
    byte[] exif = new byte[68];
    ByteBuffer tiff = tiffWithOneEntry(exif);
    tiff.putShort(GPS_TAG).putShort(LONG_TYPE).putInt(1).putInt(26);
    tiff.putInt(0);
    tiff.putShort((short) 1);
    tiff.putShort(LATITUDE_TAG).putShort(RATIONAL_TYPE).putInt(3).putInt(44);
    tiff.putInt(0);
    tiff.putInt(17).putInt(1).putInt(23).putInt(1).putInt(6).putInt(1);
    return exif;
  }

  /** A JPEG whose XMP data has a latitude. */
  public static byte[] jpegWithXmpGps() {
    String xmp =
        """
        <x:xmpmeta xmlns:x="adobe:ns:meta/">
          <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
            <rdf:Description rdf:about="" xmlns:exif="http://ns.adobe.com/exif/1.0/"
              exif:GPSLatitude="17,23.1N"/>
          </rdf:RDF>
        </x:xmpmeta>
        """;
    return withSegment(
        jpeg(40, 30), "http://ns.adobe.com/xap/1.0/\0", xmp.getBytes(StandardCharsets.UTF_8));
  }

  /** A JPEG whose XMP data has this many elements inside each other. */
  public static byte[] jpegWithNestedXmp(int depth) {
    String xmp =
        """
        <x:xmpmeta xmlns:x="adobe:ns:meta/">
          <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
            <rdf:Description rdf:about="" xmlns:a="http://example.com/a/">%s%s</rdf:Description>
          </rdf:RDF>
        </x:xmpmeta>
        """
            .formatted("<a:b rdf:parseType=\"Resource\">".repeat(depth), "</a:b>".repeat(depth));
    return withSegment(
        jpeg(40, 30), "http://ns.adobe.com/xap/1.0/\0", xmp.getBytes(StandardCharsets.UTF_8));
  }

  /** A JPEG followed by a second one with a location, as some phones store extra pictures. */
  public static byte[] jpegFollowedByOneWithGps() {
    ByteArrayOutputStream file = new ByteArrayOutputStream();
    file.writeBytes(jpeg(40, 30));
    file.writeBytes(jpegWithGps());
    return file.toByteArray();
  }

  /**
   * A PNG with text in a {@code tEXt}, {@code zTXt} or {@code iTXt} chunk. Only {@code zTXt} is
   * compressed.
   */
  public static byte[] pngWithText(String chunkType, String name, String text) {
    ByteArrayOutputStream contents = new ByteArrayOutputStream();
    contents.writeBytes(ascii(name));
    contents.write(0);
    if ("iTXt".equals(chunkType)) {
      contents.writeBytes(new byte[4]);
    }
    if ("zTXt".equals(chunkType)) {
      contents.write(0);
      try (DeflaterOutputStream compressed = new DeflaterOutputStream(contents)) {
        compressed.write(ascii(text));
      } catch (IOException exception) {
        throw new UncheckedIOException(exception);
      }
    } else {
      contents.writeBytes(ascii(text));
    }
    return pngWithChunk(chunkType, contents.toByteArray());
  }

  /** The start of a PNG that says how large it is, without any pixels. */
  public static byte[] pngClaiming(int width, int height) {
    byte[] header =
        ByteBuffer.allocate(17)
            .put("IHDR".getBytes(StandardCharsets.US_ASCII))
            .putInt(width)
            .putInt(height)
            .put(new byte[] {8, 2, 0, 0, 0})
            .array();
    CRC32 checksum = new CRC32();
    checksum.update(header);
    return ByteBuffer.allocate(33)
        .put(new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'})
        .putInt(13)
        .put(header)
        .putInt((int) checksum.getValue())
        .array();
  }

  public static byte[] firstHalfOf(byte[] file) {
    return Arrays.copyOf(file, file.length / 2);
  }

  /** Adds a chunk right after the header of a 40 by 30 PNG. */
  private static byte[] pngWithChunk(String type, byte[] contents) {
    byte[] png = png(40, 30);
    byte[] chunk =
        ByteBuffer.allocate(4 + contents.length)
            .put(type.getBytes(StandardCharsets.US_ASCII))
            .put(contents)
            .array();
    CRC32 checksum = new CRC32();
    checksum.update(chunk);
    return ByteBuffer.allocate(png.length + chunk.length + 8)
        .put(png, 0, PNG_HEADER_END)
        .putInt(contents.length)
        .put(chunk)
        .putInt((int) checksum.getValue())
        .put(png, PNG_HEADER_END, png.length - PNG_HEADER_END)
        .array();
  }

  /** Wraps a simple WebP in the extended format, which has a size of its own and may hold EXIF. */
  private static byte[] extendedWebp(String name, int width, int height, byte[] exif) {
    byte[] picture = webp(name);
    int pictureStart = 12;
    int exifSize = exif.length == 0 ? 0 : 8 + exif.length;
    byte[] file = new byte[picture.length + 18 + exifSize];
    ByteBuffer webp = ByteBuffer.wrap(file).order(ByteOrder.LITTLE_ENDIAN);
    webp.put(ascii("RIFF")).putInt(file.length - 8).put(ascii("WEBP"));
    webp.put(ascii("VP8X")).putInt(10).putInt(exif.length == 0 ? 0 : 8);
    putThreeBytes(webp, width - 1);
    putThreeBytes(webp, height - 1);
    webp.put(picture, pictureStart, picture.length - pictureStart);
    if (exif.length > 0) {
      webp.put(ascii("EXIF")).putInt(exif.length).put(exif);
    }
    return file;
  }

  private static void putThreeBytes(ByteBuffer target, int value) {
    target.put((byte) value).put((byte) (value >> 8)).put((byte) (value >> 16));
  }

  private static byte[] ascii(String text) {
    return text.getBytes(StandardCharsets.US_ASCII);
  }

  private static byte[] encoded(String format, int width, int height) {
    ByteArrayOutputStream file = new ByteArrayOutputStream();
    try {
      ImageIO.write(picture(width, height), format, file);
    } catch (IOException exception) {
      throw new UncheckedIOException(exception);
    }
    return file.toByteArray();
  }

  private static boolean isScan(byte[] jpeg, int position) {
    return jpeg[position] == (byte) 0xFF && jpeg[position + 1] == (byte) 0xDA;
  }

  private static BufferedImage picture(int width, int height) {
    BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
    for (int x = 0; x < width; x++) {
      for (int y = 0; y < height; y++) {
        image.setRGB(x, y, x * 7919 + y * 104_729);
      }
    }
    return image;
  }

  private static ByteBuffer tiffWithOneEntry(byte[] exif) {
    return ByteBuffer.wrap(exif)
        .put(new byte[] {'M', 'M'})
        .putShort((short) 42)
        .putInt(8)
        .putShort((short) 1);
  }

  /** Adds an APP1 segment, where EXIF and XMP live, right after the start of a JPEG. */
  private static byte[] withSegment(byte[] jpeg, String name, byte[] contents) {
    byte[] label = name.getBytes(StandardCharsets.US_ASCII);
    int length = 2 + label.length + contents.length;
    return ByteBuffer.allocate(jpeg.length + 2 + length)
        .put(jpeg, 0, 2)
        .put(new byte[] {(byte) 0xFF, (byte) 0xE1})
        .putShort((short) length)
        .put(label)
        .put(contents)
        .put(jpeg, 2, jpeg.length - 2)
        .array();
  }
}
