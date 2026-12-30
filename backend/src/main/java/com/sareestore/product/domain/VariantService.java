package com.sareestore.product.domain;

import com.sareestore.audit.domain.AuditService;
import com.sareestore.common.error.InvalidFieldException;
import com.sareestore.media.domain.ImageService;
import com.sareestore.product.persistence.ProductVariantRepository;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The colours of a saree (SPEC §7.3, Colours and stock). Every change is audit-logged. */
@Service
public class VariantService {

  static final String ADDED = "VARIANT_ADDED";
  static final String UPDATED = "VARIANT_UPDATED";
  static final String DELETED = "VARIANT_DELETED";
  static final String REORDERED = "VARIANTS_REORDERED";
  static final String PRICING_CHANGED = "PRODUCT_PRICING_CHANGED";

  private final ProductVariantRepository productVariantRepository;
  private final ProductLocks productLocks;
  private final CatalogueWrites catalogueWrites;
  private final TermChoices termChoices;
  private final ImageService imageService;
  private final PublishRules publishRules;
  private final InventoryService inventoryService;
  private final AuditService auditService;

  VariantService(
      ProductVariantRepository productVariantRepository,
      ProductLocks productLocks,
      CatalogueWrites catalogueWrites,
      TermChoices termChoices,
      ImageService imageService,
      PublishRules publishRules,
      InventoryService inventoryService,
      AuditService auditService) {
    this.productVariantRepository = productVariantRepository;
    this.productLocks = productLocks;
    this.catalogueWrites = catalogueWrites;
    this.termChoices = termChoices;
    this.imageService = imageService;
    this.publishRules = publishRules;
    this.inventoryService = inventoryService;
    this.auditService = auditService;
  }

  /**
   * Adds a variant after the others. On a published product it is turned off, because shoppers
   * would see a colour without photos.
   */
  @Transactional
  public ProductVariant add(
      UUID adminUserId,
      UUID productId,
      List<VariantColour> chosenColours,
      VariantPricing pricing,
      int initialQuantity) {
    ProductWithVariants current = productLocks.lock(productId);
    requireValidPricing(pricing, current);
    VariantColours colours = termChoices.colours(chosenColours, Set.of());
    requireNewColours(colours, current.variants());
    requireFreeCode(ProductVariant.codeFor(current.product().code(), colours.key()));
    ProductVariant variant =
        new ProductVariant(current.product(), colours, pricing, nextPosition(current));
    if (current.product().isPublished()) {
      variant.deactivate();
    }
    inventoryService.stockNewVariant(variant, initialQuantity);
    productVariantRepository.save(variant);
    inventoryService.recordSoldOutTime(current.with(variant));
    catalogueWrites.flush();
    auditService.recordCreation(
        adminUserId,
        ADDED,
        AuditSnapshots.VARIANT,
        variant.id(),
        AuditSnapshots.withStock(variant));
    return variant;
  }

  /**
   * Changes the price, whether it is active, the parts and shades and, until the first publish, the
   * colours. Never stock.
   *
   * @throws StaleVersionException if the variant changed since the admin loaded it
   * @throws FixedAfterPublishException if the colours change after the first publish
   * @throws PiecesHeldException if it is turned off while pieces are held
   * @throws ProductNotPublishableException if a published product would become incomplete
   */
  @Transactional
  public ProductVariant update(UUID adminUserId, UUID variantId, VariantEdit edit) {
    ProductWithVariants current = productLocks.lockByVariant(variantId);
    ProductVariant variant = current.variant(variantId);
    if (variant.version() != edit.version()) {
      throw new StaleVersionException();
    }
    requireValidPricing(edit.pricing(), current);
    Map<String, Object> before = AuditSnapshots.of(variant);
    edit.colours().ifPresent(chosenColours -> changeColours(variant, chosenColours, current));
    variant.changePricing(edit.pricing());
    if (edit.active()) {
      variant.activate();
    } else {
      variant.deactivate();
    }
    publishRules.requireStillComplete(current);
    inventoryService.recordSoldOutTime(current);
    catalogueWrites.flush();
    Map<String, Object> after = AuditSnapshots.of(variant);
    if (!after.equals(before)) {
      auditService.recordChange(
          adminUserId, UPDATED, AuditSnapshots.VARIANT, variantId, before, after);
    }
    return variant;
  }

  /**
   * Puts the variants of a product in the given order.
   *
   * @throws InvalidFieldException if {@code variantIds} is not every variant exactly once
   */
  @Transactional
  public void reorder(UUID adminUserId, UUID productId, List<UUID> variantIds) {
    ProductWithVariants current = productLocks.lock(productId);
    List<UUID> before = current.variants().stream().map(ProductVariant::id).toList();
    if (variantIds.size() != before.size()
        || !new HashSet<>(variantIds).equals(Set.copyOf(before))) {
      throw new InvalidFieldException(
          "variantIds", "must hold every colour of this saree exactly once");
    }
    if (variantIds.equals(before)) {
      return;
    }
    int position = 1;
    for (UUID variantId : variantIds) {
      current.variant(variantId).moveTo(position);
      position++;
    }
    auditService.recordChange(
        adminUserId,
        REORDERED,
        AuditSnapshots.PRODUCT,
        productId,
        AuditSnapshots.orderOf(before),
        AuditSnapshots.orderOf(variantIds));
  }

  /**
   * Gives every variant of a product the same price. Every version rises, also of a variant that
   * already had this price, so an edit someone has open on any of them cannot undo it.
   */
  @Transactional
  public ProductWithVariants changePricing(
      UUID adminUserId, UUID productId, VariantPricing pricing) {
    ProductWithVariants current = productLocks.lock(productId);
    requireValidPricing(pricing, current);
    Map<String, Object> before = AuditSnapshots.pricesOf(current.variants());
    for (ProductVariant variant : current.variants()) {
      if (variant.pricing().equals(pricing)) {
        productVariantRepository.raiseVersion(variant);
      } else {
        variant.changePricing(pricing);
      }
    }
    catalogueWrites.flush();
    auditService.recordChange(
        adminUserId,
        PRICING_CHANGED,
        AuditSnapshots.PRODUCT,
        productId,
        before,
        AuditSnapshots.pricesOf(current.variants()));
    return current;
  }

  /**
   * Deletes a variant and its images.
   *
   * @throws PiecesHeldException if pieces are held for reservations
   * @throws ProductNotPublishableException if a published product would become incomplete
   */
  @Transactional
  public void delete(UUID adminUserId, UUID variantId) {
    ProductWithVariants current = productLocks.lockByVariant(variantId);
    ProductVariant variant = current.variant(variantId);
    variant.requireNoPiecesHeld();
    ProductWithVariants remaining = current.without(variant);
    publishRules.requireStillComplete(remaining);
    Map<String, Object> before = AuditSnapshots.withStock(variant);
    imageService.deleteAllOfVariant(variantId);
    productVariantRepository.delete(variant);
    inventoryService.recordSoldOutTime(remaining);
    catalogueWrites.flush();
    auditService.recordDeletion(adminUserId, DELETED, AuditSnapshots.VARIANT, variantId, before);
  }

  private void changeColours(
      ProductVariant variant, List<VariantColour> chosenColours, ProductWithVariants current) {
    VariantColours colours = termChoices.colours(chosenColours, Set.copyOf(variant.colourIds()));
    requireNewColours(colours, current.without(variant).variants());
    String newCode = ProductVariant.codeFor(current.product().code(), colours.key());
    if (!newCode.equals(variant.code())) {
      requireFreeCode(newCode);
    }
    variant.changeColours(colours);
  }

  private void requireValidPricing(VariantPricing pricing, ProductWithVariants current) {
    pricing.requireValid();
    termChoices.requireValid(pricing, TermChoices.saleLabelsUsedBy(current.variants()));
  }

  private static void requireNewColours(VariantColours colours, List<ProductVariant> others) {
    others.stream()
        .filter(other -> other.colourKey().equals(colours.key()))
        .findFirst()
        .ifPresent(existing -> {
          throw new DuplicateColoursException(existing.code());
        });
  }

  private void requireFreeCode(String code) {
    if (productVariantRepository.existsByCode(code)) {
      throw CodeInUseException.of(code);
    }
  }

  private static int nextPosition(ProductWithVariants current) {
    return current.variants().stream().mapToInt(ProductVariant::sortOrder).max().orElse(0) + 1;
  }
}
