package com.sareestore.product.persistence;

import com.sareestore.product.domain.ProductVariant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;

public interface ProductVariantRepository extends Repository<ProductVariant, UUID> {

  ProductVariant save(ProductVariant entity);

  Optional<ProductVariant> findById(UUID id);
}
