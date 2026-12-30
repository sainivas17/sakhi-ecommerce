package com.sareestore.settings.api;

import com.sareestore.settings.domain.SettingsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** What shoppers may know about the shop itself (SPEC §7.2). */
@Tag(name = "Store")
@RestController
@RequestMapping(path = "/api/v1/store", produces = MediaType.APPLICATION_JSON_VALUE)
public class StoreController {

  private final SettingsService settingsService;

  public StoreController(SettingsService settingsService) {
    this.settingsService = settingsService;
  }

  @Operation(
      operationId = "getStore",
      summary = "The shop's name, contact details, opening hours and hold time")
  @ApiResponse(responseCode = "200", description = "The shop")
  @GetMapping
  public StoreResponse store() {
    return StoreResponse.from(settingsService.current());
  }
}
