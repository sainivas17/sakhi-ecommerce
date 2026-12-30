package com.sareestore.product.api;

import com.sareestore.media.domain.ImageLabel;
import com.sareestore.product.domain.ImageEdit;
import com.sareestore.product.domain.LabelChange;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

/** What is left out stays as it is. */
public record UpdateImageRequest(
    @Size(max = ImageEdit.MAX_ALT_TEXT_LENGTH) String altText,
    @Schema(
            description = "Null removes it",
            implementation = ImageLabel.class,
            types = {"string", "null"})
        @JsonDeserialize(using = LabelChangeDeserializer.class)
        LabelChange label,
    @Schema(description = "Only true. To change it back, make another photo the primary one")
        @AssertTrue(message = "can only be true. Make another photo the primary one instead")
        Boolean isPrimary) {

  ImageEdit toEdit() {
    return new ImageEdit(altText, label, Boolean.TRUE.equals(isPrimary));
  }
}
