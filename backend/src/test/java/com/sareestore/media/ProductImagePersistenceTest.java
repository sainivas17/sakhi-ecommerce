package com.sareestore.media;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sareestore.media.domain.ImageLabel;
import com.sareestore.media.domain.ProductImage;
import com.sareestore.media.domain.StoredFile;
import com.sareestore.media.persistence.ProductImageRepository;
import com.sareestore.support.AbstractPersistenceTest;
import com.sareestore.support.CatalogueRows;
import jakarta.persistence.EntityManager;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

class ProductImagePersistenceTest extends AbstractPersistenceTest {

  private final ProductImageRepository productImageRepository;
  private final JdbcTemplate jdbcTemplate;

  @Autowired
  ProductImagePersistenceTest(
      EntityManager entityManager,
      ProductImageRepository productImageRepository,
      JdbcTemplate jdbcTemplate) {
    super(entityManager);
    this.productImageRepository = productImageRepository;
    this.jdbcTemplate = jdbcTemplate;
  }

  @Test
  void image_whenMadePrimary_isReloadedAsPrimaryWithItsFile() {
    UUID variantId = new CatalogueRows(jdbcTemplate).insertVariant();
    StoredFile file = new StoredFile("products/red.jpg", 1200, 1600, 250_000, "image/jpeg");
    ProductImage image = new ProductImage(variantId, file, "Red silk saree", ImageLabel.PALLU, 3);
    image.makePrimary();
    ProductImage saved = productImageRepository.save(image);
    flushAndClear();

    ProductImage reloaded = productImageRepository.findById(saved.id()).orElseThrow();

    assertThat(reloaded.variantId()).isEqualTo(variantId);
    assertThat(reloaded.file()).isEqualTo(file);
    assertThat(reloaded.altText()).isEqualTo("Red silk saree");
    assertThat(reloaded.label()).isEqualTo(ImageLabel.PALLU);
    assertThat(reloaded.sortOrder()).isEqualTo(3);
    assertThat(reloaded.isPrimary()).isTrue();
  }

  @Test
  void storageKey_whenAlreadyUsed_isRejectedByTheDatabase() {
    UUID variantId = new CatalogueRows(jdbcTemplate).insertVariant();
    StoredFile file = new StoredFile("images/one", 1200, 1600, 250_000, "image/jpeg");
    productImageRepository.save(new ProductImage(variantId, file, "First", null, 1));
    productImageRepository.flush();
    productImageRepository.save(new ProductImage(variantId, file, "Second", null, 2));

    assertThatThrownBy(productImageRepository::flush)
        .isInstanceOf(DataIntegrityViolationException.class)
        .hasMessageContaining("product_image_storage_key_key");
  }
}
