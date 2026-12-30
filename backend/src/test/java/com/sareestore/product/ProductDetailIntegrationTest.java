package com.sareestore.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sareestore.support.MutableClock;
import com.sareestore.support.QueryCounter;
import jakarta.persistence.EntityManagerFactory;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** One saree, similar ones, wishlist lookup and sitemap (SPEC §5.1, §7.2). */
class ProductDetailIntegrationTest extends AbstractStorefrontTest {

  private final QueryCounter queryCounter;

  @Autowired
  ProductDetailIntegrationTest(
      MockMvc mockMvc,
      JdbcTemplate jdbcTemplate,
      MutableClock clock,
      EntityManagerFactory entityManagerFactory) {
    super(mockMvc, jdbcTemplate, clock);
    this.queryCounter = new QueryCounter(entityManagerFactory);
  }

  /** The strict comparison also proves that counts, notes and sale details do not leak. */
  @Test
  void detail_returnsExactlyThePublicFields() throws Exception {
    Map<String, Object> details = new HashMap<>();
    details.put("description", "Pure silk.");
    details.put("fabricId", named("FABRIC", "georgette", "Georgette"));
    details.put("careId", named("CARE", "dry-clean", "Dry clean only."));
    details.put(
        "occasionIds",
        List.of(named("OCCASION", "wedding", "Wedding"), named("OCCASION", "festive", "Festive")));
    details.put("lengthMeters", 6.25);
    details.put("hasBlousePiece", true);
    details.put("blouseLengthMeters", 0.8);
    details.put("internalNotes", "secret");
    jdbcTemplate.update("update term set sort_order = 1 where slug = 'festive'");
    jdbcTemplate.update("update term set sort_order = 2 where slug = 'wedding'");
    UUID productId = draft("Temple", details);
    UUID variantId = variant(productId, 300_000, 3, red, gold);
    turnOffVariant(variant(productId, 100_000, 3, blue));
    publish(productId);

    String colours =
        """
        [{"slug": "red", "name": "Red", "hex": "#B3202A", "part": null},
         {"slug": "gold", "name": "Gold", "hex": "#B3202A", "part": null}]
        """;
    String image =
        """
        {"url": "%s", "width": 1, "height": 1, "alt": "Saree", "label": null}
        """
            .formatted(photoUrl(variantId));
    String price =
        """
        "mrpPaise": 300000, "effectivePricePaise": 300000, "discountPercent": 0, "saleLabel": null
        """;
    openSaree(productId)
        .andExpect(status().isOk())
        .andExpect(
            content()
                .json(
                    """
                    {"id": "%1$s", "code": "SR-0001", "slug": "temple-sr-0001", "name": "Temple",
                     "description": "Pure silk.",
                     "category": {"slug": "silk", "name": "Silk"},
                     "fabric": {"slug": "georgette", "name": "Georgette"},
                     "occasions": [{"slug": "festive", "name": "Festive"},
                                   {"slug": "wedding", "name": "Wedding"}],
                     "minPricePaise": 300000, "maxPricePaise": 300000,
                     "availability": "AVAILABLE",
                     "variants": [{"id": "%2$s", "code": "SR-0001-RED-GOLD",
                       "colourKey": "red_gold", "colours": %3$s, %5$s,
                       "availability": "AVAILABLE", "images": [%4$s]}],
                     "displayVariant": {"id": "%2$s", "colourKey": "red_gold", "colours": %3$s,
                       %5$s, "primaryImage": %4$s},
                     "lengthMeters": 6.25, "hasBlousePiece": true, "blouseLengthMeters": 0.8,
                     "careInstructions": "Dry clean only.", "publishedAt": "%6$s"}
                    """
                        .formatted(productId, variantId, colours, image, price, clock.instant()),
                    JsonCompareMode.STRICT));
  }

  /**
   * Shoppers get a new part, shade or label as soon as it is saved, like a new price. Slice 4.4
   * adds the call that also refreshes the storefront's cached pages.
   */
  @Test
  void partShadeAndLabel_changedOnAPublishedSaree_areShownAtOnce() throws Exception {
    UUID productId = draft("Temple");
    UUID variantId = variant(productId, 100_000, 1, red, gold);
    publish(productId);
    UUID imageId = jdbcTemplate.queryForObject("select id from product_image", UUID.class);

    put(
            VARIANTS + "/" + variantId,
            with(
                variantEdit(100_000, 0),
                "colours",
                List.of(shade(red, "BODY", "#D98880"), part(gold, "BORDER"))))
        .andExpect(status().isOk());
    send(
            HttpMethod.PATCH,
            VARIANTS + "/" + variantId + "/images/" + imageId,
            Map.of("label", "PALLU"),
            "STAFF")
        .andExpect(status().isOk());

    openSaree(productId)
        .andExpect(jsonPath("$.variants[0].colours[*].hex", contains("#D98880", "#B3202A")))
        .andExpect(jsonPath("$.variants[0].colours[*].part", contains("BODY", "BORDER")))
        .andExpect(jsonPath("$.variants[0].images[0].label").value("PALLU"));
    browse("")
        .andExpect(jsonPath("$.items[0].displayVariant.colours[0].hex").value("#D98880"))
        .andExpect(jsonPath("$.items[0].displayVariant.primaryImage.label").value("PALLU"));
  }

  @Test
  void partChange_datesTheSareeInTheSitemapLikeAPriceChange() throws Exception {
    UUID productId = draft("Temple");
    UUID variantId = variant(productId, 100_000, 1, red);
    publish(productId);
    clock.advance(Duration.ofHours(1));

    put(
            VARIANTS + "/" + variantId,
            with(variantEdit(100_000, 0), "colours", List.of(part(red, "BODY"))))
        .andExpect(status().isOk());

    open(PUBLIC + "/sitemap")
        .andExpect(jsonPath("$.items[0].updatedAt").value(clock.instant().toString()));
  }

  @Test
  void shade_neverChangesFilters() throws Exception {
    UUID productId = draft("Temple");
    Map<String, Object> asBlue = Map.of("colours", List.of(shade(red, "BODY", "#1F4E9C")));
    variant(productId, asBlue);
    publish(productId);

    browse("colour=red").andExpect(jsonPath(NAMES, contains("Temple")));
    browse("colour=blue").andExpect(jsonPath(NAMES, empty()));
  }

  @Test
  void colourThatIsBodyAndBorder_isListedOnce() throws Exception {
    UUID productId = draft("Temple");
    variant(productId, Map.of("colours", List.of(part(red, "BODY"), part(red, "BORDER"))));
    publish(productId);

    browse("colour=red")
        .andExpect(jsonPath("$.totalItems").value(1))
        .andExpect(jsonPath("$.items[0].displayVariant.colourKey").value("red_red"))
        .andExpect(
            jsonPath("$.items[0].displayVariant.colours[*].part", contains("BODY", "BORDER")));
  }

  @Test
  void detail_withoutOptionalFacts_works() throws Exception {
    openSaree(saree("Temple", 100_000, 1))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.fabric").doesNotExist())
        .andExpect(jsonPath("$.careInstructions").isEmpty())
        .andExpect(jsonPath("$.occasions", empty()));
  }

  @Test
  void detail_listsThePrimaryPhotoFirst() throws Exception {
    UUID productId = draft("Temple");
    UUID variantId = variant(productId, 100_000, 1, red);
    jdbcTemplate.update("update product_image set alt_text = 'Primary', sort_order = 9");
    rows.insertImage(variantId, false);
    publish(productId);

    openSaree(productId)
        .andExpect(jsonPath("$.variants[0].images[*].alt", contains("Primary", "Saree")))
        .andExpect(jsonPath("$.displayVariant.primaryImage.alt").value("Primary"));
  }

  @Test
  void draftsArchivedAndUnknownSarees_areNotFound() throws Exception {
    UUID draft = draft("Draft");
    variant(draft, 100_000, 1, red);
    UUID archived = saree("Archived", 100_000, 1);
    post(PRODUCTS + "/" + archived + "/archive", Map.of()).andExpect(status().isOk());

    for (String slug : List.of(slugOf(draft), slugOf(archived), "unknown")) {
      for (String path : List.of("", "/similar")) {
        open(PUBLIC + "/" + slug + path)
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("NOT_FOUND"));
      }
    }
  }

  @Test
  void similar_isTheSameCategoryAvailableFirstThenNearestInPrice() throws Exception {
    UUID productId = saree("This one", 200_000, 1);
    saree("Far", 500_000, 1);
    saree("Near", 150_000, 1);
    UUID held = draft("Held");
    hold(variant(held, 200_000, 1, red), 1);
    publish(held);
    saree("Gone", 200_000, 0);
    variant(draft("Draft"), 200_000, 1, red);
    UUID other = draft("Cotton", Map.of("categoryId", cotton));
    variant(other, 200_000, 1, red);
    publish(other);

    open(PUBLIC + "/" + slugOf(productId) + "/similar")
        .andExpect(status().isOk())
        .andExpect(jsonPath(NAMES, contains("Near", "Far", "Held", "Gone")));
  }

  @Test
  void similar_comparesPricesWithoutSoldOutColours() throws Exception {
    UUID productId = saree("This one", 200_000, 1);
    UUID mixed = draft("Mixed");
    variant(mixed, 200_000, 0, blue);
    variant(mixed, 900_000, 1, red);
    publish(mixed);
    saree("Near", 300_000, 1);

    open(PUBLIC + "/" + slugOf(productId) + "/similar")
        .andExpect(jsonPath(NAMES, contains("Near", "Mixed")));
  }

  @Test
  void similar_holdsAtMostEightAndWorksForAnUnlistedSaree() throws Exception {
    UUID gone = saree("Gone", 100_000, 0);
    for (int number = 0; number < 9; number++) {
      saree("Saree " + number, 100_000, 1);
    }
    clock.advance(Duration.ofDays(8));

    open(PUBLIC + "/" + slugOf(gone) + "/similar").andExpect(jsonPath("$.items", hasSize(8)));
  }

  @Test
  void lookup_returnsEachVariantOnceInTheOrderAsked() throws Exception {
    UUID productId = draft("Temple");
    UUID redVariant = variant(productId, 100_000, 1, red);
    UUID blueVariant = variant(productId, 100_000, 0, blue);
    publish(productId);

    lookup(List.of(blueVariant, redVariant, blueVariant))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[*].displayVariant.colourKey", contains("blue", "red")))
        .andExpect(jsonPath("$.items[0].variants[1].availability").value("SOLD_OUT"));
  }

  @Test
  void lookup_skipsWhatShoppersCannotSee() throws Exception {
    UUID unpublished = variant(draft("Draft"), 100_000, 1, red);
    UUID productId = draft("Temple");
    variant(productId, 100_000, 1, red);
    UUID off = variant(productId, 100_000, 1, blue);
    turnOffVariant(off);
    publish(productId);

    lookup(List.of(unpublished, off, UUID.randomUUID()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items", empty()));
    lookup(List.of()).andExpect(jsonPath("$.items", empty()));
  }

  @Test
  void lookup_keepsASareeThatSoldOutLongAgo() throws Exception {
    UUID productId = draft("Gone");
    UUID variantId = variant(productId, 100_000, 0, red);
    publish(productId);
    clock.advance(Duration.ofDays(30));

    lookup(List.of(variantId)).andExpect(jsonPath(NAMES, contains("Gone")));
  }

  @Test
  void lookup_ofTooManyOrNoIds_isInvalid() throws Exception {
    List<UUID> ids = IntStream.range(0, 51).mapToObj(number -> UUID.randomUUID()).toList();

    lookup(ids.subList(0, 50)).andExpect(status().isOk());
    lookup(ids)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value("variantIds"));
    lookup(null).andExpect(status().isBadRequest());
  }

  @Test
  void lookup_takesTheSameNumberOfQueriesForAnyNumberOfVariants() throws Exception {
    List<UUID> variantIds = new ArrayList<>();
    for (int number = 0; number < 4; number++) {
      UUID productId = draft("Saree " + number);
      variantIds.add(variant(productId, 100_000, 1, red));
      publish(productId);
    }

    long forOne = queryCounter.countDuring(() -> lookup(variantIds.subList(0, 1)));

    assertThat(queryCounter.countDuring(() -> lookup(variantIds))).isEqualTo(forOne);
  }

  @Test
  void sitemap_holdsEveryPublishedSareeInPages() throws Exception {
    UUID first = saree("First", 100_000, 1);
    UUID gone = saree("Gone", 100_000, 0);
    variant(draft("Draft"), 100_000, 1, red);
    clock.advance(Duration.ofDays(30));

    open(PUBLIC + "/sitemap?size=1")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalItems").value(2))
        .andExpect(jsonPath("$.items[*].slug", contains(slugOf(first))));
    open(PUBLIC + "/sitemap?size=1&page=1")
        .andExpect(jsonPath("$.items[*].slug", contains(slugOf(gone))));
    open(PUBLIC + "/sitemap?size=61").andExpect(status().isBadRequest());
    open(PUBLIC + "/sitemap?page=2147483647")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value("page"));
  }

  @Test
  void sitemap_datesASareeByItsLatestChange() throws Exception {
    saree("Temple", 100_000, 1);
    jdbcTemplate.update("update product set updated_at = '2027-02-01T00:00:00Z'");
    jdbcTemplate.update("update product_variant set updated_at = '2027-02-02T00:00:00Z'");

    open(PUBLIC + "/sitemap")
        .andExpect(jsonPath("$.items[0].updatedAt").value("2027-02-02T00:00:00Z"));
    jdbcTemplate.update("update product set updated_at = '2027-02-03T00:00:00Z'");
    open(PUBLIC + "/sitemap")
        .andExpect(jsonPath("$.items[0].updatedAt").value("2027-02-03T00:00:00Z"));
  }

  private ResultActions lookup(List<UUID> variantIds) throws Exception {
    String ids =
        variantIds == null
            ? "null"
            : variantIds.stream()
                .map("\"%s\""::formatted)
                .collect(Collectors.joining(",", "[", "]"));
    return mockMvc.perform(
        MockMvcRequestBuilders.post(PUBLIC + "/lookup")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"variantIds\": %s}".formatted(ids)));
  }
}
