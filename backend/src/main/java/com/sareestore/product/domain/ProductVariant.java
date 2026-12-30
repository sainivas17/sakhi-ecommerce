package com.sareestore.product.domain;

import com.sareestore.common.entity.BaseEntity;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Version;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.hibernate.annotations.ListIndexBase;
import org.hibernate.annotations.OptimisticLock;

/**
 * One colour version of a design: 1 to 5 colours in order, with its own code, price and stock.
 *
 * <p>The stock counters have no setters: only {@link InventoryService} may change them, under a row
 * lock (SPEC §5.3). They do not raise the version, so a sale does not make an open edit fail.
 */
@Entity
public class ProductVariant extends BaseEntity {

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "product_id")
  private Product product;

  /** The first is the main colour. */
  @ElementCollection(fetch = FetchType.LAZY)
  @CollectionTable(name = "product_variant_colour", joinColumns = @JoinColumn(name = "variant_id"))
  @OrderColumn(name = "position")
  @ListIndexBase(1)
  private List<VariantColour> colours;

  private String colourKey;

  private String code;

  @Embedded private VariantPricing pricing;

  @OptimisticLock(excluded = true)
  private int stockOnHand;

  @OptimisticLock(excluded = true)
  private int stockReserved;

  @Column(name = "is_active")
  private boolean active;

  /** Not part of an ordinary edit, so moving a colour does not make an open edit fail. */
  @OptimisticLock(excluded = true)
  private int sortOrder;

  @Version private long version;

  /** For JPA. */
  protected ProductVariant() {}

  /** A new variant is active and starts with no stock. */
  public ProductVariant(
      Product product, VariantColours colours, VariantPricing pricing, int sortOrder) {
    this.product = product;
    this.colours = new ArrayList<>(colours.colours());
    this.colourKey = colours.key();
    this.code = codeFor(product.code(), colourKey);
    this.pricing = pricing;
    this.active = true;
    this.sortOrder = sortOrder;
  }

  /** The product code plus the colours, joined with hyphens because staff read it aloud. */
  static String codeFor(String productCode, String colourKey) {
    String colours = colourKey.replace(VariantColours.KEY_SEPARATOR, "-").toUpperCase(Locale.ROOT);
    return productCode + "-" + colours;
  }

  /**
   * Also changes the key and code, which are made from the list colours. Parts and shades are in
   * neither, so those can always change.
   *
   * @throws FixedAfterPublishException if the list colours or their order differ and the product
   *     was ever published
   */
  void changeColours(VariantColours newColours) {
    if (newColours.colours().equals(colours)) {
      return;
    }
    if (!newColours.termIds().equals(colourIds())) {
      if (product.wasPublished()) {
        throw FixedAfterPublishException.variantColours();
      }
      colourKey = newColours.key();
      code = codeFor(product.code(), colourKey);
    }
    // A new list, not an edited one: the old rows are then deleted before the new ones are
    // inserted, so swapping two colours or their parts never breaks a unique rule halfway.
    colours = new ArrayList<>(newColours.colours());
  }

  /** Called when the product gets another code, which only happens before the first publish. */
  void followProductCode() {
    code = codeFor(product.code(), colourKey);
  }

  public void changePricing(VariantPricing newPricing) {
    pricing = newPricing;
  }

  void activate() {
    active = true;
  }

  /**
   * Hides it from shoppers.
   *
   * @throws PiecesHeldException if pieces are held for reservations
   */
  void deactivate() {
    if (active) {
      requireNoPiecesHeld();
    }
    active = false;
  }

  void requireNoPiecesHeld() {
    if (stockReserved > 0) {
      throw new PiecesHeldException();
    }
  }

  /**
   * Only for {@link InventoryService}.
   *
   * @param delta pieces added, or removed when negative
   * @throws InsufficientStockException if fewer pieces would be left than are held
   */
  void changePiecesOnHand(int delta) {
    int changed = Math.addExact(stockOnHand, delta);
    if (changed < stockReserved) {
      throw new InsufficientStockException(stockOnHand, stockReserved);
    }
    stockOnHand = changed;
  }

  public Availability availability() {
    return Availability.ofPieces(stockOnHand, stockReserved);
  }

  /** Variants are listed from the lowest position up. */
  void moveTo(int position) {
    sortOrder = position;
  }

  public Product product() {
    return product;
  }

  public List<VariantColour> colours() {
    return List.copyOf(colours);
  }

  /** The list colours, in order. One that is both body and border is in it twice. */
  public List<UUID> colourIds() {
    return colours.stream().map(VariantColour::termId).toList();
  }

  public String colourKey() {
    return colourKey;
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

  /** Pieces on hand that are not held. */
  public int stockFree() {
    return stockOnHand - stockReserved;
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
