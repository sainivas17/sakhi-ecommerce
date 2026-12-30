package com.sareestore.media.domain;

import com.twelvemonkeys.imageio.plugins.webp.WebPImageReaderSpi;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;

/** The kinds of photo that can be uploaded. */
public enum ImageFormat {
  JPEG(ImageFormat.JPEG_TYPE) {
    @Override
    boolean isStartOf(byte[] file) {
      return hasAt(file, 0, new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF});
    }

    @Override
    ImageReader newReader() {
      return ImageIO.getImageReadersByFormatName("jpeg").next();
    }
  },
  PNG(ImageFormat.PNG_TYPE) {
    @Override
    boolean isStartOf(byte[] file) {
      return hasAt(file, 0, new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'});
    }

    @Override
    ImageReader newReader() {
      return ImageIO.getImageReadersByFormatName("png").next();
    }
  },
  WEBP(ImageFormat.WEBP_TYPE) {
    @Override
    boolean isStartOf(byte[] file) {
      return hasAt(file, 0, "RIFF".getBytes(StandardCharsets.US_ASCII))
          && hasAt(file, WEBP_NAME_POSITION, "WEBP".getBytes(StandardCharsets.US_ASCII));
    }

    // Named directly, because ImageIO may not find plugins inside a packaged application.
    @Override
    ImageReader newReader() {
      return new WebPImageReaderSpi().createReaderInstance(null);
    }

    @Override
    ImageInputStream open(byte[] file) {
      return new WebpStream(file);
    }
  };

  public static final String JPEG_TYPE = "image/jpeg";
  public static final String PNG_TYPE = "image/png";
  public static final String WEBP_TYPE = "image/webp";

  /** After "RIFF" and the size of the file. */
  private static final int WEBP_NAME_POSITION = 8;

  private final String contentType;

  ImageFormat(String contentType) {
    this.contentType = contentType;
  }

  public String contentType() {
    return contentType;
  }

  /** Recognises a file by its contents, whatever it claims to be. */
  static Optional<ImageFormat> of(byte[] file) {
    return Arrays.stream(values()).filter(format -> format.isStartOf(file)).findFirst();
  }

  abstract boolean isStartOf(byte[] file);

  abstract ImageReader newReader();

  /** The file, for the reader. */
  ImageInputStream open(byte[] file) {
    return new MemoryCacheImageInputStream(new ByteArrayInputStream(file));
  }

  private static boolean hasAt(byte[] file, int position, byte[] expected) {
    int end = position + expected.length;
    return file.length >= end && Arrays.equals(file, position, end, expected, 0, expected.length);
  }
}
