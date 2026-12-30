package com.sareestore.taxonomy.api;

import com.sareestore.common.validation.ColourHex;
import com.sareestore.taxonomy.domain.Term;
import com.sareestore.taxonomy.domain.TermType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateTermRequest(
    @NotNull TermType type,
    @NotBlank @Size(max = Term.MAX_NAME_LENGTH) String name,
    @Schema(description = "Required for COLOUR, not allowed for other types")
        @Pattern(regexp = ColourHex.PATTERN, message = ColourHex.MESSAGE)
        String colourHex) {}
