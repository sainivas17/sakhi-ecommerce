package com.sareestore.product.persistence;

import com.sareestore.product.domain.Product;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;

public interface ProductRepository extends Repository<Product, UUID> {

  Product save(Product entity);

  Optional<Product> findById(UUID id);
}
