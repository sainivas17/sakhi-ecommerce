package com.sareestore.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** The colours of a saree and their prices (SPEC §7.3, Colours and stock). */
class AdminVariantControllerIntegrationTest extends AbstractCatalogueApiTest {

  private static final String NOTHING = "nothing";

  private UUID productId;
  private UUID red;
  private UUID gold;

  @Autowired
  AdminVariantControllerIntegrationTest(MockMvc mockMvc, JdbcTemplate jdbcTemplate) {
    super(mockMvc, jdbcTemplate);
  }

  @BeforeEach
  void addAProductAndTwoColours() throws Exception {
    productId = addProduct("Temple");
    red = colour("red");
    gold = colour("gold");
  }

  @Test
  void add_makesTheKeyAndCodeFromTheColoursInOrder() throws Exception {
    ResultActions result = add(variantBody(red, gold));

    UUID id = idIn(result);
    result
        .andExpect(status().isCreated())
        .andExpect(header().string(HttpHeaders.LOCATION, VARIANTS + "/" + id))
        .andExpect(jsonPath("$.colours[*].termId", contains(red.toString(), gold.toString())))
        .andExpect(jsonPath("$.colourKey").value("red_gold"))
        .andExpect(jsonPath("$.code").value("SR-0001-RED-GOLD"))
        .andExpect(jsonPath("$.mrpPaise").value(100_000))
        .andExpect(jsonPath("$.isActive").value(true))
        .andExpect(jsonPath("$.sortOrder").value(1));
    assertThat(audited(id, "VARIANT_ADDED", "code")).isEqualTo("|SR-0001-RED-GOLD");
  }

  @ParameterizedTest
  @ValueSource(ints = {1, 5})
  void add_withOneToFiveColours_isAccepted(int count) throws Exception {
    add(with(variantBody(), "colours", plain(colours(count))))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.colours.length()").value(count));
  }

  @ParameterizedTest
  @ValueSource(ints = {0, 6})
  void add_withNoneOrTooManyColours_isInvalid(int count) throws Exception {
    expectInvalid(add(with(variantBody(), "colours", plain(colours(count)))), "colours");
  }

  @Test
  void add_withARepeatedColour_isInvalid() throws Exception {
    expectInvalid(add(variantBody(red, gold, red)), "colours");
  }

  @Test
  void add_withAColourAsBodyAndBorder_isAccepted() throws Exception {
    add(with(variantBody(), "colours", List.of(shade(red, "BODY", "#D98880"), part(red, "BORDER"))))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.colourKey").value("red_red"))
        .andExpect(jsonPath("$.code").value("SR-0001-RED-RED"))
        .andExpect(jsonPath("$.colours[*].part", contains("BODY", "BORDER")))
        .andExpect(jsonPath("$.colours[*].shadeHex", contains("#D98880", null)));
  }

  /** Each value holds the parts of one colour, used that many times. */
  @ParameterizedTest
  @ValueSource(strings = {"NONE NONE", "NONE BODY", "NONE BORDER", "BODY BODY", "BODY BORDER NONE"})
  void add_withARepeatedColourInAnyOtherWay_isInvalid(String parts) throws Exception {
    List<Map<String, Object>> colours =
        Stream.of(parts.split(" ", -1))
            .map(part ->
                part.equals("NONE") ? Map.<String, Object>of("termId", red) : part(red, part))
            .toList();

    expectInvalid(add(with(variantBody(), "colours", colours)), "colours");
  }

  @Test
  void add_withAnUnknownPart_isInvalid() throws Exception {
    add(with(variantBody(), "colours", List.of(part(red, "PALLU"))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
  }

  @Test
  void add_withDifferentColoursInTheSamePart_isAccepted() throws Exception {
    add(with(variantBody(), "colours", List.of(part(red, "BORDER"), part(gold, "BORDER"))))
        .andExpect(status().isCreated());
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "red", "B3202A", "#B32", "#B3202G", "#B3202A00"})
  void add_withAnInvalidShade_isInvalid(String shadeHex) throws Exception {
    expectInvalid(
        add(with(variantBody(), "colours", List.of(shade(red, "BODY", shadeHex)))),
        "colours[0].shadeHex");
  }

  @Test
  void add_withoutATermId_isInvalid() throws Exception {
    expectInvalid(
        add(with(variantBody(), "colours", List.of(Map.of("part", "BODY")))), "colours[0].termId");
  }

  @Test
  void add_withATermOfAnotherType_isInvalid() throws Exception {
    expectInvalid(add(variantBody(red, term("FABRIC", "silk"))), "colours");
  }

  @Test
  void add_withAColourThatIsTurnedOff_isInvalid() throws Exception {
    turnOff(gold);

    expectInvalid(add(variantBody(red, gold)), "colours");
  }

  @Test
  void add_withTheSameColoursInTheSameOrder_isAConflict() throws Exception {
    addVariant(productId, red, gold);

    add(variantBody(red, gold))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("CONFLICT"))
        .andExpect(jsonPath("$.detail").value(containsString("SR-0001-RED-GOLD")));
  }

  @Test
  void add_withTheSameColoursInAnotherOrder_isAccepted() throws Exception {
    addVariant(productId, red, gold);

    add(variantBody(gold, red))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.colourKey").value("gold_red"))
        .andExpect(jsonPath("$.code").value("SR-0001-GOLD-RED"));
  }

  @Test
  void add_withColoursThatGiveACodeInUse_isAConflictNamingTheCode() throws Exception {
    addVariant(productId, colour("red-gold"));

    add(variantBody(red, gold))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("CONFLICT"))
        .andExpect(jsonPath("$.detail").value("The code SR-0001-RED-GOLD is already in use."));
  }

  @ParameterizedTest
  @MethodSource("invalidPrices")
  void add_withAnInvalidPrice_namesTheField(Map<String, Object> price, String field)
      throws Exception {
    Map<String, Object> body = variantBody(red);
    body.putAll(price);
    body.values().removeIf(NOTHING::equals);

    expectInvalid(add(body), field);
  }

  static Stream<Arguments> invalidPrices() {
    return Stream.of(
        Arguments.of(Map.of("mrpPaise", NOTHING), "mrpPaise"),
        Arguments.of(Map.of("mrpPaise", 0), "mrpPaise"),
        Arguments.of(Map.of("salePricePaise", 0), "salePricePaise"),
        Arguments.of(Map.of("salePricePaise", 100_000), "salePricePaise"),
        Arguments.of(
            Map.of(
                "salePricePaise", 90_000,
                "saleStartsAt", "2027-02-01T00:00:00Z",
                "saleEndsAt", "2027-02-01T00:00:00Z"),
            "saleEndsAt"),
        Arguments.of(Map.of("saleLabelId", UUID.randomUUID()), "saleLabelId"));
  }

  @Test
  void add_withASale_storesIt() throws Exception {
    UUID label = term("SALE_LABEL", "festive-offer");
    Map<String, Object> body = variantBody(red);
    body.putAll(
        Map.of(
            "salePricePaise",
            90_000,
            "saleLabelId",
            label,
            "saleStartsAt",
            "2027-02-01T00:00:00Z",
            "saleEndsAt",
            "2027-03-01T00:00:00Z"));

    add(body).andExpect(status().isCreated());

    fetchProduct(productId)
        .andExpect(jsonPath("$.variants[0].salePricePaise").value(90_000))
        .andExpect(jsonPath("$.variants[0].saleLabelId").value(label.toString()))
        .andExpect(jsonPath("$.variants[0].saleStartsAt").value("2027-02-01T00:00:00Z"))
        .andExpect(jsonPath("$.variants[0].saleEndsAt").value("2027-03-01T00:00:00Z"));
  }

  @Test
  void add_toAnUnknownProduct_isNotFound() throws Exception {
    post(PRODUCTS + "/" + UUID.randomUUID() + "/variants", variantBody(red))
        .andExpect(status().isNotFound());
  }

  @Test
  void update_changesThePriceAndRecordsOldAndNewValues() throws Exception {
    UUID id = addVariant(productId, red);

    update(id, with(variantEdit(120_000, 0), "isActive", false))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.mrpPaise").value(120_000))
        .andExpect(jsonPath("$.isActive").value(false))
        .andExpect(jsonPath("$.colourKey").value("red"))
        .andExpect(jsonPath("$.version").value(1));

    assertThat(audited(id, "VARIANT_UPDATED", "mrpPaise")).isEqualTo("100000|120000");
  }

  @Test
  void update_whenNothingChanges_recordsNothing() throws Exception {
    UUID id = addVariant(productId, red);

    update(id, variantEdit(100_000, 0)).andExpect(jsonPath("$.version").value(0));

    assertThat(auditCount("VARIANT_UPDATED")).isZero();
  }

  @Test
  void update_fromAnOlderVersion_isAConflictAndChangesNothing() throws Exception {
    UUID id = addVariant(productId, red);
    update(id, variantEdit(120_000, 0)).andExpect(status().isOk());

    update(id, variantEdit(130_000, 0))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("CONFLICT"));

    fetchProduct(productId).andExpect(jsonPath("$.variants[0].mrpPaise").value(120_000));
  }

  @ParameterizedTest
  @CsvSource({"true, gold_red, SR-0001-GOLD-RED", "false, gold, SR-0001-GOLD"})
  void update_ofTheColoursBeforePublishing_changesTheKeyAndCode(
      boolean keepsRed, String key, String code) throws Exception {
    UUID id = addVariant(productId, red, gold);
    List<UUID> colourIds = keepsRed ? List.of(gold, red) : List.of(gold);

    update(id, with(variantEdit(100_000, 0), "colours", plain(colourIds)))
        .andExpect(status().isOk());

    fetchProduct(productId)
        .andExpect(jsonPath("$.variants[0].colourKey").value(key))
        .andExpect(jsonPath("$.variants[0].code").value(code))
        .andExpect(
            jsonPath(
                "$.variants[0].colours[*].termId",
                contains(colourIds.stream().map(UUID::toString).toArray())));
  }

  @Test
  void update_toTheColoursOfAnotherVariant_isAConflict() throws Exception {
    addVariant(productId, red);
    UUID id = addVariant(productId, gold);

    update(id, with(variantEdit(100_000, 0), "colours", plain(List.of(red))))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.detail").value(containsString("SR-0001-RED")));
  }

  @Test
  void update_toColoursThatGiveTheSameCode_isAccepted() throws Exception {
    UUID id = addVariant(productId, colour("red-gold"));

    update(id, with(variantEdit(100_000, 0), "colours", plain(List.of(red, gold))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.colourKey").value("red_gold"))
        .andExpect(jsonPath("$.code").value("SR-0001-RED-GOLD"));
  }

  @Test
  void update_ofTheColoursAfterTheFirstPublish_isAConflict() throws Exception {
    UUID id = addVariant(productId, red);
    markAsOncePublished();

    update(id, with(variantEdit(100_000, 0), "colours", plain(List.of(gold))))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("CONFLICT"));

    fetchProduct(productId).andExpect(jsonPath("$.variants[0].colourKey").value("red"));
  }

  @Test
  void update_withTheSameColoursAfterTheFirstPublish_isAccepted() throws Exception {
    UUID id = addVariant(productId, red);
    markAsOncePublished();

    update(id, with(variantEdit(120_000, 0), "colours", plain(List.of(red))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.mrpPaise").value(120_000));
  }

  @Test
  void update_ofThePartAndShadeAfterTheFirstPublish_keepsTheKeyAndCode() throws Exception {
    UUID id = addVariant(productId, red, gold);
    markAsOncePublished();
    List<Map<String, Object>> colours =
        List.of(shade(red, "BODY", "#D98880"), part(gold, "BORDER"));

    update(id, with(variantEdit(100_000, 0), "colours", colours))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.colours[*].part", contains("BODY", "BORDER")))
        .andExpect(jsonPath("$.colours[0].shadeHex").value("#D98880"))
        .andExpect(jsonPath("$.colourKey").value("red_gold"))
        .andExpect(jsonPath("$.code").value("SR-0001-RED-GOLD"))
        .andExpect(jsonPath("$.version").value(1));

    assertThat(audited(id, "VARIANT_UPDATED", "colours")).contains("BODY", "#D98880");
  }

  @Test
  void update_toAnotherOrderAfterTheFirstPublish_isAConflict() throws Exception {
    UUID id = addVariant(productId, red, gold);
    markAsOncePublished();

    update(id, with(variantEdit(100_000, 0), "colours", plain(List.of(gold, red))))
        .andExpect(status().isConflict());
  }

  @Test
  void update_thatSwapsThePartsOfARepeatedColour_isAccepted() throws Exception {
    List<Map<String, Object>> before = List.of(part(red, "BODY"), part(red, "BORDER"));
    List<Map<String, Object>> after = List.of(part(red, "BORDER"), part(red, "BODY"));
    UUID id = idIn(add(with(variantBody(), "colours", before)));
    markAsOncePublished();

    update(id, with(variantEdit(100_000, 0), "colours", after)).andExpect(status().isOk());

    fetchProduct(productId)
        .andExpect(jsonPath("$.variants[0].colours[*].part", contains("BORDER", "BODY")))
        .andExpect(jsonPath("$.variants[0].colourKey").value("red_red"));
  }

  @Test
  void update_withoutColours_keepsThePartsAndShades() throws Exception {
    UUID id = idIn(add(with(variantBody(), "colours", List.of(shade(red, "BODY", "#D98880")))));

    update(id, variantEdit(120_000, 0))
        .andExpect(jsonPath("$.colours[0].part").value("BODY"))
        .andExpect(jsonPath("$.colours[0].shadeHex").value("#D98880"));
  }

  @Test
  void update_withColoursWithoutPartsAndShades_removesThem() throws Exception {
    UUID id = idIn(add(with(variantBody(), "colours", List.of(shade(red, "BODY", "#D98880")))));

    update(id, with(variantEdit(100_000, 0), "colours", plain(List.of(red))))
        .andExpect(jsonPath("$.colours[0].part").isEmpty())
        .andExpect(jsonPath("$.colours[0].shadeHex").isEmpty());
  }

  @Test
  void update_keepsTermsThatWereTurnedOffLater() throws Exception {
    UUID label = term("SALE_LABEL", "festive-offer");
    UUID id = idIn(add(with(variantBody(red), "saleLabelId", label)));
    turnOff(label);
    turnOff(red);
    Map<String, Object> edit = with(variantEdit(120_000, 0), "saleLabelId", label);

    update(id, with(edit, "colours", plain(List.of(red, gold)))).andExpect(status().isOk());
  }

  @Test
  void update_ofAnUnknownVariant_isNotFound() throws Exception {
    update(UUID.randomUUID(), variantEdit(100_000, 0))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("NOT_FOUND"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"mrpPaise", "isActive", "version"})
  void update_withoutARequiredField_namesIt(String field) throws Exception {
    UUID id = addVariant(productId, red);

    expectInvalid(update(id, with(variantEdit(100_000, 0), field, null)), field);
  }

  @Test
  void reorder_changesTheOrderAndRecordsOneEntryWithoutRaisingVersions() throws Exception {
    UUID first = addVariant(productId, red);
    UUID second = addVariant(productId, gold);

    reorder(List.of(second, first)).andExpect(status().isNoContent());

    fetchProduct(productId).andExpect(jsonPath("$.variants[*].colourKey", contains("gold", "red")));
    assertThat(variantVersion(first)).isZero();
    assertThat(audited(productId, "VARIANTS_REORDERED", "variantIds"))
        .isEqualTo("[\"%s\", \"%s\"]|[\"%s\", \"%s\"]".formatted(first, second, second, first));
  }

  @Test
  void reorder_whenTheOrderIsTheSame_recordsNothing() throws Exception {
    UUID first = addVariant(productId, red);

    reorder(List.of(first)).andExpect(status().isNoContent());

    assertThat(auditCount("VARIANTS_REORDERED")).isZero();
  }

  @Test
  void reorder_withoutEveryVariantExactlyOnce_isInvalid() throws Exception {
    UUID first = addVariant(productId, red);
    UUID second = addVariant(productId, gold);

    for (List<UUID> variantIds :
        List.of(
            List.<UUID>of(),
            List.of(first),
            List.of(first, first),
            List.of(first, second, second),
            List.of(first, UUID.randomUUID()))) {
      expectInvalid(reorder(variantIds), "variantIds");
    }
  }

  @Test
  void changePricing_writesTheSameValuesToEveryVariantWithOneAuditEntry() throws Exception {
    addVariant(productId, red);
    addVariant(productId, gold);

    changePricing(Map.of("mrpPaise", 150_000, "salePricePaise", 140_000))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.variants[*].mrpPaise", contains(150_000, 150_000)))
        .andExpect(jsonPath("$.variants[*].salePricePaise", contains(140_000, 140_000)));

    assertThat(auditCount("PRODUCT_PRICING_CHANGED")).isEqualTo(1);
    assertThat(auditCount("VARIANT_UPDATED")).isZero();
    assertThat(audited(productId, "PRODUCT_PRICING_CHANGED", "SR-0001-RED"))
        .isEqualTo("{\"mrpPaise\": 100000}|{\"mrpPaise\": 150000, \"salePricePaise\": 140000}");
  }

  @Test
  void changePricing_raisesEveryVersionByOneAlsoWhenAPriceWasAlreadyTheSame() throws Exception {
    UUID changed = addVariant(productId, red);
    UUID alreadyTheSame = idIn(add(with(variantBody(gold), "mrpPaise", 150_000)));

    changePricing(Map.of("mrpPaise", 150_000))
        .andExpect(jsonPath("$.variants[*].version", contains(1, 1)));

    assertThat(variantVersion(changed)).isEqualTo(1);
    assertThat(variantVersion(alreadyTheSame)).isEqualTo(1);
  }

  @Test
  void changePricing_toThePriceEveryVariantHas_stillRaisesTheVersions() throws Exception {
    UUID id = addVariant(productId, red);

    changePricing(Map.of("mrpPaise", 100_000)).andExpect(status().isOk());

    assertThat(variantVersion(id)).isEqualTo(1);
    assertThat(auditCount("PRODUCT_PRICING_CHANGED")).isEqualTo(1);
  }

  @Test
  void changePricing_withAnInvalidPrice_changesNoVariant() throws Exception {
    addVariant(productId, red);

    expectInvalid(
        changePricing(Map.of("mrpPaise", 150_000, "salePricePaise", 160_000)), "salePricePaise");

    fetchProduct(productId).andExpect(jsonPath("$.variants[0].mrpPaise").value(100_000));
  }

  @Test
  void delete_removesTheVariantWithItsImagesAndRecordsIt() throws Exception {
    UUID id = addVariant(productId, red, gold);
    rows.insertImage(id, true);

    mockMvc.perform(delete(VARIANTS + "/" + id).with(asStaff())).andExpect(status().isNoContent());

    fetchProduct(productId).andExpect(jsonPath("$.variants", empty()));
    assertThat(jdbcTemplate.queryForObject("select count(*) from product_image", Long.class))
        .isZero();
    assertThat(audited(id, "VARIANT_DELETED", "code")).isEqualTo("SR-0001-RED-GOLD|");
  }

  @Test
  void delete_ofAnUnknownVariant_isNotFound() throws Exception {
    mockMvc
        .perform(delete(VARIANTS + "/" + UUID.randomUUID()).with(asStaff()))
        .andExpect(status().isNotFound());
  }

  private ResultActions add(Map<String, Object> body) throws Exception {
    return post(PRODUCTS + "/" + productId + "/variants", body);
  }

  private ResultActions update(UUID variantId, Map<String, Object> body) throws Exception {
    return put(VARIANTS + "/" + variantId, body);
  }

  private ResultActions reorder(List<UUID> variantIds) throws Exception {
    return put(PRODUCTS + "/" + productId + "/variants/order", Map.of("variantIds", variantIds));
  }

  private ResultActions changePricing(Map<String, Object> body) throws Exception {
    return put(PRODUCTS + "/" + productId + "/pricing", body);
  }

  private static void expectInvalid(ResultActions result, String field) throws Exception {
    result
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.errors[*].field", contains(field)));
  }

  private List<UUID> colours(int count) {
    List<UUID> colourIds = new ArrayList<>();
    for (int number = 0; number < count; number++) {
      colourIds.add(colour("colour-" + number));
    }
    return colourIds;
  }

  private void markAsOncePublished() {
    jdbcTemplate.update("update product set published_at = now() where id = ?", productId);
  }
}
