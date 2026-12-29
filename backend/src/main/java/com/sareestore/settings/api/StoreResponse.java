package com.sareestore.settings.api;

import com.sareestore.settings.domain.StoreSettings;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

/** The shop's name and how to reach it. */
public record StoreResponse(
    @Schema(requiredMode = RequiredMode.REQUIRED) String storeName,
    @Schema(
            description = "E.164",
            types = {"string", "null"},
            requiredMode = RequiredMode.REQUIRED)
        String whatsappNumber,
    @Schema(
            types = {"string", "null"},
            requiredMode = RequiredMode.REQUIRED)
        String contactPhone,
    @Schema(
            types = {"string", "null"},
            requiredMode = RequiredMode.REQUIRED)
        String address) {

  static StoreResponse from(StoreSettings settings) {
    return new StoreResponse(
        settings.storeName(),
        settings.whatsappNumber(),
        settings.contactPhone(),
        settings.address());
  }
}
