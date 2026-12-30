package com.sareestore.media.domain;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/**
 * Whether a photo says where it was taken, and whether it is stored on its side. Cameras write both
 * into EXIF data; editors may also write the location into XMP, which is plain text.
 *
 * <p>We read these ourselves because metadata libraries read everything else too, and some files
 * make them run for hours or fill the memory.
 */
record PhotoMetadata(boolean hasLocation, boolean isTurnedSideways) {

  /** Names of XMP properties about a place, such as {@code exif:GPSDestLatitude}. */
  private static final Pattern LOCATION_NAME =
      Pattern.compile(
          "gps\\w{0,12}?(latitude|longt?itude|position|coordinates)", Pattern.CASE_INSENSITIVE);

  private static final int JPEG_FIRST_SEGMENT = 2;
  private static final int JPEG_MARKER = 0xFF;
  private static final int JPEG_START_OF_PICTURE = 0xDA;

  /** Comes before EXIF data in a JPEG. */
  private static final String JPEG_EXIF_NAME = "Exif\0\0";

  /** More than any phone adds, and few enough to be quick. */
  private static final int MAX_JPEG_EXIF_BLOCKS = 100;

  static PhotoMetadata read(byte[] file, ImageFormat format) throws IOException {
    String text = new String(file, StandardCharsets.ISO_8859_1);
    PhotoMetadata found =
        switch (format) {
          case JPEG -> ofJpeg(file, text);
          case PNG -> {
            PngMetadata png = PngMetadata.read(file);
            yield of(png.exif()).orLocationIn(png.unpackedText());
          }
          case WEBP -> of(WebpChunks.read(file).exif());
        };
    return found.orLocationIn(text);
  }

  private static PhotoMetadata of(ExifData exif) {
    return new PhotoMetadata(exif.hasLocation(), exif.isTurnedSideways());
  }

  private PhotoMetadata orLocationIn(String text) {
    return new PhotoMetadata(hasLocation || LOCATION_NAME.matcher(text).find(), isTurnedSideways);
  }

  /**
   * Looks for a location in the whole file, because phones add extra pictures after the first one.
   * Only the first picture's own EXIF data says how it is turned.
   */
  private static PhotoMetadata ofJpeg(byte[] jpeg, String text) throws IOException {
    int pictureStart = pictureStartOf(jpeg);
    boolean hasLocation = false;
    boolean isTurnedSideways = false;
    int blocks = 0;
    int name = text.indexOf(JPEG_EXIF_NAME);
    while (name != -1) {
      ExifData exif = ExifData.at(name + JPEG_EXIF_NAME.length(), jpeg);
      hasLocation |= exif.hasLocation();
      if (blocks == 0 && name < pictureStart) {
        isTurnedSideways = exif.isTurnedSideways();
      }
      blocks++;
      if (blocks > MAX_JPEG_EXIF_BLOCKS) {
        throw new IOException("The JPEG has too many sets of EXIF data");
      }
      name = text.indexOf(JPEG_EXIF_NAME, name + 1);
    }
    return new PhotoMetadata(hasLocation, isTurnedSideways);
  }

  private static int pictureStartOf(byte[] jpeg) throws IOException {
    int position = JPEG_FIRST_SEGMENT;
    while (Byte.toUnsignedInt(jpeg[position]) == JPEG_MARKER) {
      int type = Byte.toUnsignedInt(jpeg[position + 1]);
      if (type == JPEG_START_OF_PICTURE) {
        return position;
      }
      if (type == JPEG_MARKER) {
        // Markers may be padded.
        position++;
      } else {
        int lengthPosition = position + 2;
        position =
            lengthPosition
                + (Byte.toUnsignedInt(jpeg[lengthPosition]) << Byte.SIZE)
                + Byte.toUnsignedInt(jpeg[lengthPosition + 1]);
      }
    }
    throw new IOException("The JPEG has no picture");
  }
}
