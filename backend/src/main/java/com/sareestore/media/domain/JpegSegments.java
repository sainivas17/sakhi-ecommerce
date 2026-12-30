package com.sareestore.media.domain;

/**
 * The segments of a JPEG that hold metadata and colour profiles. The decoder goes through all it
 * has seen for each new one, so very many of them keep it busy for hours, already when it is only
 * asked for the size of the photo.
 */
final class JpegSegments {

  /** A colour profile has at most 255 parts, and photos have few other segments. */
  static final int MAX_SEGMENTS = 1000;

  private static final byte MARKER = (byte) 0xFF;
  private static final byte METADATA = (byte) 0xE1;
  private static final byte COLOUR_PROFILE = (byte) 0xE2;

  private JpegSegments() {}

  /**
   * Counts the byte pairs that start a segment, wherever they are. Some may be there by chance, but
   * no segment can be missed.
   */
  static boolean areTooMany(byte[] jpeg) {
    int segments = 0;
    for (int position = 1; position < jpeg.length; position++) {
      byte type = jpeg[position];
      if (jpeg[position - 1] == MARKER && (type == METADATA || type == COLOUR_PROFILE)) {
        segments++;
      }
    }
    return segments > MAX_SEGMENTS;
  }
}
