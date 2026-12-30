package com.sareestore.common.error;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

/** One entry of the {@code errors} array in a {@code VALIDATION_FAILED} response (SPEC §7.1). */
public record FieldViolation(
    @Schema(requiredMode = RequiredMode.REQUIRED) String field,
    @Schema(requiredMode = RequiredMode.REQUIRED) String message) {}
