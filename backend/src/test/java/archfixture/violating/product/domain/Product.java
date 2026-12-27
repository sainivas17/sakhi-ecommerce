package archfixture.violating.product.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.util.UUID;

@Entity
public class Product {

  @Id private UUID id;

  public UUID id() {
    return id;
  }
}
