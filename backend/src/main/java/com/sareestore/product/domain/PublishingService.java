package com.sareestore.product.domain;

import com.sareestore.audit.domain.AuditService;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Moves products between draft, published and archived (SPEC §5.1). Asking for the state a product
 * already has changes nothing.
 */
@Service
public class PublishingService {

  static final String PUBLISHED = "PRODUCT_PUBLISHED";
  static final String UNPUBLISHED = "PRODUCT_UNPUBLISHED";
  static final String ARCHIVED = "PRODUCT_ARCHIVED";

  private final ProductLocks productLocks;
  private final PublishRules publishRules;
  private final CatalogueWrites catalogueWrites;
  private final AuditService auditService;
  private final Clock clock;

  PublishingService(
      ProductLocks productLocks,
      PublishRules publishRules,
      CatalogueWrites catalogueWrites,
      AuditService auditService,
      Clock clock) {
    this.productLocks = productLocks;
    this.publishRules = publishRules;
    this.catalogueWrites = catalogueWrites;
    this.auditService = auditService;
    this.clock = clock;
  }

  /**
   * Shows a draft or archived product to shoppers.
   *
   * @throws ProductNotPublishableException listing everything that is missing
   */
  @Transactional
  public ProductWithVariants publish(UUID adminUserId, UUID productId) {
    ProductWithVariants current = productLocks.lock(productId);
    publishRules.requireComplete(current);
    change(adminUserId, PUBLISHED, current, product -> product.publish(Instant.now(clock)));
    return current;
  }

  /** Makes a published or archived product a draft. */
  @Transactional
  public ProductWithVariants unpublish(UUID adminUserId, UUID productId) {
    ProductWithVariants current = productLocks.lock(productId);
    change(adminUserId, UNPUBLISHED, current, Product::unpublish);
    return current;
  }

  @Transactional
  public ProductWithVariants archive(UUID adminUserId, UUID productId) {
    ProductWithVariants current = productLocks.lock(productId);
    change(adminUserId, ARCHIVED, current, Product::archive);
    return current;
  }

  private void change(
      UUID adminUserId, String action, ProductWithVariants current, Consumer<Product> transition) {
    Product product = current.product();
    Map<String, Object> before = AuditSnapshots.of(product);
    transition.accept(product);
    Map<String, Object> after = AuditSnapshots.of(product);
    if (after.equals(before)) {
      return;
    }
    catalogueWrites.flush();
    auditService.recordChange(
        adminUserId, action, AuditSnapshots.PRODUCT, product.id(), before, after);
  }
}
