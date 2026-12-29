package com.sareestore.product.persistence;

import com.sareestore.product.domain.ProductVariant;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface ProductVariantRepository
    extends Repository<ProductVariant, UUID>, VariantVersions {

  ProductVariant save(ProductVariant entity);

  void delete(ProductVariant entity);

  Optional<ProductVariant> findById(UUID id);

  boolean existsByCode(String code);

  /** Reads only the id, so the variant itself is first loaded under the lock. */
  @Query("select variant.product.id from ProductVariant variant where variant.id = :variantId")
  Optional<UUID> findProductId(UUID variantId);

  /** In display order, with the colours loaded. */
  @Query(
      """
      select distinct variant from ProductVariant variant
      left join fetch variant.colourIds
      where variant.product.id in :productIds
      order by variant.sortOrder, variant.id
      """)
  List<ProductVariant> findWithColours(Collection<UUID> productIds);

  /** Like {@link #findWithColours}, without the variants that are turned off. */
  @Query(
      """
      select distinct variant from ProductVariant variant
      left join fetch variant.colourIds
      where variant.product.id in :productIds and variant.active
      order by variant.sortOrder, variant.id
      """)
  List<ProductVariant> findActiveWithColours(Collection<UUID> productIds);

  /** Those of the given variants that shoppers can see, with their products loaded. */
  @Query(
      """
      select variant from ProductVariant variant
      join fetch variant.product product
      where variant.id in :ids and variant.active and product.visibility = Visibility.PUBLISHED
      """)
  List<ProductVariant> findVisible(Collection<UUID> ids);

  @Query(
      """
      select variant.code from ProductVariant variant
      where variant.code in :codes and variant.product.id <> :productId
      order by variant.code
      """)
  List<String> findCodesOfOtherProducts(Collection<String> codes, UUID productId);

  /** Locked until the transaction ends, by id so that the order is always the same. */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query(
      """
      select variant from ProductVariant variant
      where variant.product.id = :productId
      order by variant.id
      """)
  List<ProductVariant> findAndLockByProductId(UUID productId);
}
