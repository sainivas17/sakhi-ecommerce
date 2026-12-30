package com.sareestore.common.openapi;

import com.sareestore.common.error.ErrorCode;
import com.sareestore.common.error.FieldViolation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.net.URI;
import java.util.List;

/**
 * Describes the body of every error response (SPEC §7.1). Only for the OpenAPI document: Spring's
 * own class, which is what we send, does not show {@code code} and {@code errors} there.
 *
 * @param errors sent with VALIDATION_FAILED and PRODUCT_NOT_PUBLISHABLE
 * @param stockOnHand sent with CONFLICT when the stock is no longer what the admin saw
 */
@Schema(name = ProblemSchema.NAME)
record ProblemSchema(
    URI type,
    String title,
    @Schema(requiredMode = RequiredMode.REQUIRED) int status,
    @Schema(requiredMode = RequiredMode.REQUIRED) String detail,
    URI instance,
    @Schema(requiredMode = RequiredMode.REQUIRED) ErrorCode code,
    List<FieldViolation> errors,
    Integer stockOnHand) {

  /** Takes the place of the schema made from Spring's class of this name. */
  static final String NAME = "ProblemDetail";
}
