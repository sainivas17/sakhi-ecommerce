package com.sareestore.media.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sareestore.common.error.InvalidFieldException;
import com.sareestore.support.SamplePhotos;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class PhotoInspectorTest {

  private final PhotoInspector inspector =
      new PhotoInspector(new UploadProperties(Duration.ofMinutes(10), Duration.ofDays(1), "-", 1));

  @Test
  void inspect_whenJpegOrPng_returnsItsFormatAndSize() {
    assertThat(inspector.inspect(SamplePhotos.jpeg(40, 30)))
        .isEqualTo(new CheckedPhoto(ImageFormat.JPEG, 40, 30));
    assertThat(inspector.inspect(SamplePhotos.png(40, 30)))
        .isEqualTo(new CheckedPhoto(ImageFormat.PNG, 40, 30));
  }

  @ParameterizedTest
  @ValueSource(strings = {"lossy.webp", "lossless.webp"})
  void inspect_whenWebp_returnsItsFormatAndSize(String name) {
    assertThat(inspector.inspect(SamplePhotos.webp(name)))
        .isEqualTo(
            new CheckedPhoto(ImageFormat.WEBP, SamplePhotos.WEBP_WIDTH, SamplePhotos.WEBP_HEIGHT));
  }

  @ParameterizedTest
  @CsvSource({
    "1, 40, 30", "2, 40, 30", "3, 40, 30", "4, 40, 30",
    "5, 30, 40", "6, 30, 40", "7, 30, 40", "8, 30, 40"
  })
  void inspect_whenThePhotoIsTurned_returnsTheSizeAsDisplayed(
      int orientation, int width, int height) {
    assertThat(inspector.inspect(SamplePhotos.jpegTurned(40, 30, orientation)))
        .isEqualTo(new CheckedPhoto(ImageFormat.JPEG, width, height));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {"<svg xmlns=\"http://www.w3.org/2000/svg\"/>", "GIF89a", "<html></html>", ""})
  void inspect_whenAnotherKindOfFile_isRejected(String contents) {
    assertRejected(contents.getBytes(StandardCharsets.UTF_8), "must be a JPEG, PNG or WebP photo");
  }

  @Test
  void inspect_whenOver40Megapixels_isRejectedWithoutDecoding() {
    // It has no pixels at all, so decoding would give another reason.
    assertRejected(SamplePhotos.pngClaiming(8000, 5001), "must have at most 40 megapixels");
  }

  @Test
  void inspect_whenSizeOverflowsAnInt_isRejected() {
    assertRejected(SamplePhotos.pngClaiming(65_536, 65_536), "must have at most 40 megapixels");
  }

  @Test
  void inspect_whenExactly40Megapixels_passesTheSizeCheck() {
    assertRejected(SamplePhotos.pngClaiming(8000, 5000), "is damaged or cannot be read");
  }

  @Test
  void inspect_whenItHasALocation_isRejected() {
    String reason = "contains the place where it was taken. Remove the location first";

    assertRejected(SamplePhotos.jpegWithGps(), reason);
    assertRejected(SamplePhotos.jpegWithXmpGps(), reason);
  }

  @Test
  void inspect_whenAPngOrWebpHasALocation_isRejected() {
    String reason = "contains the place where it was taken. Remove the location first";
    byte[] exif = SamplePhotos.exifWithGps();

    assertRejected(SamplePhotos.pngWithExif(exif), reason);
    assertRejected(SamplePhotos.webpWithExif(exif), reason);
  }

  @Test
  void inspect_whenAPngOrWebpIsTurned_returnsTheSizeAsDisplayed() {
    byte[] exif = SamplePhotos.exifTurned(6);

    assertThat(inspector.inspect(SamplePhotos.pngWithExif(exif)))
        .isEqualTo(new CheckedPhoto(ImageFormat.PNG, 30, 40));
    assertThat(inspector.inspect(SamplePhotos.webpWithExif(exif)))
        .isEqualTo(
            new CheckedPhoto(ImageFormat.WEBP, SamplePhotos.WEBP_HEIGHT, SamplePhotos.WEBP_WIDTH));
  }

  @ParameterizedTest
  @ValueSource(strings = {"lossy.webp", "lossless.webp"})
  void inspect_whenAWebpClaimsAnotherSizeThanItsPicture_isRejected(String name) {
    assertRejected(SamplePhotos.webpClaiming(name, 10, 10), "is damaged or cannot be read");
  }

  @ParameterizedTest
  @ValueSource(strings = {"zTXt", "iTXt", "iCCP"})
  void inspect_whenAPngUnpacksToTooMuch_isRejected(String chunkType) {
    assertRejected(
        SamplePhotos.pngUnpackingTo(chunkType, 20_000_000), "contains too much hidden data");
  }

  @Test
  void inspect_whenAPngHasALittleCompressedText_isAccepted() {
    assertThat(inspector.inspect(SamplePhotos.pngUnpackingTo("zTXt", 1000)).width()).isEqualTo(40);
    assertThat(inspector.inspect(SamplePhotos.pngUnpackingTo("iTXt", 1000)).width()).isEqualTo(40);
  }

  /** Some libraries take twice as long for each level. */
  @Test
  @Timeout(value = 10, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
  void inspect_whenXmpIsDeeplyNested_isStillFast() {
    assertThat(inspector.inspect(SamplePhotos.jpegWithNestedXmp(1000)).width()).isEqualTo(40);
  }

  @ParameterizedTest
  @ValueSource(strings = {"tEXt", "zTXt", "iTXt"})
  void inspect_whenAPngHasCameraDataAsText_isRejected(String chunkType) {
    String exif = HexFormat.of().formatHex(SamplePhotos.exifWithGps());

    assertRejected(
        SamplePhotos.pngWithText(chunkType, "Raw profile type exif", "\nexif\n68\n" + exif),
        "contains camera data that cannot be checked. Remove it first");
  }

  @ParameterizedTest
  @ValueSource(strings = {"tEXt", "zTXt", "iTXt"})
  void inspect_whenAPngHasXmpWithALocation_isRejected(String chunkType) {
    assertRejected(
        SamplePhotos.pngWithText(
            chunkType, "XML:com.adobe.xmp", "<a exif:GPSLatitude=\"17,23.1N\"/>"),
        "contains the place where it was taken. Remove the location first");
  }

  @Test
  void inspect_whenAnExtraPictureHasALocation_isRejected() {
    assertRejected(
        SamplePhotos.jpegFollowedByOneWithGps(),
        "contains the place where it was taken. Remove the location first");
  }

  @ParameterizedTest
  @ValueSource(ints = {12, 100_000})
  void inspect_whenAWebpHasTheWrongLength_isRejected(int length) {
    byte[] file = SamplePhotos.webp("lossy.webp");
    ByteBuffer.wrap(file).order(ByteOrder.LITTLE_ENDIAN).putInt(4, length);

    assertRejected(file, "is damaged or cannot be read");
  }

  /** Its picture takes no data at all, so the decoder is at the end of the file from the start. */
  @Test
  void inspect_whenALosslessWebpHasOneColour_isAccepted() {
    assertThat(inspector.inspect(SamplePhotos.webp("one-colour.webp")))
        .isEqualTo(new CheckedPhoto(ImageFormat.WEBP, 50, 50));
  }

  /** The decoder would fill 40 megapixels from nothing, which takes minutes. */
  @Test
  @Timeout(value = 10, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
  void inspect_whenALosslessWebpHasFarTooLittleData_isRejectedQuickly() {
    byte[] file = SamplePhotos.webp("lossless.webp");
    ByteBuffer webp = ByteBuffer.wrap(file).order(ByteOrder.LITTLE_ENDIAN);
    int sizePosition = 21;
    int flags = webp.getInt(sizePosition) & 0xF000_0000;
    webp.putInt(sizePosition, flags | (6200 - 1) << 14 | (6400 - 1));

    assertRejected(file, "is damaged or cannot be read");
  }

  @Test
  void inspect_whenProgressiveJpeg_isAccepted() {
    assertThat(inspector.inspect(SamplePhotos.progressiveJpeg(0)))
        .isEqualTo(new CheckedPhoto(ImageFormat.JPEG, 40, 30));
  }

  /** Each scan goes over the whole picture again, so many of them take hours in a large photo. */
  @Test
  void inspect_whenAJpegHasTooManyScans_isRejected() {
    String reason = "has too many layers. Save it as a normal JPEG first";

    assertRejected(SamplePhotos.progressiveJpeg(30), reason);
    assertRejected(SamplePhotos.progressiveJpegHiding(30), reason);
  }

  /** The decoder needs four times as long for twice as many, already to find the size. */
  @ParameterizedTest
  @ValueSource(ints = {0xE1, 0xE2})
  @Timeout(value = 10, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
  void inspect_whenAJpegHasTooManySegments_isRejectedQuickly(int type) {
    assertThat(inspector.inspect(SamplePhotos.jpegWithEmptySegments(type, 255))).isNotNull();
    assertRejected(
        SamplePhotos.jpegWithEmptySegments(type, 200_000), "contains too much hidden data");
  }

  @Test
  void inspect_whenThereIsExifDataTwice_isRejected() {
    byte[] gps = SamplePhotos.exifWithGps();
    byte[] turned = SamplePhotos.exifTurned(1);
    String reason = "is damaged or cannot be read";

    assertRejected(SamplePhotos.pngWithExif(gps, turned), reason);
    assertRejected(SamplePhotos.webpWithExif(gps, turned), reason);
  }

  @Test
  void inspect_whenExifHasMoreThanOneLocationList_isRejected() {
    assertThat(inspector.inspect(SamplePhotos.pngWithExif(SamplePhotos.exifWithLocationLists(1))))
        .isNotNull();
    assertRejected(
        SamplePhotos.pngWithExif(SamplePhotos.exifWithLocationLists(2)),
        "is damaged or cannot be read");
  }

  @Test
  void inspect_whenAJpegHasTooManySetsOfExifData_isRejected() {
    ByteArrayOutputStream file = new ByteArrayOutputStream();
    for (int picture = 0; picture < 101; picture++) {
      file.writeBytes(SamplePhotos.jpegTurned(4, 3, 1));
    }

    assertRejected(file.toByteArray(), "is damaged or cannot be read");
  }

  @Test
  void inspect_whenCutOff_isRejected() {
    String reason = "is damaged or cannot be read";

    assertRejected(SamplePhotos.firstHalfOf(SamplePhotos.jpeg(200, 200)), reason);
    assertRejected(SamplePhotos.firstHalfOf(SamplePhotos.png(200, 200)), reason);
    assertRejected(SamplePhotos.firstHalfOf(SamplePhotos.webp("lossy.webp")), reason);
    assertRejected(SamplePhotos.firstHalfOf(SamplePhotos.webp("lossless.webp")), reason);
  }

  @Test
  void inspect_whenAnimated_isRejected() {
    assertRejected(SamplePhotos.webp("animated.webp"), "must not be animated");
  }

  @Test
  void inspect_afterARejection_stillHasATurnForTheNextFile() {
    assertRejected(
        SamplePhotos.firstHalfOf(SamplePhotos.png(200, 200)), "is damaged or cannot be read");

    assertThat(inspector.inspect(SamplePhotos.png(4, 3)).width()).isEqualTo(4);
  }

  private void assertRejected(byte[] file, String reason) {
    assertThatThrownBy(() -> inspector.inspect(file))
        .isInstanceOfSatisfying(
            InvalidFieldException.class,
            exception -> {
              assertThat(exception.violation().field()).isEqualTo("storageKey");
              assertThat(exception.violation().message()).isEqualTo(reason);
            });
  }
}
