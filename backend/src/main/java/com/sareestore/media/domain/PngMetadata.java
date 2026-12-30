package com.sareestore.media.domain;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.zip.InflaterInputStream;

/**
 * What a PNG holds besides the picture. Its texts and colour profile can be compressed, and a small
 * file can unpack to gigabytes, so there is a limit for all of them together.
 *
 * @param unpackedText the texts that were compressed, so not readable in the file itself
 */
record PngMetadata(ExifData exif, String unpackedText) {

  /** Real photos stay far below it. */
  static final int MAX_UNPACKED_BYTES = 4 * 1024 * 1024;

  /** Some tools write EXIF or XMP data as text made of hexadecimal digits, under such a name. */
  private static final Pattern CAMERA_DATA_AS_TEXT =
      Pattern.compile("raw profile type (exif|app1|xmp)");

  private static final int SIGNATURE_LENGTH = 8;
  private static final int CHECKSUM_LENGTH = 4;

  static PngMetadata read(byte[] png) throws IOException {
    ByteBuffer file = ByteBuffer.wrap(png).position(SIGNATURE_LENGTH);
    boolean hasExif = false;
    ExifData exif = ExifData.NONE;
    StringBuilder unpackedText = new StringBuilder();
    int unpackedBytes = 0;
    while (file.remaining() >= Integer.BYTES * 2) {
      int length = file.getInt();
      String type = nextType(file);
      if (length < 0 || length > file.remaining()) {
        throw new IOException("A PNG chunk is longer than the file");
      }
      if ("eXIf".equals(type)) {
        if (hasExif) {
          throw new IOException("The photo has EXIF data twice");
        }
        hasExif = true;
        exif = ExifData.at(file.position(), png);
      }
      byte[] unpacked =
          unpack(
              type,
              new ByteArrayInputStream(png, file.position(), length),
              MAX_UNPACKED_BYTES + 1 - unpackedBytes);
      unpackedBytes += unpacked.length;
      if (unpackedBytes > MAX_UNPACKED_BYTES) {
        throw PhotoInspector.rejected("contains too much hidden data");
      }
      unpackedText.append(new String(unpacked, StandardCharsets.ISO_8859_1));
      int next = file.position() + length + CHECKSUM_LENGTH;
      file.position(Math.min(next, file.limit()));
    }
    return new PngMetadata(exif, unpackedText.toString());
  }

  private static String nextType(ByteBuffer file) {
    byte[] type = new byte[Integer.BYTES];
    file.get(type);
    return new String(type, StandardCharsets.US_ASCII);
  }

  /** Up to {@code maxBytes} of the compressed part of a chunk, or nothing if there is none. */
  private static byte[] unpack(String type, InputStream chunk, int maxBytes) throws IOException {
    boolean isCompressed =
        switch (type) {
          case "tEXt" -> {
            requireCheckableName(chunk);
            yield false;
          }
          case "zTXt", "iCCP" -> {
            requireCheckableName(chunk);
            skipMethod(chunk);
            yield true;
          }
          case "iTXt" -> {
            requireCheckableName(chunk);
            boolean flag = chunk.read() == 1;
            skipMethod(chunk);
            // Its language and translated name.
            readText(chunk);
            readText(chunk);
            yield flag;
          }
          default -> false;
        };
    if (!isCompressed) {
      return new byte[0];
    }
    try (InputStream contents = new InflaterInputStream(chunk)) {
      return contents.readNBytes(maxBytes);
    }
  }

  private static void requireCheckableName(InputStream chunk) throws IOException {
    String name = readText(chunk).toLowerCase(Locale.ROOT);
    if (CAMERA_DATA_AS_TEXT.matcher(name).lookingAt()) {
      throw PhotoInspector.rejected("contains camera data that cannot be checked. Remove it first");
    }
  }

  /** Text ends with a zero byte. */
  private static String readText(InputStream chunk) throws IOException {
    StringBuilder text = new StringBuilder();
    int next = chunk.read();
    while (next > 0) {
      text.append((char) next);
      next = chunk.read();
    }
    return text.toString();
  }

  /** The compression method, of which there is only one. */
  private static void skipMethod(InputStream chunk) throws IOException {
    chunk.skipNBytes(1);
  }
}
