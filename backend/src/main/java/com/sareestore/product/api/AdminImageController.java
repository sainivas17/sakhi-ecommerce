package com.sareestore.product.api;

import com.sareestore.common.openapi.OpenApiConfiguration;
import com.sareestore.common.security.AdminAccess;
import com.sareestore.common.security.AdminTokens;
import com.sareestore.product.domain.SavedImage;
import com.sareestore.product.domain.VariantImageService;
import com.sareestore.product.domain.VariantUploadService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The photos of a colour (SPEC §7.3, Images). The files go straight from browser to storage. */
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
@RequestMapping(path = AdminImageController.PATH, produces = MediaType.APPLICATION_JSON_VALUE)
public class AdminImageController {

  static final String PATH = AdminVariantController.PATH + "/{variantId}/images";

  private final VariantUploadService variantUploadService;
  private final VariantImageService variantImageService;

  public AdminImageController(
      VariantUploadService variantUploadService, VariantImageService variantImageService) {
    this.variantUploadService = variantUploadService;
    this.variantImageService = variantImageService;
  }

  @Operation(
      operationId = "createImageUploadUrl",
      summary = "Get a URL to upload a photo to",
      description =
          "It works for a short time, for one file of this type and size. "
              + "Confirm the upload afterwards.")
  @ApiResponse(responseCode = "200", description = "Where to send the file")
  @ApiResponse(
      responseCode = "404",
      description = "NOT_FOUND",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(
      responseCode = "409",
      description = "CONFLICT: the colour already has 8 photos",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @PreAuthorize(AdminAccess.ANY_ADMIN)
  @PostMapping("/upload-url")
  public UploadUrlResponse createUploadUrl(
      @PathVariable UUID variantId, @Valid @RequestBody UploadUrlRequest request) {
    return UploadUrlResponse.from(
        variantUploadService.prepare(variantId, request.contentType(), request.bytes()));
  }

  @Operation(
      operationId = "confirmImage",
      summary = "Add an uploaded photo to a colour",
      description =
          "Checks the file first. The first photo becomes the primary one. "
              + "Safe to repeat: the same upload is added once.")
  @ApiResponse(responseCode = "200", description = "This upload was already added")
  @ApiResponse(responseCode = "201", description = "Added")
  @ApiResponse(
      responseCode = "404",
      description = "NOT_FOUND",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(
      responseCode = "409",
      description = "CONFLICT: the colour already has 8 photos",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(
      responseCode = "503",
      description = "STORAGE_UNAVAILABLE",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @PreAuthorize(AdminAccess.ANY_ADMIN)
  @PostMapping
  public ResponseEntity<ImageResponse> confirm(
      @PathVariable UUID variantId,
      @Valid @RequestBody ConfirmImageRequest request,
      @Parameter(hidden = true) @AuthenticationPrincipal Jwt accessToken) {
    SavedImage saved =
        variantUploadService.confirm(
            AdminTokens.adminUserId(accessToken),
            variantId,
            request.storageKey(),
            request.altText(),
            request.label());
    ImageResponse body = ImageResponse.from(saved.image());
    if (!saved.isNew()) {
      return ResponseEntity.ok(body);
    }
    URI location =
        URI.create(AdminVariantController.PATH + "/" + variantId + "/images/" + body.id());
    return ResponseEntity.created(location).body(body);
  }

  @Operation(
      operationId = "updateImage",
      summary = "Change the alt text or label of a photo, or make it the primary one")
  @ApiResponse(responseCode = "200", description = "Changed")
  @ApiResponse(
      responseCode = "404",
      description = "NOT_FOUND",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(
      responseCode = "409",
      description = "PRODUCT_NOT_PUBLISHABLE: a published saree would become incomplete",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @PreAuthorize(AdminAccess.ANY_ADMIN)
  @PatchMapping("/{imageId}")
  public ImageResponse update(
      @PathVariable UUID variantId,
      @PathVariable UUID imageId,
      @Valid @RequestBody UpdateImageRequest request,
      @Parameter(hidden = true) @AuthenticationPrincipal Jwt accessToken) {
    return ImageResponse.from(
        variantImageService.update(
            AdminTokens.adminUserId(accessToken), variantId, imageId, request.toEdit()));
  }

  @Operation(
      operationId = "reorderImages",
      summary = "Put the photos of a colour in a new order",
      description = "The primary photo is still shown first.")
  @ApiResponse(responseCode = "204", description = "Reordered")
  @ApiResponse(
      responseCode = "404",
      description = "NOT_FOUND",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @PreAuthorize(AdminAccess.ANY_ADMIN)
  @PutMapping("/order")
  public ResponseEntity<Void> reorder(
      @PathVariable UUID variantId,
      @Valid @RequestBody ReorderImagesRequest request,
      @Parameter(hidden = true) @AuthenticationPrincipal Jwt accessToken) {
    variantImageService.reorder(
        AdminTokens.adminUserId(accessToken), variantId, request.imageIds());
    return ResponseEntity.noContent().build();
  }

  @Operation(
      operationId = "deleteImage",
      summary = "Delete a photo",
      description = "If it was the primary one, the next photo takes over.")
  @ApiResponse(responseCode = "204", description = "Deleted")
  @ApiResponse(
      responseCode = "404",
      description = "NOT_FOUND",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(
      responseCode = "409",
      description = "PRODUCT_NOT_PUBLISHABLE: a published saree would become incomplete",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @PreAuthorize(AdminAccess.ANY_ADMIN)
  @DeleteMapping("/{imageId}")
  public ResponseEntity<Void> delete(
      @PathVariable UUID variantId,
      @PathVariable UUID imageId,
      @Parameter(hidden = true) @AuthenticationPrincipal Jwt accessToken) {
    variantImageService.delete(AdminTokens.adminUserId(accessToken), variantId, imageId);
    return ResponseEntity.noContent().build();
  }
}
