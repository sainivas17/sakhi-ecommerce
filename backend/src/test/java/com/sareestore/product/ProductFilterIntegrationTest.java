package com.sareestore.product;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sareestore.support.MutableClock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** How the filters and search of the public list combine (SPEC §5.2, §7.2). */
class ProductFilterIntegrationTest extends AbstractStorefrontTest {

  @Autowired
  ProductFilterIntegrationTest(MockMvc mockMvc, JdbcTemplate jdbcTemplate, MutableClock clock) {
    super(mockMvc, jdbcTemplate, clock);
  }

  @Test
  void filters_combineValuesWithOrAndFiltersWithAnd() throws Exception {
    UUID georgette = named("FABRIC", "georgette", "Georgette");
    UUID wedding = named("OCCASION", "wedding", "Wedding");
    add("Red georgette", Map.of("fabricId", georgette, "occasionIds", List.of(wedding)), red);
    add("Blue georgette", Map.of("fabricId", georgette), blue);
    add("Gold georgette", Map.of("fabricId", georgette), gold);
    add("Red plain", Map.of("categoryId", cotton), red);

    browse("colour=red&colour=blue&fabric=georgette")
        .andExpect(jsonPath(NAMES, containsInAnyOrder("Red georgette", "Blue georgette")));
    browse("category=cotton").andExpect(jsonPath(NAMES, contains("Red plain")));
    browse("category=cotton&category=silk").andExpect(jsonPath("$.items", hasSize(4)));
    browse("occasion=wedding").andExpect(jsonPath(NAMES, contains("Red georgette")));
    browse("occasion=wedding&colour=blue").andExpect(jsonPath("$.items", empty()));
  }

  @Test
  void filters_withUnknownSlugs_matchOnlyTheKnownOnes() throws Exception {
    add("Temple", Map.of(), red);

    browse("colour=red&colour=unknown").andExpect(jsonPath("$.items", hasSize(1)));
    browse("colour=unknown")
        .andExpect(jsonPath("$.items", empty()))
        .andExpect(jsonPath("$.totalItems").value(0));
    // A slug of another type is unknown here.
    browse("category=red").andExpect(jsonPath("$.items", empty()));
  }

  @Test
  void colour_matchesAnyColourOfAVariantAndShowsThatVariant() throws Exception {
    UUID productId = draft("Temple");
    variant(productId, 100_000, 1, blue);
    variant(productId, 100_000, 1, red, gold);
    publish(productId);

    browse("").andExpect(jsonPath("$.items[0].displayVariant.colourKey").value("blue"));
    browse("colour=gold")
        .andExpect(jsonPath("$.items", hasSize(1)))
        .andExpect(jsonPath("$.items[0].displayVariant.colourKey").value("red_gold"))
        .andExpect(jsonPath("$.items[0].variants", hasSize(2)));
  }

  @Test
  void colour_matchingSeveralVariants_listsTheSareeOnceAndShowsAnAvailableOne() throws Exception {
    UUID productId = draft("Temple");
    hold(variant(productId, 100_000, 1, red), 1);
    variant(productId, 100_000, 1, red, gold);
    variant(productId, 100_000, 1, gold, red);
    publish(productId);

    browse("colour=red&colour=gold")
        .andExpect(jsonPath("$.items", hasSize(1)))
        .andExpect(jsonPath("$.totalItems").value(1))
        .andExpect(jsonPath("$.items[0].displayVariant.colourKey").value("red_gold"));
  }

  @Test
  void colourPriceAndSale_mustMatchOnTheSameVariant() throws Exception {
    UUID productId = draft("Temple");
    variant(productId, 100_000, 1, red);
    variant(productId, Map.of("mrpPaise", 300_000, "salePricePaise", 250_000), blue);
    publish(productId);

    browse("colour=red&maxPrice=100000").andExpect(jsonPath("$.items", hasSize(1)));
    browse("colour=red&minPrice=200000").andExpect(jsonPath("$.items", empty()));
    browse("colour=red&onSale=true").andExpect(jsonPath("$.items", empty()));
    browse("onSale=true&maxPrice=200000").andExpect(jsonPath("$.items", empty()));
    browse("colour=blue&onSale=true&minPrice=250000&maxPrice=250000")
        .andExpect(jsonPath("$.items[0].displayVariant.colourKey").value("blue"));
  }

  /** Runs from the start up to, but not including, the end. */
  @Test
  void onSale_followsTheSaleWindow() throws Exception {
    UUID productId = draft("Temple");
    variant(
        productId,
        Map.of(
            "mrpPaise",
            200_000,
            "salePricePaise",
            150_000,
            "saleStartsAt",
            clock.instant().plus(Duration.ofDays(1)).toString(),
            "saleEndsAt",
            clock.instant().plus(Duration.ofDays(2)).toString()),
        red);
    publish(productId);
    clock.reset();

    expectPrice(200_000, 0, 0);
    clock.advance(Duration.ofDays(1));
    expectPrice(150_000, 25, 1);
    clock.advance(Duration.ofDays(1));
    expectPrice(200_000, 0, 0);
  }

  @Test
  void soldOutColours_areIgnoredByFiltersUnlessTheWholeSareeIsSoldOut() throws Exception {
    UUID productId = draft("Temple");
    variant(productId, 100_000, 0, red);
    UUID blueVariant = variant(productId, 300_000, 1, blue);
    publish(productId);

    browse("colour=red").andExpect(jsonPath("$.items", empty()));
    browse("maxPrice=100000").andExpect(jsonPath("$.items", empty()));
    browse("q=red").andExpect(jsonPath("$.items", empty()));
    browse("")
        .andExpect(jsonPath("$.items[0].minPricePaise").value(300_000))
        .andExpect(jsonPath("$.items[0].displayVariant.colourKey").value("blue"));

    adjustStock(blueVariant, adjustment(-1, 1)).andExpect(status().isOk());

    browse("colour=red").andExpect(jsonPath("$.items", hasSize(1)));
    browse("maxPrice=100000").andExpect(jsonPath("$.items", hasSize(1)));
    browse("")
        .andExpect(jsonPath("$.items[0].minPricePaise").value(100_000))
        .andExpect(jsonPath("$.items[0].maxPricePaise").value(300_000));
  }

  /** Customers quote codes on WhatsApp, so a code works whatever its stock. */
  @Test
  void search_byCode_findsASareeWhoseColourIsSoldOutAndShowsThatColour() throws Exception {
    UUID productId = draft("Temple");
    variant(productId, 300_000, 1, blue);
    variant(productId, 100_000, 0, red);
    variant(productId, 200_000, 1, red, gold);
    publish(productId);
    add("Other", Map.of(), red);

    for (String words : List.of("SR-0001-RED", "sr-0001-red", "temple%20SR-0001-RED%20saree")) {
      browse("q=" + words)
          .andExpect(jsonPath(NAMES, contains("Temple")))
          .andExpect(jsonPath("$.totalItems").value(1))
          .andExpect(jsonPath("$.items[0].displayVariant.colourKey").value("red"))
          .andExpect(jsonPath("$.items[0].minPricePaise").value(200_000));
    }
    browse("q=SR-0001-RED-GOLD")
        .andExpect(jsonPath("$.items[0].displayVariant.colourKey").value("red_gold"));
    browse("q=SR-0001")
        .andExpect(jsonPath(NAMES, contains("Temple")))
        .andExpect(jsonPath("$.items[0].displayVariant.colourKey").value("blue"));
  }

  /** Part of a code can be a colour name, and those are ignored for sold-out colours. */
  @Test
  void search_byPartOfACode_ignoresSoldOutColours() throws Exception {
    UUID productId = draft("Temple");
    variant(productId, 100_000, 0, red);
    variant(productId, 100_000, 1, blue);
    publish(productId);

    browse("q=red").andExpect(jsonPath("$.items", empty()));
    browse("q=0001-red").andExpect(jsonPath("$.items", empty()));
    browse("q=0001-blue").andExpect(jsonPath("$.items", hasSize(1)));
  }

  @Test
  void search_byCode_checksTheOtherFiltersAgainstThatColourOnly() throws Exception {
    UUID productId = draft("Temple", Map.of("isFeatured", true));
    variant(
        productId,
        Map.of("mrpPaise", 200_000, "salePricePaise", 100_000, "initialQuantity", 0),
        red);
    variant(productId, 300_000, 1, blue);
    variant(productId, 300_000, 1, red, gold);
    publish(productId);

    for (String filter :
        List.of(
            "colour=red",
            "colour=red&colour=blue",
            "maxPrice=100000",
            "onSale=true",
            "sort=priceAsc",
            "category=silk&featured=true")) {
      browse("q=SR-0001-RED&" + filter)
          .andExpect(jsonPath("$.items", hasSize(1)))
          .andExpect(jsonPath("$.items[0].displayVariant.colourKey").value("red"));
    }
    for (String filter :
        List.of("colour=blue", "colour=gold", "minPrice=300000", "category=cotton")) {
      browse("q=SR-0001-RED&" + filter).andExpect(jsonPath("$.items", empty()));
    }
    browse("q=SR-0001-BLUE&colour=red").andExpect(jsonPath("$.items", empty()));
  }

  @Test
  void search_bySeveralCodesOfOneSaree_showsAnAvailableOne() throws Exception {
    UUID productId = draft("Temple");
    variant(productId, 100_000, 1, gold);
    variant(productId, 100_000, 0, red);
    variant(productId, 100_000, 1, blue);
    publish(productId);

    browse("q=SR-0001-RED%20SR-0001-BLUE")
        .andExpect(jsonPath("$.items", hasSize(1)))
        .andExpect(jsonPath("$.items[0].displayVariant.colourKey").value("blue"));
  }

  @Test
  void search_byCode_neverFindsWhatIsNotListed() throws Exception {
    UUID productId = draft("Temple");
    variant(productId, 100_000, 1, blue);
    turnOffVariant(variant(productId, 100_000, 1, red));
    publish(productId);
    variant(draft("Draft"), 100_000, 1, red);
    saree("Gone", 100_000, 0);

    browse("q=SR-0001-RED").andExpect(jsonPath("$.items", empty()));
    browse("q=SR-0002-RED").andExpect(jsonPath("$.items", empty()));
    browse("q=SR-0003-RED").andExpect(jsonPath(NAMES, contains("Gone")));
    clock.advance(Duration.ofDays(30));
    browse("q=SR-0003-RED").andExpect(jsonPath("$.items", empty()));
    browse("q=SR-0003").andExpect(jsonPath("$.items", empty()));
  }

  /** Held pieces are still in the shop, so the colour counts. */
  @Test
  void reservedColours_stillMatchFilters() throws Exception {
    UUID productId = draft("Temple");
    hold(variant(productId, 100_000, 1, red), 1);
    variant(productId, 300_000, 1, blue);
    publish(productId);

    browse("colour=red").andExpect(jsonPath("$.items", hasSize(1)));
    browse("").andExpect(jsonPath("$.items[0].minPricePaise").value(100_000));
  }

  @Test
  void featured_showsOnlyFeaturedSarees() throws Exception {
    add("Featured", Map.of("isFeatured", true), red);
    add("Other", Map.of(), red);

    browse("featured=true").andExpect(jsonPath(NAMES, contains("Featured")));
    browse("featured=false").andExpect(jsonPath("$.items", hasSize(2)));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "temple",
        "TEMPLE",
        "emp",
        "SR-0001",
        "sr-0001-red-gold",
        "silk",
        "georgette",
        "gold",
        "wedding",
        "red%20silk",
        "silk%20red",
        "%20red,%20%20silk%20",
        "red%20silk%20saree",
        "Sarees%20gold%20sari",
        "saris%20temple%20wedding%20georgette"
      })
  void search_findsEveryWordAnywhere(String words) throws Exception {
    addSearchable();

    browse("q=" + words).andExpect(jsonPath(NAMES, contains("Temple")));
  }

  @ParameterizedTest
  @ValueSource(strings = {"red%20cotton", "temple%20blue", "%25", "_", "saree", "saree%20sari"})
  void search_whenAWordIsNowhere_findsNothing(String words) throws Exception {
    addSearchable();

    browse("q=" + words).andExpect(jsonPath("$.items", empty()));
  }

  @Test
  void search_forOnlySaree_looksForThatWord() throws Exception {
    add("Festive Saree", Map.of(), red);
    add("Temple", Map.of(), red);

    browse("q=saree").andExpect(jsonPath(NAMES, contains("Festive Saree")));
  }

  @Test
  void search_ofBlankText_showsEverything() throws Exception {
    addSearchable();

    browse("q=%20%20").andExpect(jsonPath("$.items", hasSize(1)));
  }

  @Test
  void search_isLimitedTo100Characters() throws Exception {
    browse("q=" + "a".repeat(100));
    open(PUBLIC + "?q=" + "a".repeat(101))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value("q"));
  }

  private void addSearchable() throws Exception {
    UUID georgette = named("FABRIC", "georgette", "Georgette");
    UUID wedding = named("OCCASION", "wedding", "Wedding");
    add("Temple", Map.of("fabricId", georgette, "occasionIds", List.of(wedding)), red, gold);
  }

  private void add(String name, Map<String, Object> details, UUID... colourIds) throws Exception {
    UUID productId = draft(name, details);
    variant(productId, 100_000, 1, colourIds);
    publish(productId);
  }

  private void expectPrice(int effectivePaise, int discountPercent, int onSaleCount)
      throws Exception {
    browse("")
        .andExpect(jsonPath("$.items[0].displayVariant.effectivePricePaise").value(effectivePaise))
        .andExpect(jsonPath("$.items[0].displayVariant.discountPercent").value(discountPercent));
    browse("onSale=true").andExpect(jsonPath("$.items", hasSize(onSaleCount)));
    browse("minPrice=" + effectivePaise + "&maxPrice=" + effectivePaise)
        .andExpect(jsonPath("$.items", hasSize(1)));
  }
}
