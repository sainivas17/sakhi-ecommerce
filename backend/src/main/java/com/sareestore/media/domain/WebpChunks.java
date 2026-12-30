package com.sareestore.media.domain;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * The parts of a WebP that is not animated.
 *
 * <p>The extended format repeats the size of the picture in an outer header, and the decoder
 * believes that one, so a file could claim to be smaller than it is. This is the size written in
 * the picture itself.
 */
record WebpChunks(int width, int height, ExifData exif) {

  /** "RIFF" and the size of what follows it. */
  private static final int OUTER_HEADER_LENGTH = 8;

  /** After the outer header and "WEBP". */
  private static final int FIRST_CHUNK = 12;

  /** Lossy: three bytes of flags and three of a start code come before the size. */
  private static final int LOSSY_SIZE_POSITION = 6;

  /** Lossless: one signature byte comes before the size. */
  private static final int LOSSLESS_SIZE_POSITION = 1;

  private static final int SIZE_BITS = 14;
  private static final int SIZE_MASK = (1 << SIZE_BITS) - 1;

  /** Some tools copy this from JPEG, where it comes before EXIF data. */
  private static final byte[] EXIF_NAME = "Exif\0\0".getBytes(StandardCharsets.US_ASCII);

  static WebpChunks read(byte[] webp) throws IOException {
    ByteBuffer file = ByteBuffer.wrap(webp).order(ByteOrder.LITTLE_ENDIAN);
    int length = file.getInt(Integer.BYTES);
    if (length < 0 || length > webp.length - OUTER_HEADER_LENGTH) {
      throw new IOException("The WebP is cut off");
    }
    file.limit(OUTER_HEADER_LENGTH + length).position(FIRST_CHUNK);
    int width = 0;
    int height = 0;
    boolean hasExif = false;
    ExifData exif = ExifData.NONE;
    while (file.remaining() >= Integer.BYTES * 2) {
      byte[] type = new byte[Integer.BYTES];
      file.get(type);
      int chunkLength = file.getInt();
      if (chunkLength < 0 || chunkLength > file.remaining()) {
        throw new IOException("A WebP chunk is longer than the file");
      }
      int start = file.position();
      switch (new String(type, StandardCharsets.US_ASCII)) {
        case "VP8 " -> {
          requireFirst(width);
          // The two bits above each size only ask for scaling.
          width = file.getShort(start + LOSSY_SIZE_POSITION) & SIZE_MASK;
          height = file.getShort(start + LOSSY_SIZE_POSITION + Short.BYTES) & SIZE_MASK;
        }
        case "VP8L" -> {
          requireFirst(width);
          int sizes = file.getInt(start + LOSSLESS_SIZE_POSITION);
          width = (sizes & SIZE_MASK) + 1;
          height = ((sizes >>> SIZE_BITS) & SIZE_MASK) + 1;
        }
        case "EXIF" -> {
          if (hasExif) {
            throw new IOException("The photo has EXIF data twice");
          }
          hasExif = true;
          exif = exifAt(start, webp);
        }
        default -> {
          // Nothing we need.
        }
      }
      // Chunks start at even positions.
      file.position(Math.min(start + chunkLength + chunkLength % 2, file.limit()));
    }
    return new WebpChunks(width, height, exif);
  }

  boolean hasPictureOf(int expectedWidth, int expectedHeight) {
    return width == expectedWidth && height == expectedHeight;
  }

  private static void requireFirst(int widthSoFar) throws IOException {
    if (widthSoFar != 0) {
      throw new IOException("The WebP has more than one picture");
    }
  }

  private static ExifData exifAt(int start, byte[] webp) throws IOException {
    int end = Math.min(start + EXIF_NAME.length, webp.length);
    boolean isNamed = Arrays.equals(webp, start, end, EXIF_NAME, 0, EXIF_NAME.length);
    return ExifData.at(isNamed ? end : start, webp);
  }
}
