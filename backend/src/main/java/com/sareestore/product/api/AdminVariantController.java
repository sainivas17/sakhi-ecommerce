package com.sareestore.product.api;

import com.sareestore.common.openapi.OpenApiConfiguration;
import com.sareestore.common.security.AdminAccess;
import com.sareestore.common.security.AdminTokens;
import com.sareestore.product.domain.VariantService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** One colour of a saree (SPEC §7.3, Colours and stock). */
@Tag(name = "Admin products")
@SecurityRequirement(name = OpenApiConfiguration.ACCESS_TOKEN)
@ApiResponse(
    responseCode = "400",
    description = "VALIDATION_FAILED",
    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
@ApiResponse(
    responseCode = "401",
    description = "UNAUTHENTICATED",
    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
@ApiResponse(
    responseCode = "403",
    description = "FORBIDDEN",
    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
@RestController
@RequestMapping(path = AdminVariantController.PATH, produces = MediaType.APPLICATION_JSON_VALUE)
public class AdminVariantController {

  static final String PATH = AdminAccess.PATH_PREFIX + "/variants";

  private final VariantService variantService;

  public AdminVariantController(VariantService variantService) {
    this.variantService = variantService;
  }

  @Operation(
      operationId = "updateVariant",
      summary = "Change a colour of a saree",
      description = "Never changes stock.")
  @ApiResponse(responseCode = "200", description = "Changed")
  @ApiResponse(
      responseCode = "404",
      description = "NOT_FOUND",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(
      responseCode = "409",
      description =
          "CONFLICT: changed by someone else, colours or code in use, or colours fixed after publishing",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @PreAuthorize(AdminAccess.ANY_ADMIN)
  @PutMapping("/{variantId}")
  public VariantResponse update(
      @PathVariable UUID variantId,
      @Valid @RequestBody UpdateVariantRequest request,
      @Parameter(hidden = true) @AuthenticationPrincipal Jwt accessToken) {
    return VariantResponse.from(
        variantService.update(AdminTokens.adminUserId(accessToken), variantId, request.toEdit()));
  }

  @Operation(operationId = "deleteVariant", summary = "Delete a colour of a saree")
  @ApiResponse(responseCode = "204", description = "Deleted")
  @ApiResponse(
      responseCode = "404",
      description = "NOT_FOUND",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @PreAuthorize(AdminAccess.ANY_ADMIN)
  @DeleteMapping("/{variantId}")
  public ResponseEntity<Void> delete(
      @PathVariable UUID variantId,
      @Parameter(hidden = true) @AuthenticationPrincipal Jwt accessToken) {
    variantService.delete(AdminTokens.adminUserId(accessToken), variantId);
    return ResponseEntity.noContent().build();
  }
}
