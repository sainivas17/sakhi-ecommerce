package com.sareestore.product.domain;

import com.sareestore.common.entity.BaseEntity;
import com.sareestore.common.text.Slugs;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.hibernate.annotations.OptimisticLock;

/** One saree design. Price, stock and photos belong to its colours, see {@link ProductVariant}. */
@Entity
public class Product extends BaseEntity {

  public static final int MAX_CODE_LENGTH = 40;
  public static final int MAX_NAME_LENGTH = 200;
  public static final int MAX_TEXT_LENGTH = 5000;
  public static final int MAX_OCCASIONS = 50;
  public static final int LENGTH_WHOLE_DIGITS = 2;
  public static final int LENGTH_DECIMALS = 2;

  private String code;

  private String slug;

  private String name;

  private String description;

  private UUID categoryId;

  private UUID fabricId;

  @ElementCollection(fetch = FetchType.LAZY)
  @CollectionTable(name = "product_term", joinColumns = @JoinColumn(name = "product_id"))
  @Column(name = "term_id")
  private Set<UUID> occasionIds;

  private BigDecimal lengthMeters;

  private boolean hasBlousePiece;

  private BigDecimal blouseLengthMeters;

  private UUID careId;

  @Enumerated(EnumType.STRING)
  private Visibility visibility;

  @Column(name = "is_featured")
  private boolean featured;

  private Instant publishedAt;

  /** Follows from stock, so it does not make an open edit of the product fail. */
  @OptimisticLock(excluded = true)
  private Instant soldOutAt;

  private String internalNotes;

  @Version private long version;

  /** For JPA. */
  protected Product() {}

  /** A new product is a draft. Its slug is made from the name and code. */
  public Product(String code, ProductDetails details) {
    this.code = code;
    this.visibility = Visibility.DRAFT;
    this.occasionIds = new HashSet<>();
    apply(details);
    this.slug = slugFor(name, code);
  }

  /**
   * Until the first publish the slug follows the name and code. After it, links and codes are in
   * use, so both stay as they are.
   *
   * @throws FixedAfterPublishException if the code differs and the product was ever published
   */
  public void edit(String newCode, ProductDetails details) {
    if (wasPublished() && !newCode.equals(code)) {
      throw FixedAfterPublishException.productCode();
    }
    apply(details);
    if (!wasPublished()) {
      code = newCode;
      slug = slugFor(name, code);
    }
  }

  /** The first publish fixes the code and slug, and its time is kept from then on. */
  void publish(Instant now) {
    if (!wasPublished()) {
      publishedAt = now;
      if (soldOutAt != null) {
        // Shoppers see a sold-out product for some days, counted from when they first can.
        soldOutAt = now;
      }
    }
    visibility = Visibility.PUBLISHED;
  }

  void unpublish() {
    visibility = Visibility.DRAFT;
  }

  void archive() {
    visibility = Visibility.ARCHIVED;
  }

  /** Keeps the time it sold out until stock returns. */
  void recordAvailability(Availability availability, Instant now) {
    if (availability != Availability.SOLD_OUT) {
      soldOutAt = null;
    } else if (soldOutAt == null) {
      soldOutAt = now;
    }
  }

  public boolean isPublished() {
    return visibility == Visibility.PUBLISHED;
  }

  /** Whether it was ever published, even if it is a draft or archived now. */
  public boolean wasPublished() {
    return publishedAt != null;
  }

  private static String slugFor(String name, String code) {
    return Slugs.from(name + " " + code);
  }

  private void apply(ProductDetails details) {
    name = details.name();
    description = details.description();
    categoryId = details.categoryId();
    fabricId = details.fabricId();
    // Not clear(): that marks an unchanged set as changed and raises the version for nothing.
    occasionIds.retainAll(details.occasionIds());
    occasionIds.addAll(details.occasionIds());
    lengthMeters = details.lengthMeters();
    hasBlousePiece = details.hasBlousePiece();
    blouseLengthMeters = details.blouseLengthMeters();
    careId = details.careId();
    internalNotes = details.internalNotes();
    featured = details.featured();
  }

  public Set<UUID> occasionIds() {
    return Set.copyOf(occasionIds);
  }

  public String code() {
    return code;
  }

  public String slug() {
    return slug;
  }

  public String name() {
    return name;
  }

  public String description() {
    return description;
  }

  public UUID categoryId() {
    return categoryId;
  }

  public UUID fabricId() {
    return fabricId;
  }

  public BigDecimal lengthMeters() {
    return lengthMeters;
  }

  public boolean hasBlousePiece() {
    return hasBlousePiece;
  }

  public BigDecimal blouseLengthMeters() {
    return blouseLengthMeters;
  }

  public UUID careId() {
    return careId;
  }

  public Visibility visibility() {
    return visibility;
  }

  public boolean isFeatured() {
    return featured;
  }

  public Instant publishedAt() {
    return publishedAt;
  }

  public Instant soldOutAt() {
    return soldOutAt;
  }

  public String internalNotes() {
    return internalNotes;
  }

  public long version() {
    return version;
  }
}
