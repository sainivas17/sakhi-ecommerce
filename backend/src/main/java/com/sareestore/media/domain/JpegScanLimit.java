package com.sareestore.media.domain;

import java.awt.image.BufferedImage;
import javax.imageio.ImageReader;
import javax.imageio.event.IIOReadUpdateListener;

/**
 * Stops the decoder at a JPEG with too many scans. A progressive JPEG has about ten. Each one makes
 * the decoder go over the whole picture again, and a file can have any number of them, so a small
 * one could keep it busy for hours.
 *
 * <p>The decoder itself reports each scan. Counting them in the file first would not be safe,
 * because a damaged file can hide scans from any reader but the decoder.
 */
final class JpegScanLimit implements IIOReadUpdateListener {

  static final int MAX_SCANS = 30;

  private int scans;

  @Override
  public void passStarted(
      ImageReader source,
      BufferedImage image,
      int pass,
      int minPass,
      int maxPass,
      int minX,
      int minY,
      int periodX,
      int periodY,
      int[] bands) {
    scans++;
    if (scans > MAX_SCANS) {
      throw PhotoInspector.rejected("has too many layers. Save it as a normal JPEG first");
    }
  }

  @Override
  public void imageUpdate(
      ImageReader source,
      BufferedImage image,
      int minX,
      int minY,
      int width,
      int height,
      int periodX,
      int periodY,
      int[] bands) {
    // Only the number of scans matters.
  }

  @Override
  public void passComplete(ImageReader source, BufferedImage image) {
    // Only the number of scans matters.
  }

  @Override
  public void thumbnailPassStarted(
      ImageReader source,
      BufferedImage thumbnail,
      int pass,
      int minPass,
      int maxPass,
      int minX,
      int minY,
      int periodX,
      int periodY,
      int[] bands) {
    // Thumbnails are not read.
  }

  @Override
  public void thumbnailUpdate(
      ImageReader source,
      BufferedImage thumbnail,
      int minX,
      int minY,
      int width,
      int height,
      int periodX,
      int periodY,
      int[] bands) {
    // Thumbnails are not read.
  }

  @Override
  public void thumbnailPassComplete(ImageReader source, BufferedImage thumbnail) {
    // Thumbnails are not read.
  }
}
