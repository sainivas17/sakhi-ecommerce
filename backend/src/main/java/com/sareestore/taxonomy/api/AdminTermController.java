package com.sareestore.taxonomy.api;

import com.sareestore.common.openapi.OpenApiConfiguration;
import com.sareestore.common.pagination.PageResponse;
import com.sareestore.common.security.AdminAccess;
import com.sareestore.common.security.AdminTokens;
import com.sareestore.taxonomy.domain.Term;
import com.sareestore.taxonomy.domain.TermFilter;
import com.sareestore.taxonomy.domain.TermService;
import com.sareestore.taxonomy.domain.TermType;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The admin-managed lists (SPEC §7.3, Taxonomy). Staff can view and add terms; only an owner can
 * change or delete them.
 */
@Tag(name = "Admin taxonomy")
@SecurityRequirement(name = OpenApiConfiguration.ACCESS_TOKEN)
@ApiResponse(
    responseCode = "401",
    description = "UNAUTHENTICATED",
    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
@ApiResponse(
    responseCode = "403",
    description = "FORBIDDEN",
    content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
@RestController
@RequestMapping(path = AdminTermController.PATH, produces = MediaType.APPLICATION_JSON_VALUE)
public class AdminTermController {

  static final String PATH = AdminAccess.PATH_PREFIX + "/terms";

  private final TermService termService;

  public AdminTermController(TermService termService) {
    this.termService = termService;
  }

  @Operation(
      operationId = "listTerms",
      summary = "List terms",
      description = "Sorted by type, then in the owner's order.")
  @ApiResponse(responseCode = "200", description = "One page of terms")
  @ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @PreAuthorize(AdminAccess.ANY_ADMIN)
  @GetMapping
  public PageResponse<TermResponse> list(
      @RequestParam(required = false) TermType type,
      @Parameter(description = "Only terms that are on (true) or off (false)")
          @RequestParam(required = false)
          Boolean active,
      @Parameter(description = "Part of the name, in any case")
          @RequestParam(required = false)
          @Size(max = Term.MAX_NAME_LENGTH)
          String q,
      @RequestParam(defaultValue = PageResponse.FIRST_PAGE) @Min(0) @Max(PageResponse.MAX_PAGE)
          int page,
      @RequestParam(defaultValue = PageResponse.DEFAULT_SIZE) @Min(1) @Max(PageResponse.MAX_SIZE)
          int size) {
    return PageResponse.from(
        termService.list(new TermFilter(type, active, q), page, size), TermResponse::from);
  }

  @Operation(
      operationId = "createTerm",
      summary = "Add a term",
      description = "The new term is active and last in its list.")
  @ApiResponse(responseCode = "201", description = "Added")
  @ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(
      responseCode = "409",
      description = "CONFLICT: the term exists; detail says so if it is turned off",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @PreAuthorize(AdminAccess.ANY_ADMIN)
  @PostMapping
  public ResponseEntity<TermResponse> create(
      @Valid @RequestBody CreateTermRequest request,
      @Parameter(hidden = true) @AuthenticationPrincipal Jwt accessToken) {
    Term term =
        termService.create(
            AdminTokens.adminUserId(accessToken),
            request.type(),
            request.name(),
            request.colourHex());
    return ResponseEntity.created(URI.create(PATH + "/" + term.id())).body(TermResponse.from(term));
  }

  @Operation(
      operationId = "updateTerm",
      summary = "Rename a term, turn it on or off, or change its colour value",
      description = "Owner only. The type and slug never change.")
  @ApiResponse(responseCode = "200", description = "Changed")
  @ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(
      responseCode = "404",
      description = "NOT_FOUND",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @PreAuthorize(AdminAccess.OWNER)
  @PutMapping("/{id}")
  public TermResponse update(
      @PathVariable UUID id,
      @Valid @RequestBody UpdateTermRequest request,
      @Parameter(hidden = true) @AuthenticationPrincipal Jwt accessToken) {
    return TermResponse.from(
        termService.update(
            AdminTokens.adminUserId(accessToken),
            id,
            request.name(),
            request.isActive(),
            request.colourHex()));
  }

  @Operation(
      operationId = "reorderTerms",
      summary = "Put the terms of one type in a new order",
      description = "Owner only.")
  @ApiResponse(responseCode = "204", description = "Reordered")
  @ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED: not every term of the type exactly once",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @PreAuthorize(AdminAccess.OWNER)
  @PutMapping("/order")
  public ResponseEntity<Void> reorder(
      @Valid @RequestBody ReorderTermsRequest request,
      @Parameter(hidden = true) @AuthenticationPrincipal Jwt accessToken) {
    termService.reorder(AdminTokens.adminUserId(accessToken), request.type(), request.termIds());
    return ResponseEntity.noContent().build();
  }

  @Operation(
      operationId = "deleteTerm",
      summary = "Delete a term that no saree uses",
      description = "Owner only.")
  @ApiResponse(responseCode = "204", description = "Deleted")
  @ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(
      responseCode = "404",
      description = "NOT_FOUND",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(
      responseCode = "409",
      description = "CONFLICT: in use; turn it off instead",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @PreAuthorize(AdminAccess.OWNER)
  @DeleteMapping("/{id}")
  public ResponseEntity<Void> delete(
      @PathVariable UUID id, @Parameter(hidden = true) @AuthenticationPrincipal Jwt accessToken) {
    termService.delete(AdminTokens.adminUserId(accessToken), id);
    return ResponseEntity.noContent().build();
  }
}
