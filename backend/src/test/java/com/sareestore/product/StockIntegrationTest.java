package com.sareestore.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sareestore.product.domain.Availability;
import com.sareestore.support.MutableClock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Stock adjustments and what follows from the counters (SPEC §5.1). */
class StockIntegrationTest extends AbstractCatalogueApiTest {

  private final MutableClock clock;

  private UUID productId;
  private UUID red;
  private UUID blue;

  @Autowired
  StockIntegrationTest(MockMvc mockMvc, JdbcTemplate jdbcTemplate, MutableClock clock) {
    super(mockMvc, jdbcTemplate);
    this.clock = clock;
  }

  @BeforeEach
  void addAProductAndTwoColours() throws Exception {
    productId = addProduct("Temple");
    red = colour("red");
    blue = colour("blue");
  }

  @Test
  void add_startsWithTheInitialQuantity() throws Exception {
    UUID id = addVariant(productId, 3, red);

    fetchProduct(productId)
        .andExpect(jsonPath("$.variants[0].stockOnHand").value(3))
        .andExpect(jsonPath("$.variants[0].stockReserved").value(0))
        .andExpect(jsonPath("$.variants[0].stockFree").value(3));
    assertThat(audited(id, "VARIANT_ADDED", "stockOnHand")).isEqualTo("|3");
  }

  @ParameterizedTest
  @CsvSource({"-1", "100001", ","})
  void add_withAnInvalidQuantity_isInvalid(Integer quantity) throws Exception {
    post(
            PRODUCTS + "/" + productId + "/variants",
            with(variantBody(red), "initialQuantity", quantity))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[*].field", contains("initialQuantity")));
  }

  @Test
  void adjust_changesTheCountAndRecordsTheReason() throws Exception {
    UUID id = addVariant(productId, 5, red);
    hold(id, 1);

    adjustStock(id, with(with(adjustment(-2, 5), "reason", "DAMAGED"), "note", "Torn border"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.stockOnHand").value(3))
        .andExpect(jsonPath("$.stockReserved").value(1))
        .andExpect(jsonPath("$.stockFree").value(2));

    assertThat(audited(id, "STOCK_ADJUSTED", "stockOnHand")).isEqualTo("5|3");
    assertThat(audited(id, "STOCK_ADJUSTED", "delta")).isEqualTo("|-2");
    assertThat(audited(id, "STOCK_ADJUSTED", "reason")).isEqualTo("|DAMAGED");
    assertThat(audited(id, "STOCK_ADJUSTED", "note")).isEqualTo("|Torn border");
  }

  @Test
  void adjust_sentTwice_changesStockOnceAndReturnsTheCurrentCount() throws Exception {
    UUID id = addVariant(productId, 5, red);
    adjustStock(id, adjustment(3, 5)).andExpect(status().isOk());

    adjustStock(id, adjustment(3, 5))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("CONFLICT"))
        .andExpect(jsonPath("$.stockOnHand").value(8));

    fetchProduct(productId).andExpect(jsonPath("$.variants[0].stockOnHand").value(8));
    assertThat(auditCount("STOCK_ADJUSTED")).isEqualTo(1);
  }

  @ParameterizedTest
  @CsvSource({"2, -4", "0, -6"})
  void adjust_belowTheHeldPiecesOrZero_isRejectedAndChangesNothing(int held, int delta)
      throws Exception {
    UUID id = addVariant(productId, 5, red);
    hold(id, held);

    adjustStock(id, adjustment(delta, 5))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("INSUFFICIENT_STOCK"));

    fetchProduct(productId).andExpect(jsonPath("$.variants[0].stockOnHand").value(5));
    assertThat(auditCount("STOCK_ADJUSTED")).isZero();
  }

  @Test
  void adjust_downToExactlyTheHeldPieces_isAccepted() throws Exception {
    UUID id = addVariant(productId, 5, red);
    hold(id, 2);

    adjustStock(id, adjustment(-3, 5))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.stockFree").value(0))
        .andExpect(jsonPath("$.availability").value("RESERVED"));
  }

  @ParameterizedTest
  @CsvSource({
    "delta, 0",
    "delta, 100001",
    "delta, -100001",
    "delta,",
    "reason,",
    "expectedStockOnHand,",
    "expectedStockOnHand, -1"
  })
  void adjust_withInvalidInput_namesTheField(String field, String value) throws Exception {
    UUID id = addVariant(productId, 5, red);

    adjustStock(id, with(adjustment(1, 5), field, value))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.errors[*].field", contains(field)));
  }

  @Test
  void adjust_withATooLongNote_isInvalid() throws Exception {
    UUID id = addVariant(productId, 5, red);

    adjustStock(id, with(adjustment(1, 5), "note", "a".repeat(501)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[*].field", contains("note")));
  }

  @Test
  void adjust_ofAnUnknownVariant_isNotFound() throws Exception {
    adjustStock(UUID.randomUUID(), adjustment(1, 5))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("NOT_FOUND"));
  }

  @Test
  void adjust_leavesTheVersionsAlone_soOpenEditsStillSave() throws Exception {
    UUID id = addVariant(productId, 5, red);
    long productVersion = productVersion(productId);

    adjustStock(id, adjustment(-5, 5)).andExpect(jsonPath("$.version").value(0));

    assertThat(soldOutAt(productId)).isNotNull();
    assertThat(variantVersion(id)).isZero();
    assertThat(productVersion(productId)).isEqualTo(productVersion);
    put(VARIANTS + "/" + id, variantEdit(120_000, 0))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.stockOnHand").value(0));
    put(PRODUCTS + "/" + productId, productBody("SR-0001", "Renamed", productVersion))
        .andExpect(status().isOk());
  }

  @Test
  void soldOutAt_isSetWhenTheLastPieceGoesAndClearedWhenStockReturns() throws Exception {
    UUID first = addVariant(productId, 1, red);
    UUID second = addVariant(productId, 1, blue);
    adjustStock(first, adjustment(-1, 1));
    assertThat(soldOutAt(productId)).isNull();

    clock.advance(Duration.ofHours(1));
    Instant soldOut = clock.instant();
    adjustStock(second, adjustment(-1, 1));
    assertThat(soldOutAt(productId)).isEqualTo(soldOut);

    adjustStock(first, adjustment(2, 0));
    assertThat(soldOutAt(productId)).isNull();
  }

  @Test
  void soldOutAt_isSetWhenTheOnlyVariantWithStockIsTurnedOffAndClearedWhenItIsBack()
      throws Exception {
    addVariant(productId, 0, red);
    UUID stocked = addVariant(productId, 2, blue);
    assertThat(soldOutAt(productId)).isNull();

    put(VARIANTS + "/" + stocked, with(variantEdit(100_000, 0), "isActive", false))
        .andExpect(status().isOk());
    assertThat(soldOutAt(productId)).isEqualTo(clock.instant());

    put(VARIANTS + "/" + stocked, variantEdit(100_000, 1)).andExpect(status().isOk());
    assertThat(soldOutAt(productId)).isNull();
  }

  @Test
  void soldOutAt_isSetWhenTheOnlyVariantWithStockIsDeleted() throws Exception {
    addVariant(productId, 0, red);
    UUID stocked = addVariant(productId, 2, blue);

    mockMvc
        .perform(delete(VARIANTS + "/" + stocked).with(asStaff()))
        .andExpect(status().isNoContent());

    assertThat(soldOutAt(productId)).isEqualTo(clock.instant());
  }

  /** Each colour is pieces on hand, pieces held, and whether it is on. */
  @ParameterizedTest
  @CsvSource({
    "5 0 on, 0 0 on, AVAILABLE",
    "5 4 on, 2 2 on, AVAILABLE",
    "2 2 on, 0 0 on, RESERVED",
    "2 2 on, 5 0 off, RESERVED",
    "0 0 on, 0 0 on, SOLD_OUT",
    "0 0 on, 5 0 off, SOLD_OUT",
    "5 0 off, 5 0 off, SOLD_OUT"
  })
  void availability_followsFromTheActiveVariants(String first, String second, Availability expected)
      throws Exception {
    set(addVariant(productId, red), first);
    set(addVariant(productId, blue), second);

    fetchProduct(productId).andExpect(jsonPath("$.availability").value(expected.name()));
    for (Availability each : Availability.values()) {
      fetch(PRODUCTS + "?availability=" + each)
          .andExpect(jsonPath("$.totalItems").value(each == expected ? 1 : 0));
    }
  }

  @ParameterizedTest
  @CsvSource({"5, 0, AVAILABLE", "5, 4, AVAILABLE", "2, 2, RESERVED", "0, 0, SOLD_OUT"})
  void availability_ofAVariant_followsFromItsCounters(int onHand, int held, String expected)
      throws Exception {
    hold(addVariant(productId, onHand, red), held);

    fetchProduct(productId)
        .andExpect(jsonPath("$.variants[0].availability").value(expected))
        .andExpect(jsonPath("$.variants[0].stockFree").value(onHand - held));
  }

  @Test
  void availability_ofAProductWithoutVariants_isSoldOut() throws Exception {
    fetchProduct(productId).andExpect(jsonPath("$.availability").value("SOLD_OUT"));
    fetch(PRODUCTS + "?availability=SOLD_OUT").andExpect(jsonPath("$.totalItems").value(1));
  }

  @Test
  void turnOff_ofAVariantWithHeldPieces_isAConflict() throws Exception {
    UUID id = addVariant(productId, 5, red);
    hold(id, 1);

    put(VARIANTS + "/" + id, with(variantEdit(100_000, 0), "isActive", false))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("CONFLICT"));

    fetchProduct(productId).andExpect(jsonPath("$.variants[0].isActive").value(true));
  }

  @Test
  void delete_ofAVariantWithHeldPieces_isAConflict() throws Exception {
    UUID id = addVariant(productId, 5, red);
    hold(id, 1);

    mockMvc
        .perform(delete(VARIANTS + "/" + id).with(asStaff()))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("CONFLICT"));

    fetchProduct(productId).andExpect(jsonPath("$.variants.length()").value(1));
  }

  private void set(UUID variantId, String stock) {
    String[] parts = stock.split(" ", -1);
    jdbcTemplate.update(
        """
        update product_variant set stock_on_hand = ?, stock_reserved = ?, is_active = ?
        where id = ?
        """,
        Integer.valueOf(parts[0]),
        Integer.valueOf(parts[1]),
        "on".equals(parts[2]),
        variantId);
  }
}
