package com.sareestore.product.api;

import com.sareestore.common.openapi.OpenApiConfiguration;
import com.sareestore.common.pagination.PageResponse;
import com.sareestore.common.security.AdminAccess;
import com.sareestore.common.security.AdminTokens;
import com.sareestore.product.domain.Availability;
import com.sareestore.product.domain.Product;
import com.sareestore.product.domain.ProductFilter;
import com.sareestore.product.domain.ProductService;
import com.sareestore.product.domain.ProductVariant;
import com.sareestore.product.domain.ProductWithVariants;
import com.sareestore.product.domain.PublishingService;
import com.sareestore.product.domain.VariantService;
import com.sareestore.product.domain.Visibility;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Saree designs and what applies to all colours of one (SPEC §7.3, Products, Colours and stock).
 */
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
@RequestMapping(path = AdminProductController.PATH, produces = MediaType.APPLICATION_JSON_VALUE)
public class AdminProductController {

  static final String PATH = AdminAccess.PATH_PREFIX + "/products";

  private final ProductService productService;
  private final VariantService variantService;
  private final PublishingService publishingService;
  private final AdminResponses adminResponses;

  public AdminProductController(
      ProductService productService,
      VariantService variantService,
      PublishingService publishingService,
      AdminResponses adminResponses) {
    this.productService = productService;
    this.variantService = variantService;
    this.publishingService = publishingService;
    this.adminResponses = adminResponses;
  }

  @Operation(
      operationId = "listProducts",
      summary = "List sarees",
      description = "Newest first, whatever their visibility.")
  @ApiResponse(responseCode = "200", description = "One page of sarees")
  @PreAuthorize(AdminAccess.ANY_ADMIN)
  @GetMapping
  public PageResponse<ProductResponse> list(
      @RequestParam(required = false) Visibility visibility,
      @Parameter(description = "Over the colours that are turned on")
          @RequestParam(required = false)
          Availability availability,
      @Parameter(description = "Id of a term of type CATEGORY") @RequestParam(required = false)
          UUID category,
      @Parameter(description = "Part of the name or code, in any case")
          @RequestParam(required = false)
          @Size(max = Product.MAX_NAME_LENGTH)
          String q,
      @RequestParam(defaultValue = PageResponse.FIRST_PAGE) @Min(0) @Max(PageResponse.MAX_PAGE)
          int page,
      @RequestParam(defaultValue = PageResponse.DEFAULT_SIZE) @Min(1) @Max(PageResponse.MAX_SIZE)
          int size) {
    return adminResponses.of(
        productService.list(new ProductFilter(visibility, availability, category, q), page, size));
  }

  @Operation(
      operationId = "createProduct",
      summary = "Add a saree",
      description = "It is a draft with a generated code and slug, and no colours yet.")
  @ApiResponse(responseCode = "201", description = "Added")
  @ApiResponse(
      responseCode = "409",
      description = "CONFLICT",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @PreAuthorize(AdminAccess.ANY_ADMIN)
  @PostMapping
  public ResponseEntity<ProductResponse> create(
      @Valid @RequestBody CreateProductRequest request,
      @Parameter(hidden = true) @AuthenticationPrincipal Jwt accessToken) {
    ProductWithVariants created =
        productService.create(AdminTokens.adminUserId(accessToken), request.toDetails());
    return ResponseEntity.created(URI.create(PATH + "/" + created.product().id()))
        .body(adminResponses.of(created));
  }

  @Operation(operationId = "getProduct", summary = "Get one saree with its colours")
  @ApiResponse(responseCode = "200", description = "The saree")
  @ApiResponse(
      responseCode = "404",
      description = "NOT_FOUND",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @PreAuthorize(AdminAccess.ANY_ADMIN)
  @GetMapping("/{id}")
  public ProductResponse get(@PathVariable UUID id) {
    return adminResponses.of(productService.get(id));
  }

  @Operation(
      operationId = "updateProduct",
      summary = "Change a saree",
      description =
          "Replaces every field. " + "The slug and colour codes follow until the first publish.")
  @ApiResponse(responseCode = "200", description = "Changed")
  @ApiResponse(
      responseCode = "404",
      description = "NOT_FOUND",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(
      responseCode = "409",
      description =
          "CONFLICT: changed by someone else, code in use, or code fixed after publishing. "
              + "PRODUCT_NOT_PUBLISHABLE: a published saree would become incomplete",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @PreAuthorize(AdminAccess.ANY_ADMIN)
  @PutMapping("/{id}")
  public ProductResponse update(
      @PathVariable UUID id,
      @Valid @RequestBody UpdateProductRequest request,
      @Parameter(hidden = true) @AuthenticationPrincipal Jwt accessToken) {
    return adminResponses.of(
        productService.update(
            AdminTokens.adminUserId(accessToken),
            id,
            request.code(),
            request.toDetails(),
            request.version()));
  }

  @Operation(
      operationId = "addVariant",
      summary = "Add a colour to a saree",
      description =
          "It is listed last. " + "On a published saree it is turned off until it has a photo.")
  @ApiResponse(responseCode = "201", description = "Added")
  @ApiResponse(
      responseCode = "404",
      description = "NOT_FOUND",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(
      responseCode = "409",
      description = "CONFLICT: same colours in the same order, or code in use",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @PreAuthorize(AdminAccess.ANY_ADMIN)
  @PostMapping("/{id}/variants")
  public ResponseEntity<VariantResponse> addVariant(
      @PathVariable UUID id,
      @Valid @RequestBody CreateVariantRequest request,
      @Parameter(hidden = true) @AuthenticationPrincipal Jwt accessToken) {
    ProductVariant variant =
        variantService.add(
            AdminTokens.adminUserId(accessToken),
            id,
            VariantColourRequest.toColours(request.colours()),
            request.toPricing(),
            request.initialQuantity());
    return ResponseEntity.created(URI.create(AdminVariantController.PATH + "/" + variant.id()))
        .body(adminResponses.of(variant));
  }

  @Operation(operationId = "reorderVariants", summary = "Put the colours of a saree in a new order")
  @ApiResponse(responseCode = "204", description = "Reordered")
  @ApiResponse(
      responseCode = "404",
      description = "NOT_FOUND",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @PreAuthorize(AdminAccess.ANY_ADMIN)
  @PutMapping("/{id}/variants/order")
  public ResponseEntity<Void> reorderVariants(
      @PathVariable UUID id,
      @Valid @RequestBody ReorderVariantsRequest request,
      @Parameter(hidden = true) @AuthenticationPrincipal Jwt accessToken) {
    variantService.reorder(AdminTokens.adminUserId(accessToken), id, request.variantIds());
    return ResponseEntity.noContent().build();
  }

  @Operation(
      operationId = "changeProductPricing",
      summary = "Give every colour of a saree the same price")
  @ApiResponse(responseCode = "200", description = "Changed")
  @ApiResponse(
      responseCode = "404",
      description = "NOT_FOUND",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @PreAuthorize(AdminAccess.ANY_ADMIN)
  @PutMapping("/{id}/pricing")
  public ProductResponse changePricing(
      @PathVariable UUID id,
      @Valid @RequestBody PricingRequest request,
      @Parameter(hidden = true) @AuthenticationPrincipal Jwt accessToken) {
    return adminResponses.of(
        variantService.changePricing(
            AdminTokens.adminUserId(accessToken), id, request.toPricing()));
  }

  @Operation(
      operationId = "publishProduct",
      summary = "Show a saree to shoppers",
      description = "From draft or archived.")
  @ApiResponse(responseCode = "200", description = "The saree now")
  @ApiResponse(
      responseCode = "404",
      description = "NOT_FOUND",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(
      responseCode = "409",
      description = "PRODUCT_NOT_PUBLISHABLE: errors lists everything that is missing",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @PreAuthorize(AdminAccess.ANY_ADMIN)
  @PostMapping("/{id}/publish")
  public ProductResponse publish(
      @PathVariable UUID id, @Parameter(hidden = true) @AuthenticationPrincipal Jwt accessToken) {
    return adminResponses.of(publishingService.publish(AdminTokens.adminUserId(accessToken), id));
  }

  @Operation(
      operationId = "unpublishProduct",
      summary = "Make a saree a draft again",
      description = "From published or archived.")
  @ApiResponse(responseCode = "200", description = "The saree now")
  @ApiResponse(
      responseCode = "404",
      description = "NOT_FOUND",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @PreAuthorize(AdminAccess.ANY_ADMIN)
  @PostMapping("/{id}/unpublish")
  public ProductResponse unpublish(
      @PathVariable UUID id, @Parameter(hidden = true) @AuthenticationPrincipal Jwt accessToken) {
    return adminResponses.of(publishingService.unpublish(AdminTokens.adminUserId(accessToken), id));
  }

  @Operation(
      operationId = "archiveProduct",
      summary = "Archive a saree",
      description = "Hides it from shoppers and keeps its history.")
  @ApiResponse(responseCode = "200", description = "The saree now")
  @ApiResponse(
      responseCode = "404",
      description = "NOT_FOUND",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @PreAuthorize(AdminAccess.ANY_ADMIN)
  @PostMapping("/{id}/archive")
  public ProductResponse archive(
      @PathVariable UUID id, @Parameter(hidden = true) @AuthenticationPrincipal Jwt accessToken) {
    return adminResponses.of(publishingService.archive(AdminTokens.adminUserId(accessToken), id));
  }
}
