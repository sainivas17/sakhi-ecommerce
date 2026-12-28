package com.sareestore.product.api;

import com.sareestore.product.domain.StockAdjustment;
import com.sareestore.product.domain.StockReason;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record AdjustStockRequest(
    @Schema(description = "Pieces to add, or to remove when negative. Not zero")
        @NotNull
        @Min(-StockAdjustment.MAX_PIECES)
        @Max(StockAdjustment.MAX_PIECES)
        Integer delta,
    @NotNull StockReason reason,
    @Size(max = StockAdjustment.MAX_NOTE_LENGTH) String note,
    @Schema(description = "The stockOnHand shown to the admin. A different count is a conflict")
        @NotNull
        @PositiveOrZero
        Integer expectedStockOnHand) {

  StockAdjustment toAdjustment() {
    return new StockAdjustment(delta, reason, note, expectedStockOnHand);
  }
}
