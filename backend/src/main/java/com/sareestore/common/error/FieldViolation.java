package com.sareestore.common.error;

/** One entry of the {@code errors} array in a {@code VALIDATION_FAILED} response (SPEC §7.1). */
public record FieldViolation(String field, String message) {}
