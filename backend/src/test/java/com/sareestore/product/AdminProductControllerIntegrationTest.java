package com.sareestore.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sareestore.common.pagination.PageResponse;
import com.sareestore.support.QueryCounter;
import jakarta.persistence.EntityManagerFactory;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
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

/** Creating, reading, changing and listing sarees (SPEC §7.3, Products). */
class AdminProductControllerIntegrationTest extends AbstractCatalogueApiTest {

  private final QueryCounter queryCounter;

  @Autowired
  AdminProductControllerIntegrationTest(
      MockMvc mockMvc, JdbcTemplate jdbcTemplate, EntityManagerFactory entityManagerFactory) {
    super(mockMvc, jdbcTemplate);
    this.queryCounter = new QueryCounter(entityManagerFactory);
  }

  @Test
  void create_addsADraftWithAGeneratedCodeAndSlug() throws Exception {
    ResultActions result = post(PRODUCTS, productBody(" Temple Border "));

    UUID id = idIn(result);
    result
        .andExpect(status().isCreated())
        .andExpect(header().string(HttpHeaders.LOCATION, PRODUCTS + "/" + id))
        .andExpect(jsonPath("$.name").value("Temple Border"))
        .andExpect(jsonPath("$.code").value("SR-0001"))
        .andExpect(jsonPath("$.slug").value("temple-border-sr-0001"))
        .andExpect(jsonPath("$.visibility").value("DRAFT"))
        .andExpect(jsonPath("$.variants", empty()));
    assertThat(audited(id, "PRODUCT_CREATED", "code")).isEqualTo("|SR-0001");
  }

  @Test
  void create_storesEveryField() throws Exception {
    UUID category = term("CATEGORY", "silk");
    UUID fabric = term("FABRIC", "kanchipuram");
    UUID care = term("CARE", "dry-clean");
    UUID wedding = term("OCCASION", "wedding");
    UUID festive = term("OCCASION", "festive");
    Map<String, Object> body = productBody("Temple Border");
    body.putAll(
        Map.of(
            "description",
            "Woven silk",
            "categoryId",
            category,
            "fabricId",
            fabric,
            "careId",
            care,
            "occasionIds",
            List.of(wedding, festive),
            "lengthMeters",
            6.2,
            "hasBlousePiece",
            true,
            "internalNotes",
            "From Kanchipuram",
            "isFeatured",
            true));
    body.put("blouseLengthMeters", 0.8);

    UUID id = idIn(post(PRODUCTS, body).andExpect(status().isCreated()));

    fetchProduct(id)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.description").value("Woven silk"))
        .andExpect(jsonPath("$.categoryId").value(category.toString()))
        .andExpect(jsonPath("$.fabricId").value(fabric.toString()))
        .andExpect(jsonPath("$.careId").value(care.toString()))
        .andExpect(
            jsonPath("$.occasionIds", containsInAnyOrder(wedding.toString(), festive.toString())))
        .andExpect(jsonPath("$.lengthMeters").value(6.2))
        .andExpect(jsonPath("$.hasBlousePiece").value(true))
        .andExpect(jsonPath("$.blouseLengthMeters").value(0.8))
        .andExpect(jsonPath("$.internalNotes").value("From Kanchipuram"))
        .andExpect(jsonPath("$.isFeatured").value(true));
  }

  @Test
  void create_skipsACodeThatIsAlreadyInUse() throws Exception {
    rows.insertProduct("SR-0001");

    post(PRODUCTS, productBody("Temple")).andExpect(jsonPath("$.code").value("SR-0002"));
  }

  @ParameterizedTest
  @MethodSource("invalidFields")
  void create_withInvalidInput_namesTheField(String field, Object value) throws Exception {
    post(PRODUCTS, with(productBody("Temple"), field, value))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.errors[*].field", contains(field)));
  }

  @ParameterizedTest
  @ValueSource(doubles = {0, 0.855, 100})
  void create_withABlousePieceAndAnInvalidLengthOfIt_isInvalid(double length) throws Exception {
    Map<String, Object> details = with(productBody("Temple"), "hasBlousePiece", true);

    post(PRODUCTS, with(details, "blouseLengthMeters", length))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[*].field", contains("blouseLengthMeters")));
  }

  static Stream<Arguments> invalidFields() {
    return Stream.of(
        Arguments.of("name", " "),
        Arguments.of("name", "a".repeat(201)),
        Arguments.of("description", "a".repeat(5001)),
        Arguments.of("internalNotes", "a".repeat(5001)),
        Arguments.of("lengthMeters", 0),
        Arguments.of("lengthMeters", 6.255),
        Arguments.of("lengthMeters", 100),
        // Without a blouse piece, no length is valid.
        Arguments.of("blouseLengthMeters", 0.8),
        Arguments.of("occasionIds", null),
        Arguments.of("hasBlousePiece", null),
        Arguments.of("isFeatured", null));
  }

  @Test
  void update_thatRemovesTheBlousePieceButKeepsItsLength_isInvalid() throws Exception {
    Map<String, Object> details = with(productBody("Temple"), "hasBlousePiece", true);
    UUID id = idIn(post(PRODUCTS, with(details, "blouseLengthMeters", 0.8)));
    Map<String, Object> edit = with(productBody("SR-0001", "Temple", 0), "blouseLengthMeters", 0.8);

    put(PRODUCTS + "/" + id, edit)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[*].field", contains("blouseLengthMeters")));
  }

  @ParameterizedTest
  @CsvSource({"categoryId, FABRIC", "fabricId, CATEGORY", "careId, OCCASION"})
  void create_withATermOfAnotherType_isInvalid(String field, String wrongType) throws Exception {
    post(PRODUCTS, with(productBody("Temple"), field, term(wrongType, "silk")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.errors[*].field", contains(field)));
  }

  @Test
  void create_withAnOccasionOfAnotherType_isInvalid() throws Exception {
    List<UUID> occasionIds = List.of(term("OCCASION", "wedding"), term("CARE", "dry-clean"));

    post(PRODUCTS, with(productBody("Temple"), "occasionIds", occasionIds))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[*].field", contains("occasionIds")));
  }

  @Test
  void create_withAnUnknownTerm_isInvalid() throws Exception {
    post(PRODUCTS, with(productBody("Temple"), "categoryId", UUID.randomUUID()))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[*].field", contains("categoryId")));
  }

  @Test
  void create_withATermThatIsTurnedOff_isInvalid() throws Exception {
    UUID category = term("CATEGORY", "silk");
    turnOff(category);

    post(PRODUCTS, with(productBody("Temple"), "categoryId", category))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].message").value(containsString("turned off")));
  }

  @Test
  void get_ofAnUnknownProduct_isNotFound() throws Exception {
    fetchProduct(UUID.randomUUID())
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("NOT_FOUND"));
  }

  @Test
  void update_replacesTheDetailsAndRecordsOldAndNewValues() throws Exception {
    UUID id = addProduct("Before");

    update(id, with(productBody("SR-0001", "After", 0), "description", "New"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("After"))
        .andExpect(jsonPath("$.description").value("New"))
        .andExpect(jsonPath("$.version").value(1));

    fetchProduct(id).andExpect(jsonPath("$.version").value(1));
    assertThat(audited(id, "PRODUCT_UPDATED", "name")).isEqualTo("Before|After");
  }

  @Test
  void update_whenNothingChanges_recordsNothingAndKeepsTheVersion() throws Exception {
    UUID id = addProduct("Temple");

    update(id, productBody("SR-0001", "Temple", 0)).andExpect(jsonPath("$.version").value(0));

    assertThat(auditCount("PRODUCT_UPDATED")).isZero();
  }

  @Test
  void update_fromAnOlderVersion_isAConflictAndChangesNothing() throws Exception {
    UUID id = addProduct("Original");
    update(id, productBody("SR-0001", "First edit", 0)).andExpect(status().isOk());

    update(id, productBody("SR-0001", "Second edit", 0))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("CONFLICT"));

    fetchProduct(id).andExpect(jsonPath("$.name").value("First edit"));
  }

  @Test
  void update_keepsATermThatWasTurnedOffLater() throws Exception {
    UUID category = term("CATEGORY", "silk");
    UUID id = idIn(post(PRODUCTS, with(productBody("Temple"), "categoryId", category)));
    turnOff(category);

    update(id, with(productBody("SR-0001", "Renamed", 0), "categoryId", category))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.categoryId").value(category.toString()));
  }

  @Test
  void update_ofTheCodeBeforePublishing_changesTheSlugAndTheVariantCodes() throws Exception {
    UUID id = addProduct("Temple");
    addVariant(id, colour("red"));
    addVariant(id, colour("blue"), colour("gold"));

    update(id, productBody("TB-7", "Temple", 0))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.code").value("TB-7"))
        .andExpect(jsonPath("$.slug").value("temple-tb-7"))
        .andExpect(jsonPath("$.variants[*].code", contains("TB-7-RED", "TB-7-BLUE-GOLD")))
        .andExpect(jsonPath("$.variants[*].colourKey", contains("red", "blue_gold")));
  }

  @Test
  void update_ofTheCodeAfterTheFirstPublish_isAConflictEvenAsADraft() throws Exception {
    UUID id = addProduct("Temple");
    markAsOncePublished(id);

    update(id, productBody("TB-7", "Temple", 0))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("CONFLICT"));

    fetchProduct(id).andExpect(jsonPath("$.code").value("SR-0001"));
  }

  @Test
  void update_ofTheNameAfterTheFirstPublish_keepsTheSlug() throws Exception {
    UUID id = addProduct("Temple");
    markAsOncePublished(id);

    update(id, productBody("SR-0001", "Renamed", 0))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("Renamed"))
        .andExpect(jsonPath("$.slug").value("temple-sr-0001"));
  }

  @Test
  void update_toTheCodeOfAnotherProduct_isAConflictNamingIt() throws Exception {
    addProduct("First");
    UUID second = addProduct("Second");

    update(second, productBody("SR-0001", "Second", 0))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("CONFLICT"))
        .andExpect(jsonPath("$.detail").value(containsString("SR-0001")));
  }

  @Test
  void update_toACodeThatRepeatsAVariantCode_isAConflictNamingIt() throws Exception {
    UUID red = colour("red");
    UUID blueRed = colour("blue-red");
    addVariant(addProduct("First"), blueRed);
    UUID second = addProduct("Second");
    addVariant(second, red);

    update(second, productBody("SR-0001-BLUE", "Second", 0))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.detail").value(containsString("SR-0001-BLUE-RED")));
  }

  @Test
  void update_toTheWebAddressOfAnotherProduct_isAConflict() throws Exception {
    UUID first = addProduct("First");
    UUID second = addProduct("Second");
    update(first, productBody("ONE", "Silk new", 0)).andExpect(status().isOk());

    update(second, productBody("NEW-ONE", "Silk", 0))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.detail").value(containsString("web address")));
  }

  @ParameterizedTest
  @CsvSource({"code, sr-1", "code, SR--1", "code, SR 1", "code, ''", "version, "})
  void update_withInvalidInput_namesTheField(String field, String value) throws Exception {
    UUID id = addProduct("Temple");

    update(id, with(productBody("SR-0001", "Temple", 0), field, value))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[*].field", contains(field)));
  }

  @Test
  void update_ofAnUnknownProduct_isNotFound() throws Exception {
    update(UUID.randomUUID(), productBody("SR-1", "Temple", 0)).andExpect(status().isNotFound());
  }

  @Test
  void list_returnsEveryVisibilityNewestFirstWithColours() throws Exception {
    UUID first = addProduct("First");
    addVariant(first, colour("red"), colour("gold"));
    addVariant(first, colour("blue"));
    addProduct("Second");
    setVisibility("SR-0001", "ARCHIVED");

    fetch(PRODUCTS)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[*].name", contains("Second", "First")))
        .andExpect(
            jsonPath("$.items[1].variants[*].code", contains("SR-0001-RED-GOLD", "SR-0001-BLUE")))
        .andExpect(jsonPath("$.items[0].variants", empty()));
  }

  @Test
  void list_byVisibility_returnsOnlyThose() throws Exception {
    addProduct("First");
    addProduct("Second");
    setVisibility("SR-0002", "PUBLISHED");

    fetch(PRODUCTS + "?visibility=PUBLISHED")
        .andExpect(jsonPath("$.items[*].name", contains("Second")));
  }

  @Test
  void list_byCategory_returnsOnlyThose() throws Exception {
    UUID silk = term("CATEGORY", "silk");
    post(PRODUCTS, with(productBody("Silk one"), "categoryId", silk));
    addProduct("Other");

    fetch(PRODUCTS + "?category=" + silk)
        .andExpect(jsonPath("$.items[*].name", contains("Silk one")));
  }

  @ParameterizedTest
  @CsvSource({"temple, Temple Border", "sr-0002, 50% Cotton", "50%, 50% Cotton"})
  void list_bySearch_matchesPartOfTheNameOrCode(String search, String name) throws Exception {
    addProduct("Temple Border");
    addProduct("50% Cotton");
    addProduct("500 Threads");

    mockMvc
        .perform(get(PRODUCTS).param("q", search).with(asStaff()))
        .andExpect(jsonPath("$.items[*].name", contains(name)));
  }

  @Test
  void list_isPaginated() throws Exception {
    addProduct("First");
    addProduct("Second");
    addProduct("Third");

    fetch(PRODUCTS + "?page=1&size=2")
        .andExpect(jsonPath("$.items[*].name", contains("First")))
        .andExpect(jsonPath("$.totalItems").value(3))
        .andExpect(jsonPath("$.totalPages").value(2));
  }

  @Test
  void list_atTheLastPageAllowed_isEmpty() throws Exception {
    fetch(PRODUCTS + "?size=60&page=" + PageResponse.MAX_PAGE)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items", empty()));
  }

  @ParameterizedTest
  @CsvSource({
    "size=61, size",
    "page=-1, page",
    "page=" + (PageResponse.MAX_PAGE + 1) + ", page",
    "page=2147483647, page",
    "visibility=HIDDEN, visibility",
    "category=x, category"
  })
  void list_withAnInvalidParameter_namesIt(String query, String field) throws Exception {
    fetch(PRODUCTS + "?" + query)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[*].field", contains(field)));
  }

  @Test
  void list_usesTheSameNumberOfQueriesWhateverTheNumberOfProducts() throws Exception {
    UUID red = colour("red");
    UUID blue = colour("blue");
    for (int number = 0; number < 4; number++) {
      UUID id = addProduct("Saree " + number);
      addVariant(id, red);
      addVariant(id, blue);
    }

    long queries =
        queryCounter.countDuring(() -> fetch(PRODUCTS + "?size=3").andExpect(status().isOk()));

    // The page, its total, the occasions, the variants with their colours, and the photos.
    assertThat(queries).isEqualTo(5);
  }

  private ResultActions update(UUID id, Map<String, Object> body) throws Exception {
    return put(PRODUCTS + "/" + id, body);
  }

  private void markAsOncePublished(UUID productId) {
    jdbcTemplate.update("update product set published_at = now() where id = ?", productId);
  }

  private void setVisibility(String code, String visibility) {
    jdbcTemplate.update("update product set visibility = ? where code = ?", visibility, code);
  }
}
