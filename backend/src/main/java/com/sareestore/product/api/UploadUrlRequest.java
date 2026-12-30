package com.sareestore.product.api;

import com.sareestore.media.domain.ImageFormat;
import com.sareestore.media.domain.UploadService;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

public record UploadUrlRequest(
    @NotNull
        @Pattern(
            regexp =
                ImageFormat.JPEG_TYPE + "|" + ImageFormat.PNG_TYPE + "|" + ImageFormat.WEBP_TYPE,
            message = "must be image/jpeg, image/png or image/webp")
        String contentType,
    @Schema(description = "The exact size of the file")
        @NotNull
        @Positive
        @Max(value = UploadService.MAX_BYTES, message = "must be 8 MB or smaller")
        Long bytes) {}
