package com.sareestore.product.api;

import com.sareestore.product.domain.Product;
import com.sareestore.product.domain.ProductDetails;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

public record UpdateProductRequest(
    @Schema(description = "Fixed once the saree was published")
        @NotNull
        @Size(max = Product.MAX_CODE_LENGTH)
        @Pattern(regexp = CODE_PATTERN, message = CODE_MESSAGE)
        String code,
    @NotBlank @Size(max = Product.MAX_NAME_LENGTH) String name,
    @Size(max = Product.MAX_TEXT_LENGTH) String description,
    @Schema(description = "A term of type CATEGORY. Needed to publish") UUID categoryId,
    @Schema(description = "A term of type FABRIC") UUID fabricId,
    @Schema(description = "Terms of type OCCASION") @NotNull @Size(max = Product.MAX_OCCASIONS)
        Set<@NotNull UUID> occasionIds,
    @Positive @Digits(integer = Product.LENGTH_WHOLE_DIGITS, fraction = Product.LENGTH_DECIMALS)
        BigDecimal lengthMeters,
    @NotNull Boolean hasBlousePiece,
    @Schema(description = "Only with a blouse piece")
        @Positive
        @Digits(integer = Product.LENGTH_WHOLE_DIGITS, fraction = Product.LENGTH_DECIMALS)
        BigDecimal blouseLengthMeters,
    @Schema(description = "A term of type CARE") UUID careId,
    @Schema(description = "Never shown to shoppers") @Size(max = Product.MAX_TEXT_LENGTH)
        String internalNotes,
    @NotNull Boolean isFeatured,
    @Schema(description = "The version the edit started from") @NotNull @PositiveOrZero
        Long version) {

  static final String CODE_PATTERN = "[A-Z0-9]+(-[A-Z0-9]+)*";
  static final String CODE_MESSAGE =
      "must be capital letters and digits, with single hyphens between them";

  ProductDetails toDetails() {
    return new ProductDetails(
        name,
        description,
        categoryId,
        fabricId,
        occasionIds,
        lengthMeters,
        hasBlousePiece,
        blouseLengthMeters,
        careId,
        internalNotes,
        isFeatured);
  }
}
