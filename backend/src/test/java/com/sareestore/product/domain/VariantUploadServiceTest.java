package com.sareestore.product.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sareestore.media.domain.ImageDetails;
import com.sareestore.media.domain.ImageLabel;
import com.sareestore.media.domain.PendingUploadKey;
import com.sareestore.media.domain.StoredFile;
import com.sareestore.media.domain.UploadNotFoundException;
import com.sareestore.media.domain.UploadService;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** What happens when saving fails or another request was faster. */
class VariantUploadServiceTest {

  private static final UUID ADMIN = UUID.randomUUID();
  private static final UUID VARIANT = UUID.randomUUID();
  private static final PendingUploadKey KEY = new PendingUploadKey(VARIANT, UUID.randomUUID());
  private static final StoredFile FILE = new StoredFile(KEY.finalKey(), 3, 4, 5, "image/png");
  private static final ImageDetails SAVED =
      new ImageDetails(UUID.randomUUID(), VARIANT, KEY.finalKey(), "url", 3, 4, "Red", null, true);

  private final VariantImageService variantImageService = mock();
  private final UploadService uploadService = mock();
  private final VariantUploadService service =
      new VariantUploadService(variantImageService, uploadService);

  @Test
  void confirm_whenSavingFails_removesTheStoredFile() {
    when(variantImageService.findSaved(VARIANT, KEY.finalKey())).thenReturn(Optional.empty());
    when(uploadService.accept(KEY)).thenReturn(FILE);
    when(variantImageService.add(ADMIN, VARIANT, FILE, "Red", ImageLabel.PALLU))
        .thenThrow(new VariantNotFoundException());

    assertThatThrownBy(this::confirm).isInstanceOf(VariantNotFoundException.class);

    verify(uploadService).discard(FILE.storageKey());
    verify(uploadService, never()).forget(any());
  }

  @Test
  void confirm_whenSavingFailsButAPhotoUsesTheFile_keepsIt() {
    when(variantImageService.findSaved(VARIANT, KEY.finalKey()))
        .thenReturn(Optional.empty())
        .thenReturn(Optional.of(SAVED));
    when(uploadService.accept(KEY)).thenReturn(FILE);
    when(variantImageService.add(ADMIN, VARIANT, FILE, "Red", ImageLabel.PALLU))
        .thenThrow(new VariantNotFoundException());

    assertThatThrownBy(this::confirm).isInstanceOf(VariantNotFoundException.class);

    verify(uploadService, never()).discard(any());
  }

  @Test
  void confirm_whenAnotherRequestJustUsedTheUpload_returnsItsPhoto() {
    when(variantImageService.findSaved(VARIANT, KEY.finalKey()))
        .thenReturn(Optional.empty())
        .thenReturn(Optional.of(SAVED));
    when(uploadService.accept(KEY)).thenThrow(new UploadNotFoundException());

    assertThat(confirm()).isEqualTo(new SavedImage(SAVED, false));
  }

  private SavedImage confirm() {
    return service.confirm(ADMIN, VARIANT, KEY.value(), " Red ", ImageLabel.PALLU);
  }
}
