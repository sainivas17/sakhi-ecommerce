package com.sareestore.taxonomy.api;

import com.sareestore.taxonomy.domain.TermService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The storefront's filter values (SPEC §7.2). */
@Tag(name = "Taxonomy")
@RestController
@RequestMapping(path = "/api/v1/taxonomy", produces = MediaType.APPLICATION_JSON_VALUE)
public class TaxonomyController {

  private final TermService termService;

  public TaxonomyController(TermService termService) {
    this.termService = termService;
  }

  @Operation(operationId = "getTaxonomy", summary = "The active filter values, grouped by type")
  @ApiResponse(responseCode = "200", description = "The active filter values")
  @GetMapping
  public TaxonomyResponse taxonomy() {
    return TaxonomyResponse.from(termService.activeFilterTerms());
  }
}
