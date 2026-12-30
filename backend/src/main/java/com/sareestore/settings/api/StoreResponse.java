package com.sareestore.settings.api;

import com.sareestore.settings.domain.StoreSettings;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

/** The shop's name, how to reach it, and how long it holds a piece. */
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
        String address,
    @Schema(
            types = {"string", "null"},
            requiredMode = RequiredMode.REQUIRED)
        String openingHours,
    @Schema(
            description = "How long a confirmed piece is held",
            requiredMode = RequiredMode.REQUIRED)
        int holdHours) {

  static StoreResponse from(StoreSettings settings) {
    return new StoreResponse(
        settings.storeName(),
        settings.whatsappNumber(),
        settings.contactPhone(),
        settings.address(),
        settings.openingHours(),
        settings.holdHours());
  }
}
