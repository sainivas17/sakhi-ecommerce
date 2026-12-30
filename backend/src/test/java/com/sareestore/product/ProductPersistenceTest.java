package com.sareestore.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sareestore.product.domain.ColourPart;
import com.sareestore.product.domain.Product;
import com.sareestore.product.domain.ProductDetails;
import com.sareestore.product.domain.ProductVariant;
import com.sareestore.product.domain.VariantColour;
import com.sareestore.product.domain.VariantColours;
import com.sareestore.product.domain.VariantPricing;
import com.sareestore.product.domain.Visibility;
import com.sareestore.product.persistence.ProductRepository;
import com.sareestore.product.persistence.ProductVariantRepository;
import com.sareestore.support.AbstractPersistenceTest;
import com.sareestore.support.CatalogueRows;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

class ProductPersistenceTest extends AbstractPersistenceTest {

  private final ProductRepository productRepository;
  private final ProductVariantRepository productVariantRepository;
  private final CatalogueRows rows;

  @Autowired
  ProductPersistenceTest(
      EntityManager entityManager,
      ProductRepository productRepository,
      ProductVariantRepository productVariantRepository,
      JdbcTemplate jdbcTemplate) {
    super(entityManager);
    this.productRepository = productRepository;
    this.productVariantRepository = productVariantRepository;
    this.rows = new CatalogueRows(jdbcTemplate);
  }

  @Test
  void product_whenSaved_isReloadedAsADraftWithItsDetails() {
    ProductDetails details = details("Temple Border");
    Product saved = productRepository.save(new Product("SR-1", details));
    flushAndClear();

    Product reloaded = productRepository.findById(saved.id()).orElseThrow();

    assertThat(reloaded.code()).isEqualTo("SR-1");
    assertThat(reloaded.slug()).isEqualTo("temple-border-sr-1");
    assertThat(reloaded.visibility()).isEqualTo(Visibility.DRAFT);
    assertThat(reloaded.publishedAt()).isNull();
    assertThat(reloaded.soldOutAt()).isNull();
    assertThat(detailsOf(reloaded)).isEqualTo(details);
  }

  @Test
  void edit_replacesTheStoredOccasions() {
    Product saved = productRepository.save(new Product("SR-1", details("Before")));
    flushAndClear();
    ProductDetails changed = details("After");

    productRepository.findById(saved.id()).orElseThrow().edit("SR-1", changed);
    flushAndClear();

    Product reloaded = productRepository.findById(saved.id()).orElseThrow();
    assertThat(detailsOf(reloaded)).isEqualTo(changed);
  }

  @Test
  void edit_whenNothingChanged_keepsTheVersion() {
    ProductDetails details = details("Temple Border");
    Product saved = productRepository.save(new Product("SR-1", details));
    flushAndClear();
    Product loaded = productRepository.findById(saved.id()).orElseThrow();
    long versionBefore = loaded.version();

    loaded.edit("SR-1", details);
    flushAndClear();

    assertThat(productRepository.findById(saved.id()).orElseThrow().version())
        .isEqualTo(versionBefore);
  }

  @Test
  void product_whenSavedFromAStaleCopy_isRejected() {
    Product saved = productRepository.save(new Product("SR-1", details("Original")));
    flushAndClear();
    Product stale = productRepository.findById(saved.id()).orElseThrow();
    stale.occasionIds();
    entityManager.clear();
    productRepository.findById(saved.id()).orElseThrow().edit("SR-1", details("First edit"));
    flushAndClear();

    assertThatThrownBy(() -> productRepository.save(stale))
        .isInstanceOf(OptimisticLockingFailureException.class);
  }

  @Test
  void variant_whenSaved_isReloadedActiveWithItsPriceAndNoStock() {
    Product product = productRepository.save(new Product("SR-1", details("Temple")));
    VariantColours colours =
        new VariantColours(
            List.of(
                new VariantColour(colourId("red"), ColourPart.BODY, "#D98880"),
                new VariantColour(colourId("gold"), null, null)),
            "red_gold");
    VariantPricing onSale =
        new VariantPricing(
            1_850_000,
            1_600_000L,
            termId("SALE_LABEL", "festive-offer"),
            Instant.parse("2027-01-01T00:00:00Z"),
            Instant.parse("2027-02-01T00:00:00Z"));
    ProductVariant saved =
        productVariantRepository.save(new ProductVariant(product, colours, onSale, 2));
    flushAndClear();

    ProductVariant reloaded = productVariantRepository.findById(saved.id()).orElseThrow();

    assertThat(reloaded.product().id()).isEqualTo(product.id());
    assertThat(reloaded.colours()).isEqualTo(colours.colours());
    assertThat(reloaded.colourKey()).isEqualTo("red_gold");
    assertThat(reloaded.code()).isEqualTo("SR-1-RED-GOLD");
    assertThat(reloaded.pricing()).isEqualTo(onSale);
    assertThat(reloaded.stockOnHand()).isZero();
    assertThat(reloaded.stockReserved()).isZero();
    assertThat(reloaded.isActive()).isTrue();
    assertThat(reloaded.sortOrder()).isEqualTo(2);
  }

  @Test
  void variant_whenSavedFromAStaleCopy_isRejected() {
    Product product = productRepository.save(new Product("SR-1", details("Temple")));
    ProductVariant saved =
        productVariantRepository.save(
            new ProductVariant(
                product,
                new VariantColours(List.of(new VariantColour(colourId("red"), null, null)), "red"),
                VariantPricing.withoutSale(100),
                1));
    flushAndClear();
    ProductVariant stale = productVariantRepository.findById(saved.id()).orElseThrow();
    entityManager.clear();
    productVariantRepository
        .findById(saved.id())
        .orElseThrow()
        .changePricing(VariantPricing.withoutSale(200));
    flushAndClear();
    assertThat(productVariantRepository.findById(saved.id()).orElseThrow().version())
        .isGreaterThan(stale.version());

    assertThatThrownBy(() -> productVariantRepository.save(stale))
        .isInstanceOf(OptimisticLockingFailureException.class);
  }

  /** Details that point at freshly saved terms, so every call gives different ids. */
  private ProductDetails details(String name) {
    String suffix = name.toLowerCase(Locale.ROOT).replace(' ', '-');
    return new ProductDetails(
        name,
        "Woven silk",
        termId("CATEGORY", suffix),
        termId("FABRIC", suffix),
        Set.of(termId("OCCASION", suffix + "-one"), termId("OCCASION", suffix + "-two")),
        new BigDecimal("6.20"),
        true,
        new BigDecimal("0.80"),
        termId("CARE", suffix),
        "Bought in Kanchipuram",
        true);
  }

  private static ProductDetails detailsOf(Product product) {
    return new ProductDetails(
        product.name(),
        product.description(),
        product.categoryId(),
        product.fabricId(),
        product.occasionIds(),
        product.lengthMeters(),
        product.hasBlousePiece(),
        product.blouseLengthMeters(),
        product.careId(),
        product.internalNotes(),
        product.isFeatured());
  }

  private UUID termId(String type, String slug) {
    return rows.insertTerm(type, slug, null);
  }

  private UUID colourId(String slug) {
    return rows.insertTerm("COLOUR", slug, "#B3202A");
  }
}
