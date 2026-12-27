package archfixture.compliant.product.persistence;

import archfixture.compliant.product.domain.Product;
import java.util.UUID;
import org.springframework.data.repository.Repository;

public interface ProductRepository extends Repository<Product, UUID> {

  long count();
}
