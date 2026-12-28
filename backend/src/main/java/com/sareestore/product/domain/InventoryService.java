package com.sareestore.product.domain;

import com.sareestore.audit.domain.AuditService;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * The only code that changes the stock counters (SPEC §5.3). Every change locks the product row and
 * then the variant rows, so that changes to two colours at once cannot miss each other when working
 * out whether the product is sold out.
 */
@Service
public class InventoryService {

  static final String ADJUSTED = "STOCK_ADJUSTED";

  private final ProductLocks productLocks;
  private final AuditService auditService;
  private final Clock clock;

  InventoryService(ProductLocks productLocks, AuditService auditService, Clock clock) {
    this.productLocks = productLocks;
    this.auditService = auditService;
    this.clock = clock;
  }

  /**
   * Adds or removes pieces on hand.
   *
   * @throws StockCountChangedException if the count is not the one the admin saw
   * @throws InsufficientStockException if fewer pieces would be left than are held
   */
  @Transactional
  public ProductVariant adjustStock(UUID adminUserId, UUID variantId, StockAdjustment adjustment) {
    ProductWithVariants current = productLocks.lockByVariant(variantId);
    ProductVariant variant = current.variant(variantId);
    int before = variant.stockOnHand();
    if (before != adjustment.expectedStockOnHand()) {
      throw new StockCountChangedException(before);
    }
    variant.changePiecesOnHand(adjustment.delta());
    recordSoldOutTime(current);
    auditService.recordChange(
        adminUserId,
        ADJUSTED,
        AuditSnapshots.VARIANT,
        variantId,
        AuditSnapshots.stockOf(before),
        AuditSnapshots.adjusted(variant.stockOnHand(), adjustment));
    return variant;
  }

  /** The pieces a variant starts with. Called in the transaction that creates it. */
  @Transactional(propagation = Propagation.MANDATORY)
  public void stockNewVariant(ProductVariant variant, int quantity) {
    variant.changePiecesOnHand(quantity);
  }

  /**
   * Notes when a product sold out, or that it is back. Called under the product lock, after any
   * change to its stock or to which variants are active.
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public void recordSoldOutTime(ProductWithVariants saree) {
    saree.product().recordAvailability(saree.availability(), Instant.now(clock));
  }
}
