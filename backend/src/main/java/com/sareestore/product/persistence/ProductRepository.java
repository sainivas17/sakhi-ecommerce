package com.sareestore.product.persistence;

import com.sareestore.product.domain.Product;
import com.sareestore.product.domain.SitemapEntry;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor.SpecificationFluentQuery;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface ProductRepository extends Repository<Product, UUID> {

  Product save(Product entity);

  void flush();

  Optional<Product> findById(UUID id);

  boolean existsByCode(String code);

  <S extends Product, R> R findBy(
      Specification<Product> specification, Function<? super SpecificationFluentQuery<S>, R> query);

  Page<Product> findAll(Specification<Product> specification, Pageable pageable);

  @Query(
      """
      select distinct product from Product product
      left join fetch product.occasionIds
      where product.id in :ids
      """)
  List<Product> findWithOccasions(Collection<UUID> ids);

  /** One published product with its occasions loaded. */
  @Query(
      """
      select product from Product product
      left join fetch product.occasionIds
      where product.slug = :slug and product.visibility = Visibility.PUBLISHED
      """)
  Optional<Product> findPublishedBySlug(String slug);

  /** The published products in a fixed order. */
  @Query(
      value =
          """
          select new com.sareestore.product.domain.SitemapEntry(
            product.slug, product.updatedAt, max(variant.updatedAt))
          from ProductVariant variant join variant.product product
          where product.visibility = Visibility.PUBLISHED and variant.active
          group by product.id, product.slug, product.updatedAt
          order by product.id
          """,
      countQuery =
          """
          select count(distinct variant.product.id) from ProductVariant variant
          where variant.product.visibility = Visibility.PUBLISHED and variant.active
          """)
  Page<SitemapEntry> findSitemapEntries(Pageable pageable);

  /** Locked until the transaction ends. Always taken before the locks on its variants. */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select product from Product product where product.id = :id")
  Optional<Product> findAndLockById(UUID id);

  @Query(value = "select nextval('product_code_seq')", nativeQuery = true)
  long nextCodeNumber();
}
