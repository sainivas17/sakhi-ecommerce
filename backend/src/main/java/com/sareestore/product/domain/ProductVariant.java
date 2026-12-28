package com.sareestore.product.domain;

import com.sareestore.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Version;
import java.util.UUID;

/**
 * One colour of a design, with its own code, price and stock.
 *
 * <p>The stock counters have no setters: only {@code InventoryService} (slice 1.4) may change them,
 * under a row lock (SPEC §5.1).
 */
@Entity
public class ProductVariant extends BaseEntity {

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "product_id")
  private Product product;

  private UUID colourId;

  private String code;

  @Embedded private VariantPricing pricing;

  private int stockOnHand;

  private int stockReserved;

  @Column(name = "is_active")
  private boolean active;

  private int sortOrder;

  @Version private long version;

  /** For JPA. */
  protected ProductVariant() {}

  /** A new colour is active and starts with no stock. */
  public ProductVariant(
      Product product, UUID colourId, String code, VariantPricing pricing, int sortOrder) {
    this.product = product;
    this.colourId = colourId;
    this.code = code;
    this.pricing = pricing;
    this.active = true;
    this.sortOrder = sortOrder;
  }

  public void changePricing(VariantPricing newPricing) {
    pricing = newPricing;
  }

  public Product product() {
    return product;
  }

  public UUID colourId() {
    return colourId;
  }

  public String code() {
    return code;
  }

  public VariantPricing pricing() {
    return pricing;
  }

  public int stockOnHand() {
    return stockOnHand;
  }

  public int stockReserved() {
    return stockReserved;
  }

  public boolean isActive() {
    return active;
  }

  public int sortOrder() {
    return sortOrder;
  }

  public long version() {
    return version;
  }
}
