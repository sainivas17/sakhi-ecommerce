package com.sareestore.product.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;

public record ReorderVariantsRequest(
    @Schema(description = "Every colour of the saree once, in the new order") @NotNull
        List<@NotNull UUID> variantIds) {}
