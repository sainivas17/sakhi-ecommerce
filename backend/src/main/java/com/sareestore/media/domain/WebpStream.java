package com.sareestore.media.domain;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Arrays;
import javax.imageio.stream.MemoryCacheImageInputStream;

/**
 * A WebP as its decoder needs it. The decoder looks a few bytes ahead, and past the end of a file
 * it carries on with zeros. So a few bytes that claim to be a large photo would keep it busy for
 * minutes and then pass. This stream has the spare bytes that good files need, and then stops it.
 */
final class WebpStream extends MemoryCacheImageInputStream {

  private static final int SPARE_BYTES = 32;
  private static final int END = -1;

  WebpStream(byte[] webp) {
    super(new ByteArrayInputStream(Arrays.copyOf(webp, webp.length + SPARE_BYTES)));
  }

  @Override
  public int read() throws IOException {
    return unlessEnded(super.read());
  }

  @Override
  public int read(byte[] target, int offset, int length) throws IOException {
    return unlessEnded(super.read(target, offset, length));
  }

  /** Not an {@code EOFException}, because the decoder ignores those. */
  private static int unlessEnded(int result) throws IOException {
    if (result == END) {
      throw new IOException("The file ends before its picture does");
    }
    return result;
  }
}
