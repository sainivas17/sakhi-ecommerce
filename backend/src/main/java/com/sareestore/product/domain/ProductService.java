package com.sareestore.product.domain;

import com.sareestore.audit.domain.AuditService;
import com.sareestore.product.persistence.ProductRepository;
import com.sareestore.product.persistence.ProductVariantRepository;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Saree designs as admins manage them (SPEC §7.3, Products). Every change is audit-logged. */
@Service
public class ProductService {

  static final String CREATED = "PRODUCT_CREATED";
  static final String UPDATED = "PRODUCT_UPDATED";

  private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "createdAt", "id");

  private final ProductRepository productRepository;
  private final ProductVariantRepository productVariantRepository;
  private final ProductLocks productLocks;
  private final CatalogueWrites catalogueWrites;
  private final TermChoices termChoices;
  private final PublishRules publishRules;
  private final AuditService auditService;

  ProductService(
      ProductRepository productRepository,
      ProductVariantRepository productVariantRepository,
      ProductLocks productLocks,
      CatalogueWrites catalogueWrites,
      TermChoices termChoices,
      PublishRules publishRules,
      AuditService auditService) {
    this.productRepository = productRepository;
    this.productVariantRepository = productVariantRepository;
    this.productLocks = productLocks;
    this.catalogueWrites = catalogueWrites;
    this.termChoices = termChoices;
    this.publishRules = publishRules;
    this.auditService = auditService;
  }

  @Transactional(readOnly = true)
  public Page<ProductWithVariants> list(ProductFilter filter, int page, int size) {
    Page<Product> products =
        productRepository.findAll(
            filter.toSpecification(), PageRequest.of(page, size, NEWEST_FIRST));
    Set<UUID> productIds =
        products.stream().map(Product::id).collect(Collectors.toUnmodifiableSet());
    if (productIds.isEmpty()) {
      return products.map(product -> new ProductWithVariants(product, List.of()));
    }
    // Loads the occasions into the products above, with one query for the whole page.
    productRepository.findWithOccasions(productIds);
    Map<UUID, List<ProductVariant>> variants =
        productVariantRepository.findWithColours(productIds).stream()
            .collect(Collectors.groupingBy(variant -> variant.product().id()));
    return products.map(product ->
        new ProductWithVariants(product, variants.getOrDefault(product.id(), List.of())));
  }

  @Transactional(readOnly = true)
  public ProductWithVariants get(UUID productId) {
    Product product =
        productRepository.findWithOccasions(Set.of(productId)).stream()
            .findFirst()
            .orElseThrow(ProductNotFoundException::new);
    return new ProductWithVariants(
        product, productVariantRepository.findWithColours(Set.of(productId)));
  }

  /** Adds a draft with a generated code and no variants yet. */
  @Transactional
  public ProductWithVariants create(UUID adminUserId, ProductDetails details) {
    details.requireValid();
    termChoices.requireValid(details, Set.of());
    Product product = productRepository.save(new Product(nextFreeCode(), details));
    catalogueWrites.flush();
    auditService.recordCreation(
        adminUserId, CREATED, AuditSnapshots.PRODUCT, product.id(), AuditSnapshots.of(product));
    return new ProductWithVariants(product, List.of());
  }

  /**
   * Changes the code and details. Until the first publish, the slug and the variant codes follow.
   *
   * @param version the version the admin started from
   * @throws StaleVersionException if the product changed since then
   * @throws ProductNotPublishableException if a published product would become incomplete
   */
  @Transactional
  public ProductWithVariants update(
      UUID adminUserId, UUID productId, String code, ProductDetails details, long version) {
    ProductWithVariants current = productLocks.lock(productId);
    Product product = current.product();
    if (product.version() != version) {
      throw new StaleVersionException();
    }
    details.requireValid();
    termChoices.requireValid(details, TermChoices.usedBy(product));
    Map<String, Object> before = AuditSnapshots.of(product);
    boolean codeChanges = !code.equals(product.code());
    if (codeChanges) {
      requireFreeCodes(code, current);
    }
    product.edit(code, details);
    if (codeChanges) {
      current.variants().forEach(ProductVariant::followProductCode);
    }
    publishRules.requireStillComplete(current);
    catalogueWrites.flush();
    Map<String, Object> after = AuditSnapshots.of(product);
    if (!after.equals(before)) {
      auditService.recordChange(
          adminUserId, UPDATED, AuditSnapshots.PRODUCT, productId, before, after);
    }
    return current;
  }

  private void requireFreeCodes(String newCode, ProductWithVariants current) {
    if (productRepository.existsByCode(newCode)) {
      throw CodeInUseException.of(newCode);
    }
    Set<String> variantCodes =
        current.variants().stream()
            .map(variant -> ProductVariant.codeFor(newCode, variant.colourKey()))
            .collect(Collectors.toUnmodifiableSet());
    productVariantRepository.findCodesOfOtherProducts(variantCodes, current.product().id()).stream()
        .findFirst()
        .ifPresent(taken -> {
          throw CodeInUseException.of(taken);
        });
  }

  /** Skips numbers whose code an admin already typed for another product. */
  private String nextFreeCode() {
    String code;
    do {
      code = "SR-%04d".formatted(productRepository.nextCodeNumber());
    } while (productRepository.existsByCode(code));
    return code;
  }
}
