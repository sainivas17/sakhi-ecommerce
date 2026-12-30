package com.sareestore.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.sareestore.common.pagination.PageResponse;
import com.sareestore.support.MutableClock;
import com.sareestore.support.QueryCounter;
import jakarta.persistence.EntityManagerFactory;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

/** What the public list holds, its order and its pages (SPEC §5.1, §5.2, §7.2). */
class ProductListIntegrationTest extends AbstractStorefrontTest {

  private final QueryCounter queryCounter;

  @Autowired
  ProductListIntegrationTest(
      MockMvc mockMvc,
      JdbcTemplate jdbcTemplate,
      MutableClock clock,
      EntityManagerFactory entityManagerFactory) {
    super(mockMvc, jdbcTemplate, clock);
    this.queryCounter = new QueryCounter(entityManagerFactory);
  }

  /** The strict comparison also proves that counts, notes and sale details do not leak. */
  @Test
  void list_returnsExactlyThePublicFields() throws Exception {
    UUID label = named("SALE_LABEL", "festive", "Festive offer");
    UUID productId = draft("Temple", Map.of("internalNotes", "secret"));
    UUID onSale =
        variant(
            productId,
            Map.of("mrpPaise", 300_000, "salePricePaise", 200_000, "saleLabelId", label),
            red,
            gold);
    UUID held = variant(productId, 400_000, 2, blue);
    hold(held, 2);
    publish(productId);

    browse("")
        .andExpect(
            content()
                .json(
                    """
                    {"page": 0, "size": 24, "totalItems": 1, "totalPages": 1, "items": [{
                      "id": "%s", "code": "SR-0001", "slug": "temple-sr-0001", "name": "Temple",
                      "category": {"slug": "silk", "name": "Silk"},
                      "minPricePaise": 200000, "maxPricePaise": 400000,
                      "availability": "AVAILABLE",
                      "variants": [
                        {"id": "%s", "colourKey": "red_gold", "availability": "AVAILABLE",
                         "colours": [{"slug": "red", "name": "Red", "hex": "#B3202A", "part": null},
                                     {"slug": "gold", "name": "Gold", "hex": "#B3202A", "part": null}]},
                        {"id": "%s", "colourKey": "blue", "availability": "RESERVED",
                         "colours": [{"slug": "blue", "name": "Blue", "hex": "#B3202A", "part": null}]}],
                      "displayVariant": {
                        "id": "%s", "colourKey": "red_gold",
                        "colours": [{"slug": "red", "name": "Red", "hex": "#B3202A", "part": null},
                                    {"slug": "gold", "name": "Gold", "hex": "#B3202A", "part": null}],
                        "mrpPaise": 300000, "effectivePricePaise": 200000, "discountPercent": 33,
                        "saleLabel": "Festive offer",
                        "primaryImage": {"url": "%s", "width": 1,
                                         "height": 1, "alt": "Saree", "label": null}}}]}
                    """
                        .formatted(productId, onSale, held, onSale, photoUrl(onSale)),
                    JsonCompareMode.STRICT));
  }

  @Test
  void list_atTheLastPageAllowed_isEmpty() throws Exception {
    browse("size=60&page=" + PageResponse.MAX_PAGE).andExpect(jsonPath("$.items", empty()));
  }

  /** Opposite orders of the same colours, so sorting them in any way would fail. */
  @Test
  void colours_comeInTheVariantsOwnOrder() throws Exception {
    UUID productId = draft("Temple");
    variant(productId, 100_000, 1, red, gold, blue);
    variant(productId, 100_000, 1, gold, red, blue);
    publish(productId);

    browse("colour=gold")
        .andExpect(
            jsonPath("$.items[0].variants[0].colours[*].slug", contains("red", "gold", "blue")))
        .andExpect(
            jsonPath("$.items[0].variants[1].colours[*].slug", contains("gold", "red", "blue")))
        .andExpect(
            jsonPath("$.items[0].displayVariant.colours[*].slug", contains("red", "gold", "blue")));
    openSaree(productId)
        .andExpect(jsonPath("$.variants[1].colours[*].slug", contains("gold", "red", "blue")));
  }

  @Test
  void list_leavesOutDraftsAndArchivedSarees() throws Exception {
    saree("Shown", 100_000, 1);
    variant(draft("Draft"), 100_000, 1, red);
    UUID archived = saree("Archived", 100_000, 1);
    post(PRODUCTS + "/" + archived + "/archive", Map.of()).andExpect(status().isOk());

    browse("").andExpect(jsonPath(NAMES, contains("Shown")));
  }

  @Test
  void list_ignoresColoursThatAreTurnedOff() throws Exception {
    UUID productId = draft("Temple");
    variant(productId, 100_000, 1, red);
    turnOffVariant(variant(productId, 50_000, 1, blue));
    publish(productId);

    browse("")
        .andExpect(jsonPath("$.items[0].variants[*].colourKey", contains("red")))
        .andExpect(jsonPath("$.items[0].minPricePaise").value(100_000));
    browse("colour=blue").andExpect(jsonPath("$.items", empty()));
    browse("q=blue").andExpect(jsonPath("$.items", empty()));
  }

  @Test
  void list_dropsASoldOutSareeOnceItsVisibleDaysAreOver() throws Exception {
    UUID productId = saree("Gone", 100_000, 0);

    clock.advance(Duration.ofDays(7).minusSeconds(1));
    browse("")
        .andExpect(jsonPath(NAMES, contains("Gone")))
        .andExpect(jsonPath("$.items[0].availability").value("SOLD_OUT"));
    clock.advance(Duration.ofSeconds(1));
    browse("").andExpect(jsonPath("$.items", empty()));
    openSaree(productId)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.availability").value("SOLD_OUT"));
  }

  @Test
  void list_isNewestFirstWithoutASort() throws Exception {
    saree("Old", 100_000, 1);
    saree("New", 100_000, 1);

    browse("").andExpect(jsonPath(NAMES, contains("New", "Old")));
  }

  @ParameterizedTest
  @CsvSource({
    "newest, Dear, Cheap, Gone",
    "priceAsc, Cheap, Dear, Gone",
    "priceDesc, Dear, Cheap, Gone"
  })
  void list_putsSoldOutSareesLastInEverySort(String sort, String first, String second, String last)
      throws Exception {
    saree("Cheap", 200_000, 1);
    saree("Dear", 300_000, 1);
    // The newest; also cheaper than both, and then dearer than both.
    UUID gone = saree("Gone", 100_000, 0);

    browse("sort=" + sort).andExpect(jsonPath(NAMES, contains(first, second, last)));
    jdbcTemplate.update("update product_variant set mrp_paise = 900000 where product_id = ?", gone);
    browse("sort=" + sort).andExpect(jsonPath(NAMES, contains(first, second, last)));
  }

  @Test
  void list_byPrice_usesTheCheapestMatchingColour() throws Exception {
    UUID mixed = draft("Mixed");
    variant(mixed, 100_000, 1, blue);
    variant(mixed, 300_000, 1, red);
    publish(mixed);
    saree("Middle", 200_000, 1);

    browse("sort=priceAsc").andExpect(jsonPath(NAMES, contains("Mixed", "Middle")));
    browse("sort=priceAsc&colour=red").andExpect(jsonPath(NAMES, contains("Middle", "Mixed")));
    browse("sort=priceDesc&colour=red").andExpect(jsonPath(NAMES, contains("Mixed", "Middle")));
  }

  @Test
  void list_byPrice_usesASaleOnlyWhileItRuns() throws Exception {
    UUID onSale = draft("Sale");
    variant(
        onSale,
        Map.of(
            "mrpPaise", 300_000,
            "salePricePaise", 100_000,
            "saleEndsAt", clock.instant().plus(Duration.ofDays(1)).toString()),
        red);
    publish(onSale);
    saree("Middle", 200_000, 1);

    browse("sort=priceAsc").andExpect(jsonPath(NAMES, contains("Sale", "Middle")));
    clock.advance(Duration.ofDays(1));
    browse("sort=priceAsc").andExpect(jsonPath(NAMES, contains("Middle", "Sale")));
  }

  @Test
  void list_byPrice_ignoresSoldOutColours() throws Exception {
    UUID mixed = draft("Mixed");
    variant(mixed, 100_000, 0, blue);
    variant(mixed, 300_000, 1, red);
    publish(mixed);
    saree("Middle", 200_000, 1);

    browse("sort=priceAsc")
        .andExpect(jsonPath(NAMES, contains("Middle", "Mixed")))
        .andExpect(jsonPath("$.items[1].minPricePaise").value(300_000));
  }

  @ParameterizedTest
  @ValueSource(strings = {"newest", "priceAsc", "priceDesc"})
  void list_whenEverySareeTies_showsEachOnceAcrossPages(String sort) throws Exception {
    for (int number = 0; number < 5; number++) {
      saree("Saree " + number, 100_000, 1);
    }
    jdbcTemplate.update("update product set published_at = now()");

    List<String> seen = new ArrayList<>();
    for (int page = 0; page < 3; page++) {
      String body =
          browse("size=2&sort=" + sort + "&page=" + page)
              .andExpect(jsonPath("$.totalItems").value(5))
              .andReturn()
              .getResponse()
              .getContentAsString();
      seen.addAll(JsonPath.<List<String>>read(body, "$.items[*].id"));
    }

    assertThat(seen)
        .hasSize(5)
        .doesNotHaveDuplicates()
        .isSortedAccordingTo(Comparator.reverseOrder());
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "sort=popular",
        "sort=price",
        "sort=NEWEST",
        "minPrice=-1",
        "maxPrice=-1",
        "minPrice=x",
        "onSale=perhaps",
        "featured=perhaps",
        "size=61",
        "size=0",
        "page=-1",
        "page=" + (PageResponse.MAX_PAGE + 1),
        "page=2147483647",
        "q=%00",
        "q=a%00b",
        "category=a%00b",
        "fabric=a%00b",
        "colour=a%00b",
        "occasion=a%00b"
      })
  void list_withAnInvalidParameter_namesIt(String query) throws Exception {
    open(PUBLIC + "?" + query)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.errors[*].field", contains(query.split("=", 2)[0])));
  }

  @Test
  void list_takesTheSameNumberOfQueriesForAnyNumberOfSarees() throws Exception {
    saree("One", 100_000, 1);
    long forOne = queryCounter.countDuring(() -> browse("size=2&colour=red&q=silk"));
    for (int number = 0; number < 4; number++) {
      UUID productId = draft("More " + number);
      variant(productId, 100_000, 1, red);
      variant(productId, 100_000, 1, blue, gold);
      publish(productId);
    }

    // A full page also needs the total.
    assertThat(queryCounter.countDuring(() -> browse("size=2&colour=red&q=silk")))
        .isEqualTo(forOne + 1);
  }
}
