package com.sareestore.product.api;

import com.sareestore.common.pagination.PageResponse;
import com.sareestore.product.domain.StorefrontFilter;
import com.sareestore.product.domain.StorefrontService;
import com.sareestore.taxonomy.domain.TermType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Published sarees, for shoppers who are not signed in (SPEC §7.2). */
@Tag(name = "Products")
@RestController
@RequestMapping(path = "/api/v1/products", produces = MediaType.APPLICATION_JSON_VALUE)
public class ProductController {

  private static final int MAX_VALUES_PER_FILTER = 50;
  private static final int MAX_SEARCH_LENGTH = 100;

  /** Postgres cannot store or compare text with a NUL character. */
  static final String NO_NUL = "[^\\x00]*";

  static final String NO_NUL_MESSAGE = "must not contain a NUL character";

  private final StorefrontService storefrontService;

  public ProductController(StorefrontService storefrontService) {
    this.storefrontService = storefrontService;
  }

  @Operation(
      operationId = "browseProducts",
      summary = "List sarees for shoppers",
      description =
          "Different filters must all match. "
              + "Colour, price and on-sale must match on the same colour version. "
              + "Sold-out sarees come last in every order.")
  @ApiResponse(responseCode = "200", description = "One page of sarees")
  @ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping
  public PageResponse<StorefrontSummary> list(
      @Parameter(description = "Slugs; any of them")
          @RequestParam(required = false)
          @Size(max = MAX_VALUES_PER_FILTER)
          List<@Pattern(regexp = NO_NUL, message = NO_NUL_MESSAGE) String> category,
      @Parameter(description = "Slugs; any of them")
          @RequestParam(required = false)
          @Size(max = MAX_VALUES_PER_FILTER)
          List<@Pattern(regexp = NO_NUL, message = NO_NUL_MESSAGE) String> fabric,
      @Parameter(description = "Slugs; any of them")
          @RequestParam(required = false)
          @Size(max = MAX_VALUES_PER_FILTER)
          List<@Pattern(regexp = NO_NUL, message = NO_NUL_MESSAGE) String> colour,
      @Parameter(description = "Slugs; any of them")
          @RequestParam(required = false)
          @Size(max = MAX_VALUES_PER_FILTER)
          List<@Pattern(regexp = NO_NUL, message = NO_NUL_MESSAGE) String> occasion,
      @Parameter(description = "In paise, inclusive") @RequestParam(required = false) @Min(0)
          Long minPrice,
      @Parameter(description = "In paise, inclusive") @RequestParam(required = false) @Min(0)
          Long maxPrice,
      @Parameter(description = "true: only with a running sale")
          @RequestParam(defaultValue = "false")
          boolean onSale,
      @Parameter(description = "true: only featured sarees") @RequestParam(defaultValue = "false")
          boolean featured,
      @Parameter(
              description =
                  "Words that must all appear in the name, a code, or the category, fabric, "
                      + "colours or occasions. A variant code in full works even when that colour is sold out")
          @RequestParam(required = false)
          @Size(max = MAX_SEARCH_LENGTH)
          @Pattern(regexp = NO_NUL, message = NO_NUL_MESSAGE)
          String q,
      @Parameter(
              schema =
                  @Schema(
                      type = "string",
                      allowableValues = {
                        SortParameter.NEWEST,
                        SortParameter.PRICE_ASC,
                        SortParameter.PRICE_DESC
                      },
                      defaultValue = SortParameter.NEWEST))
          @RequestParam(defaultValue = SortParameter.NEWEST)
          @Pattern(regexp = SortParameter.PATTERN, message = SortParameter.MESSAGE)
          String sort,
      @RequestParam(defaultValue = PageResponse.FIRST_PAGE) @Min(0) @Max(PageResponse.MAX_PAGE)
          int page,
      @RequestParam(defaultValue = PageResponse.DEFAULT_SIZE) @Min(1) @Max(PageResponse.MAX_SIZE)
          int size) {
    StorefrontFilter filter =
        new StorefrontFilter(
            Map.of(
                TermType.CATEGORY, StorefrontFilter.values(category),
                TermType.FABRIC, StorefrontFilter.values(fabric),
                TermType.COLOUR, StorefrontFilter.values(colour),
                TermType.OCCASION, StorefrontFilter.values(occasion)),
            minPrice,
            maxPrice,
            onSale,
            featured,
            q);
    return PageResponse.from(
        storefrontService.list(filter, SortParameter.toSort(sort), page, size),
        StorefrontSummary::from);
  }

  @Operation(
      operationId = "listSitemapProducts",
      summary = "The pages of all published sarees, for the sitemap")
  @ApiResponse(responseCode = "200", description = "One page of slugs")
  @ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/sitemap")
  public PageResponse<SitemapItem> sitemap(
      @RequestParam(defaultValue = PageResponse.FIRST_PAGE) @Min(0) @Max(PageResponse.MAX_PAGE)
          int page,
      @RequestParam(defaultValue = PageResponse.DEFAULT_SIZE) @Min(1) @Max(PageResponse.MAX_SIZE)
          int size) {
    return PageResponse.from(storefrontService.sitemap(page, size), SitemapItem::from);
  }

  @Operation(
      operationId = "getProductBySlug",
      summary = "Get one published saree",
      description = "Also when it sold out long ago and is no longer listed.")
  @ApiResponse(responseCode = "200", description = "The saree")
  @ApiResponse(
      responseCode = "404",
      description = "NOT_FOUND: also for a saree that is not published",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/{slug}")
  public StorefrontDetail get(@PathVariable String slug) {
    return StorefrontDetail.from(storefrontService.get(slug));
  }

  @Operation(
      operationId = "listSimilarProducts",
      summary = "Up to 8 sarees of the same category",
      description = "Available ones first, then those nearest in price.")
  @ApiResponse(responseCode = "200", description = "The similar sarees")
  @ApiResponse(
      responseCode = "404",
      description = "NOT_FOUND: also for a saree that is not published",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/{slug}/similar")
  public StorefrontItems similar(@PathVariable String slug) {
    return StorefrontItems.from(storefrontService.similarTo(slug));
  }

  @Operation(
      operationId = "lookupProducts",
      summary = "The sarees of a wishlist",
      description =
          "One item per variant, in the order asked for and with that variant as displayVariant. "
              + "Those that are not published or are turned off are skipped.")
  @ApiResponse(responseCode = "200", description = "The sarees found")
  @ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/lookup")
  public StorefrontItems lookup(@Valid @RequestBody LookupRequest request) {
    return StorefrontItems.from(storefrontService.lookup(request.variantIds()));
  }
}
