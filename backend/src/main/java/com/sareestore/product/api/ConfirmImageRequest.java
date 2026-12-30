package com.sareestore.product.api;

import com.sareestore.media.domain.ImageLabel;
import com.sareestore.product.domain.ImageEdit;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ConfirmImageRequest(
    @Schema(description = "From the upload URL response") @NotNull String storageKey,
    @Schema(description = "May be empty until the saree is published")
        @NotNull
        @Size(max = ImageEdit.MAX_ALT_TEXT_LENGTH)
        String altText,
    @Schema(description = "What the photo shows. Never needed to publish") ImageLabel label) {}
