package com.sareestore.product.api;

import com.sareestore.media.domain.PreparedUpload;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.net.URI;
import java.time.Instant;

public record UploadUrlResponse(
    @Schema(
            description =
                "Send the file here with PUT, with the same Content-Type and size as requested",
            requiredMode = RequiredMode.REQUIRED)
        URI uploadUrl,
    @Schema(description = "Send this to confirm the upload", requiredMode = RequiredMode.REQUIRED)
        String storageKey,
    @Schema(requiredMode = RequiredMode.REQUIRED) Instant expiresAt) {

  static UploadUrlResponse from(PreparedUpload upload) {
    return new UploadUrlResponse(upload.uploadUrl(), upload.storageKey(), upload.expiresAt());
  }
}
