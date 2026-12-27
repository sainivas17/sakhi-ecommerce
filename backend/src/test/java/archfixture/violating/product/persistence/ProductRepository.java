package archfixture.violating.product.persistence;

import archfixture.violating.product.domain.Product;
import java.util.UUID;
import org.springframework.data.repository.Repository;

public interface ProductRepository extends Repository<Product, UUID> {

  long count();
}
