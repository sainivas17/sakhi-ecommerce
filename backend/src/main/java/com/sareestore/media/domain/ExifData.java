package com.sareestore.media.domain;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * The two facts we need from the EXIF data of a photo. It is a list of numbered entries, one of
 * which points to a second list about the location. Nothing else is followed and both lists have a
 * limit, so a file cannot make this slow or use much memory.
 */
record ExifData(boolean isTurnedSideways, boolean hasLocation) {

  /** Stands for no EXIF data at all. */
  static final ExifData NONE = new ExifData(false, false);

  /** Far more than cameras write. */
  private static final int MAX_ENTRIES = 1000;

  private static final short LITTLE_ENDIAN = 0x4949;
  private static final short BIG_ENDIAN = 0x4D4D;
  private static final short MAGIC_NUMBER = 42;

  private static final int ENTRY_LENGTH = 12;
  private static final int VALUE_POSITION = 8;

  private static final int ORIENTATION_TAG = 0x0112;
  private static final int LOCATION_TAG = 0x8825;

  /** The only location entry that says nothing about a place. */
  private static final int LOCATION_VERSION_TAG = 0;

  /** Orientations 5 to 8 turn the photo by a quarter. */
  private static final int FIRST_QUARTER_TURN = 5;

  private static final int LAST_QUARTER_TURN = 8;

  /**
   * Reads EXIF data that starts at a position of a file.
   *
   * @throws IOException if it is not EXIF data
   * @throws IndexOutOfBoundsException if it is cut off
   */
  static ExifData at(int position, byte[] file) throws IOException {
    ByteBuffer exif = ByteBuffer.wrap(file, position, file.length - position).slice();
    exif.order(orderOf(exif.getShort(0)));
    if (exif.getShort(Short.BYTES) != MAGIC_NUMBER) {
      throw new IOException("Not EXIF data");
    }
    int list = exif.getInt(Integer.BYTES);
    int length = lengthOf(list, exif);
    boolean isTurnedSideways = false;
    boolean hasLocationList = false;
    boolean hasLocation = false;
    for (int number = 0; number < length; number++) {
      int entry = entry(list, number);
      int tag = Short.toUnsignedInt(exif.getShort(entry));
      if (tag == ORIENTATION_TAG) {
        int orientation = exif.getShort(entry + VALUE_POSITION);
        isTurnedSideways = orientation >= FIRST_QUARTER_TURN && orientation <= LAST_QUARTER_TURN;
      } else if (tag == LOCATION_TAG) {
        if (hasLocationList) {
          throw new IOException("The EXIF data has two lists about the location");
        }
        hasLocationList = true;
        hasLocation = namesAPlace(exif.getInt(entry + VALUE_POSITION), exif);
      }
    }
    return new ExifData(isTurnedSideways, hasLocation);
  }

  private static boolean namesAPlace(int list, ByteBuffer exif) throws IOException {
    int length = lengthOf(list, exif);
    for (int number = 0; number < length; number++) {
      if (exif.getShort(entry(list, number)) != LOCATION_VERSION_TAG) {
        return true;
      }
    }
    return false;
  }

  private static int lengthOf(int list, ByteBuffer exif) throws IOException {
    int length = Short.toUnsignedInt(exif.getShort(list));
    if (length > MAX_ENTRIES) {
      throw new IOException("The EXIF data has too many entries");
    }
    return length;
  }

  private static int entry(int list, int number) {
    return list + Short.BYTES + number * ENTRY_LENGTH;
  }

  private static ByteOrder orderOf(short mark) throws IOException {
    return switch (mark) {
      case LITTLE_ENDIAN -> ByteOrder.LITTLE_ENDIAN;
      case BIG_ENDIAN -> ByteOrder.BIG_ENDIAN;
      default -> throw new IOException("Not EXIF data");
    };
  }
}
