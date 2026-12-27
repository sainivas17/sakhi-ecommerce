package archfixture.violating.product.domain;

import java.time.Instant;

/** Violation: reading the system clock instead of the injected Clock. */
public class SystemClockService {

  public Instant currentTime() {
    return Instant.now();
  }
}
