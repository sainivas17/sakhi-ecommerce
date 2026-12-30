package com.sareestore.product.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;

public record ReorderImagesRequest(
    @Schema(description = "Every photo of the colour once, in the new order") @NotNull
        List<@NotNull UUID> imageIds) {}
