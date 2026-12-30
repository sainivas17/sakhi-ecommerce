package com.sareestore.product.api;

import com.sareestore.product.domain.ImageEdit;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Size;

/** What is left out stays as it is. */
public record UpdateImageRequest(
    @Size(max = ImageEdit.MAX_ALT_TEXT_LENGTH) String altText,
    @Schema(description = "Only true. To change it back, make another photo the primary one")
        @AssertTrue(message = "can only be true. Make another photo the primary one instead")
        Boolean isPrimary) {

  ImageEdit toEdit() {
    return new ImageEdit(altText, Boolean.TRUE.equals(isPrimary));
  }
}
