package com.sareestore.taxonomy.api;

import com.sareestore.taxonomy.domain.TermType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;

public record ReorderTermsRequest(
    @NotNull TermType type,
    @Schema(description = "Every term of the type once, in the new order") @NotEmpty
        List<@NotNull UUID> termIds) {}
