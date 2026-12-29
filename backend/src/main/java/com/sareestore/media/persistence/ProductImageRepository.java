package com.sareestore.media.persistence;

import com.sareestore.media.domain.ProductImage;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface ProductImageRepository extends Repository<ProductImage, UUID> {

  ProductImage save(ProductImage entity);

  Optional<ProductImage> findById(UUID id);

  @Query(
      """
      select distinct image.variantId from ProductImage image
      where image.variantId in :variantIds and trim(image.altText) <> ''
      """)
  Set<UUID> findVariantsWithAltText(Collection<UUID> variantIds);

  @Query(
      """
      select image from ProductImage image
      where image.variantId in :variantIds
      order by image.primary desc, image.sortOrder, image.id
      """)
  List<ProductImage> findInDisplayOrder(Collection<UUID> variantIds);

  @Modifying
  @Query("delete from ProductImage image where image.variantId = :variantId")
  void deleteByVariantId(UUID variantId);
}
