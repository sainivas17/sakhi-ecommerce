package com.sareestore.product.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class VariantPricingTest {

  private static final Instant NOW = Instant.parse("2027-01-15T10:00:00Z");
  private static final UUID LABEL = UUID.randomUUID();

  @Test
  void at_withoutASalePrice_isTheMrp() {
    assertThat(new VariantPricing(1000, null, LABEL, null, null).at(NOW))
        .isEqualTo(new CurrentPrice(1000, 1000, 0, null));
  }

  @Test
  void at_duringAnOpenEndedSale_isTheSalePrice() {
    assertThat(new VariantPricing(1000, 750L, LABEL, null, null).at(NOW))
        .isEqualTo(new CurrentPrice(1000, 750, 25, LABEL));
  }

  @Test
  void at_roundsTheDiscountDown() {
    assertThat(new VariantPricing(1000, 1L, null, null, null).at(NOW).discountPercent())
        .isEqualTo(99);
  }

  @Test
  void isOnSale_includesTheStartButNotTheEnd() {
    assertThat(sale(NOW, null).isOnSale(NOW)).isTrue();
    assertThat(sale(NOW.plusMillis(1), null).isOnSale(NOW)).isFalse();
    assertThat(sale(null, NOW.plusMillis(1)).isOnSale(NOW)).isTrue();
    assertThat(sale(null, NOW).isOnSale(NOW)).isFalse();
  }

  private static VariantPricing sale(Instant startsAt, Instant endsAt) {
    return new VariantPricing(1000, 750L, LABEL, startsAt, endsAt);
  }
}
