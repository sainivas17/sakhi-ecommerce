package com.sareestore.product.persistence;

import com.sareestore.product.domain.Product;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface ProductRepository extends Repository<Product, UUID> {

  Product save(Product entity);

  void flush();

  Optional<Product> findById(UUID id);

  boolean existsByCode(String code);

  Page<Product> findAll(Specification<Product> specification, Pageable pageable);

  @Query(
      """
      select distinct product from Product product
      left join fetch product.occasionIds
      where product.id in :ids
      """)
  List<Product> findWithOccasions(Collection<UUID> ids);

  /** Locked until the transaction ends. Always taken before the locks on its variants. */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select product from Product product where product.id = :id")
  Optional<Product> findAndLockById(UUID id);

  @Query(value = "select nextval('product_code_seq')", nativeQuery = true)
  long nextCodeNumber();
}
