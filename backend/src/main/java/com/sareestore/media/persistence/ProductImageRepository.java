package com.sareestore.media.persistence;

import com.sareestore.media.domain.ProductImage;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface ProductImageRepository extends Repository<ProductImage, UUID> {

  ProductImage save(ProductImage entity);

  Optional<ProductImage> findById(UUID id);

  @Modifying
  @Query("delete from ProductImage image where image.variantId = :variantId")
  void deleteByVariantId(UUID variantId);
}
