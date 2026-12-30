package com.sareestore.media.domain;

import com.sareestore.common.error.InvalidFieldException;
import java.io.IOException;
import java.nio.BufferUnderflowException;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.springframework.stereotype.Component;

/**
 * Proves that an uploaded file is a photo we want to publish (SPEC §7.3, Images). It looks only at
 * the contents, never at what the browser said they are.
 */
@Component
class PhotoInspector {

  static final long MAX_PIXELS = 40_000_000;

  /** Keeps one pixel in this many, each way. All are decoded, but the result needs less memory. */
  private static final int KEEP_ONE_IN = 8;

  private static final int FIRST = 0;

  private final Semaphore turns;

  PhotoInspector(UploadProperties properties) {
    this.turns = new Semaphore(properties.maxConcurrentChecks(), true);
  }

  /**
   * Checks a file, waiting for a turn if many are being checked.
   *
   * @throws InvalidFieldException saying what is wrong with it
   */
  CheckedPhoto inspect(byte[] file) {
    ImageFormat format =
        ImageFormat.of(file).orElseThrow(() -> rejected("must be a JPEG, PNG or WebP photo"));
    turns.acquireUninterruptibly();
    try {
      return inspect(file, format);
    } catch (IOException
        | IllegalArgumentException
        | IllegalStateException
        | IndexOutOfBoundsException
        | BufferUnderflowException
        | NegativeArraySizeException damaged) {
      // What the decoders throw at files that are broken, by accident or on purpose.
      InvalidFieldException rejection = unreadable();
      rejection.initCause(damaged);
      throw rejection;
    } finally {
      turns.release();
    }
  }

  private static CheckedPhoto inspect(byte[] file, ImageFormat format) throws IOException {
    if (format == ImageFormat.JPEG && JpegSegments.areTooMany(file)) {
      throw rejected("contains too much hidden data");
    }
    ImageReader reader = format.newReader();
    try (ImageInputStream input = format.open(file)) {
      reader.setInput(input, false, true);
      int width = reader.getWidth(FIRST);
      int height = reader.getHeight(FIRST);
      if ((long) width * height > MAX_PIXELS) {
        throw rejected("must have at most 40 megapixels");
      }
      PhotoMetadata metadata = PhotoMetadata.read(file, format);
      if (metadata.hasLocation()) {
        throw rejected("contains the place where it was taken. Remove the location first");
      }
      if (format == ImageFormat.WEBP) {
        requireOnePictureOf(width, height, reader, file);
      }
      decode(reader, format);
      return metadata.isTurnedSideways()
          ? new CheckedPhoto(format, height, width)
          : new CheckedPhoto(format, width, height);
    } finally {
      reader.dispose();
    }
  }

  private static void requireOnePictureOf(int width, int height, ImageReader reader, byte[] webp)
      throws IOException {
    if (reader.getNumImages(true) > 1) {
      throw rejected("must not be animated");
    }
    if (!WebpChunks.read(webp).hasPictureOf(width, height)) {
      throw unreadable();
    }
  }

  /** Decoders fill the missing part of a cut-off file with grey and only warn about it. */
  private static void decode(ImageReader reader, ImageFormat format) throws IOException {
    AtomicBoolean warned = new AtomicBoolean();
    reader.addIIOReadWarningListener((source, warning) -> warned.set(true));
    if (format == ImageFormat.JPEG) {
      reader.addIIOReadUpdateListener(new JpegScanLimit());
    }
    ImageReadParam sample = reader.getDefaultReadParam();
    sample.setSourceSubsampling(KEEP_ONE_IN, KEEP_ONE_IN, 0, 0);
    try {
      reader.read(FIRST, sample);
    } catch (NullPointerException damaged) {
      // The WebP decoder runs into one on some damaged files.
      throw new IOException("The picture cannot be decoded", damaged);
    }
    if (warned.get()) {
      throw unreadable();
    }
  }

  private static InvalidFieldException unreadable() {
    return rejected("is damaged or cannot be read");
  }

  static InvalidFieldException rejected(String reason) {
    return new InvalidFieldException(PendingUploadKey.FIELD, reason);
  }
}
