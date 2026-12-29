package com.sareestore.taxonomy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.sareestore.common.pagination.PageResponse;
import com.sareestore.support.AbstractIntegrationTest;
import com.sareestore.support.CatalogueRows;
import com.sareestore.support.QueryCounter;
import com.sareestore.taxonomy.domain.TermType;
import jakarta.persistence.EntityManagerFactory;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** The admin lists over HTTP, with committed rows (SPEC §7.3, Taxonomy). */
class AdminTermControllerIntegrationTest extends AbstractIntegrationTest {

  private static final String PATH = "/api/v1/admin/terms";
  private static final String ORDER_PATH = PATH + "/order";
  private static final String RED = "#B3202A";
  private static final String BLUE = "#1F4E9C";
  private static final String OWNER = "OWNER";
  private static final String STAFF = "STAFF";

  private final MockMvc mockMvc;
  private final JdbcTemplate jdbcTemplate;
  private final CatalogueRows rows;
  private final QueryCounter queryCounter;

  private UUID ownerId;
  private UUID staffId;

  @Autowired
  AdminTermControllerIntegrationTest(
      MockMvc mockMvc, JdbcTemplate jdbcTemplate, EntityManagerFactory entityManagerFactory) {
    this.mockMvc = mockMvc;
    this.jdbcTemplate = jdbcTemplate;
    this.rows = new CatalogueRows(jdbcTemplate);
    this.queryCounter = new QueryCounter(entityManagerFactory);
  }

  @BeforeEach
  void addAdmins() {
    ownerId = rows.insertAdmin("owner@example.com", OWNER);
    staffId = rows.insertAdmin("staff@example.com", STAFF);
  }

  @AfterEach
  void deleteRows() {
    Stream.of(
            "product_term",
            "product_variant_colour",
            "product_variant",
            "product",
            "term",
            "audit_log",
            "admin_user")
        .forEach(table -> jdbcTemplate.update("delete from " + table));
  }

  @ParameterizedTest
  @EnumSource(TermType.class)
  void create_asStaff_addsAnActiveTermOfEveryType(TermType type) throws Exception {
    String body =
        create(asStaff(), type, "Red & gold")
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.type").value(type.name()))
            .andExpect(jsonPath("$.name").value("Red & gold"))
            .andExpect(jsonPath("$.slug").value("red-gold"))
            .andExpect(jsonPath("$.isActive").value(true))
            .andExpect(jsonPath("$.sortOrder").value(1))
            .andExpect(jsonPath("$.colourHex").value(hexFor(type)))
            .andReturn()
            .getResponse()
            .getContentAsString();

    UUID id = idIn(body);
    assertThat(auditEntry(id, "TERM_CREATED"))
        .isEqualTo(staffId + "|TERM|null|" + snapshot(type, "Red & gold", "red-gold", 1, true));
  }

  @Test
  void create_asOwner_returnsTheLocation() throws Exception {
    ResultActions result = create(asOwner(), TermType.CATEGORY, "Silk");

    UUID id = idIn(result.andReturn().getResponse().getContentAsString());
    result
        .andExpect(status().isCreated())
        .andExpect(header().string(HttpHeaders.LOCATION, PATH + "/" + id));
  }

  @Test
  void create_putsTheTermLastInItsOwnList() throws Exception {
    addTerm(TermType.CATEGORY, "Silk");
    addTerm(TermType.CATEGORY, "Cotton");
    addTerm(TermType.FABRIC, "Georgette");

    create(asOwner(), TermType.CATEGORY, "Designer").andExpect(jsonPath("$.sortOrder").value(3));
  }

  @Test
  void create_removesOuterSpacesFromTheName() throws Exception {
    create(asOwner(), TermType.CATEGORY, "  Silk ").andExpect(jsonPath("$.name").value("Silk"));
  }

  @Test
  void create_whenTheTermExists_isAConflict() throws Exception {
    addTerm(TermType.CATEGORY, "Silk");

    create(asStaff(), TermType.CATEGORY, "SILK")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("CONFLICT"))
        .andExpect(jsonPath("$.detail").value("\"Silk\" already exists in this list."));
  }

  @Test
  void create_whenTheTermIsTurnedOff_saysSo() throws Exception {
    UUID id = addTerm(TermType.CATEGORY, "Silk");
    turnOff(id);

    create(asStaff(), TermType.CATEGORY, "Silk")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("CONFLICT"))
        .andExpect(jsonPath("$.detail").value(containsString("turned off")));
  }

  @Test
  void create_withANameUsedByAnotherType_isAccepted() throws Exception {
    addTerm(TermType.CATEGORY, "Silk");

    create(asOwner(), TermType.FABRIC, "Silk").andExpect(status().isCreated());
  }

  @ParameterizedTest
  @MethodSource("invalidTerms")
  void create_withInvalidInput_namesTheField(String body, String field) throws Exception {
    send(post(PATH), asOwner(), body)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.errors[*].field", contains(field)));
  }

  static Stream<Arguments> invalidTerms() {
    return Stream.of(
        Arguments.of("{\"name\":\"Silk\"}", "type"),
        Arguments.of("{\"type\":\"CATEGORY\"}", "name"),
        Arguments.of("{\"type\":\"CATEGORY\",\"name\":\"  \"}", "name"),
        Arguments.of("{\"type\":\"CATEGORY\",\"name\":\"" + "a".repeat(201) + "\"}", "name"),
        Arguments.of("{\"type\":\"CATEGORY\",\"name\":\"పట్టు\"}", "name"),
        Arguments.of("{\"type\":\"COLOUR\",\"name\":\"Red\"}", "colourHex"),
        Arguments.of("{\"type\":\"COLOUR\",\"name\":\"Red\",\"colourHex\":\"red\"}", "colourHex"),
        Arguments.of(
            "{\"type\":\"COLOUR\",\"name\":\"Red\",\"colourHex\":\"#B3202A,#FFD700\"}",
            "colourHex"),
        Arguments.of(
            "{\"type\":\"FABRIC\",\"name\":\"Silk\",\"colourHex\":\"#B3202A\"}", "colourHex"));
  }

  @Test
  void create_withAnUnknownType_isInvalid() throws Exception {
    send(post(PATH), asOwner(), "{\"type\":\"SIZE\",\"name\":\"Large\"}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
  }

  @ParameterizedTest
  @EnumSource(TermType.class)
  void list_byType_returnsOnlyThatType(TermType type) throws Exception {
    for (TermType each : TermType.values()) {
      addTerm(each, "Name of " + each);
    }

    list("type=" + type)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[*].type", contains(type.name())))
        .andExpect(jsonPath("$.totalItems").value(1));
  }

  @Test
  void list_asStaff_isInTheOwnersOrderAndIncludesTermsThatAreOff() throws Exception {
    UUID silk = addTerm(TermType.CATEGORY, "Silk");
    UUID cotton = addTerm(TermType.CATEGORY, "Cotton");
    turnOff(silk);
    reorder(asOwner(), TermType.CATEGORY, List.of(cotton, silk));

    mockMvc
        .perform(get(PATH).with(asStaff()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[*].name", contains("Cotton", "Silk")))
        .andExpect(jsonPath("$.items[*].isActive", contains(true, false)));
  }

  @ParameterizedTest
  @CsvSource({"true, Cotton", "false, Silk"})
  void list_byActive_returnsOnlyMatchingTerms(boolean active, String name) throws Exception {
    turnOff(addTerm(TermType.CATEGORY, "Silk"));
    addTerm(TermType.CATEGORY, "Cotton");

    list("active=" + active).andExpect(jsonPath("$.items[*].name", contains(name)));
  }

  @ParameterizedTest
  @CsvSource({"SILK, Kanchipuram silk", "50%, 50% off", "a_b, a_b", "' puram ', Kanchipuram silk"})
  void list_byName_matchesPartOfItLiterally(String search, String name) throws Exception {
    addTerm(TermType.FABRIC, "Kanchipuram silk");
    addTerm(TermType.SALE_LABEL, "50% off");
    addTerm(TermType.SALE_LABEL, "500 rupees less");
    addTerm(TermType.CARE, "a_b");
    addTerm(TermType.CARE, "acb");

    mockMvc
        .perform(get(PATH).param("q", search).with(asOwner()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[*].name", contains(name)));
  }

  @Test
  void list_withEveryFilter_appliesThemTogether() throws Exception {
    addTerm(TermType.CATEGORY, "Silk");
    turnOff(addTerm(TermType.FABRIC, "Silk"));
    addTerm(TermType.FABRIC, "Raw silk");
    addTerm(TermType.FABRIC, "Cotton");

    list("type=FABRIC&active=true&q=silk")
        .andExpect(jsonPath("$.items[*].name", contains("Raw silk")));
  }

  @Test
  void list_isPaginated() throws Exception {
    addTerm(TermType.CATEGORY, "Silk");
    addTerm(TermType.CATEGORY, "Cotton");
    addTerm(TermType.CATEGORY, "Designer");

    list("page=1&size=2")
        .andExpect(jsonPath("$.items[*].name", contains("Designer")))
        .andExpect(jsonPath("$.page").value(1))
        .andExpect(jsonPath("$.size").value(2))
        .andExpect(jsonPath("$.totalItems").value(3))
        .andExpect(jsonPath("$.totalPages").value(2));
  }

  @Test
  void list_atTheLastPageAllowed_isEmpty() throws Exception {
    list("size=60&page=" + PageResponse.MAX_PAGE)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items", empty()));
  }

  @ParameterizedTest
  @CsvSource({
    "size=61, size",
    "size=0, size",
    "page=-1, page",
    "page=" + (PageResponse.MAX_PAGE + 1) + ", page",
    "page=2147483647, page",
    "type=SIZE, type"
  })
  void list_withAnInvalidParameter_namesIt(String query, String field) throws Exception {
    list(query)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.errors[*].field", contains(field)));
  }

  @Test
  void list_usesTwoQueriesWhateverTheNumberOfTerms() throws Exception {
    for (int number = 0; number < 5; number++) {
      addTerm(TermType.CATEGORY, "Category " + number);
    }

    long queries = queryCounter.countDuring(() -> list("size=3").andExpect(status().isOk()));

    assertThat(queries).isEqualTo(2);
  }

  @ParameterizedTest
  @EnumSource(TermType.class)
  void update_asOwner_changesEveryTypeAndKeepsTheSlug(TermType type) throws Exception {
    UUID id = addTerm(type, "Before");

    update(asOwner(), id, "After", false, type == TermType.COLOUR ? BLUE : null)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("After"))
        .andExpect(jsonPath("$.slug").value("before"))
        .andExpect(jsonPath("$.type").value(type.name()))
        .andExpect(jsonPath("$.isActive").value(false))
        .andExpect(jsonPath("$.colourHex", type == TermType.COLOUR ? is(BLUE) : nullValue()));
    list("active=false").andExpect(jsonPath("$.items[*].name", contains("After")));
  }

  @Test
  void update_recordsTheAdminAndTheOldAndNewValues() throws Exception {
    UUID id = addTerm(TermType.CATEGORY, "Silk");

    update(asOwner(), id, "Pure silk", false, null).andExpect(status().isOk());

    assertThat(auditEntry(id, "TERM_UPDATED"))
        .isEqualTo(
            ownerId
                + "|TERM|"
                + snapshot(TermType.CATEGORY, "Silk", "silk", 1, true)
                + "|"
                + snapshot(TermType.CATEGORY, "Pure silk", "silk", 1, false));
  }

  @Test
  void update_whenNothingChanges_recordsNothing() throws Exception {
    UUID id = addTerm(TermType.CATEGORY, "Silk");

    update(asOwner(), id, "Silk", true, null).andExpect(status().isOk());

    assertThat(auditCount("TERM_UPDATED")).isZero();
  }

  @Test
  void update_ofAColourWithoutItsHexValue_isInvalid() throws Exception {
    UUID id = addTerm(TermType.COLOUR, "Red");

    update(asOwner(), id, "Red", true, null)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[*].field", contains("colourHex")));
  }

  @Test
  void update_withoutIsActive_isInvalid() throws Exception {
    UUID id = addTerm(TermType.CATEGORY, "Silk");

    send(put(PATH + "/" + id), asOwner(), "{\"name\":\"Silk\"}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[*].field", contains("isActive")));
  }

  @Test
  void update_ofAnUnknownTerm_isNotFound() throws Exception {
    update(asOwner(), UUID.randomUUID(), "Silk", true, null)
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("NOT_FOUND"));
  }

  @Test
  void reorder_asOwner_changesTheOrderAndRecordsOneEntry() throws Exception {
    UUID silk = addTerm(TermType.CATEGORY, "Silk");
    UUID cotton = addTerm(TermType.CATEGORY, "Cotton");
    UUID designer = addTerm(TermType.CATEGORY, "Designer");

    reorder(asOwner(), TermType.CATEGORY, List.of(designer, silk, cotton))
        .andExpect(status().isNoContent());

    list("type=CATEGORY")
        .andExpect(jsonPath("$.items[*].name", contains("Designer", "Silk", "Cotton")));
    assertThat(auditCount("TERMS_REORDERED")).isEqualTo(1);
    assertThat(
            jdbcTemplate.queryForMap(
                """
                select admin_user_id, entity_type, entity_id, before ->> 'type' as type,
                       before ->> 'termIds' as old_order, after ->> 'termIds' as new_order
                from audit_log where action = 'TERMS_REORDERED'
                """))
        .containsEntry("admin_user_id", ownerId)
        .containsEntry("entity_type", "TERM")
        .containsEntry("entity_id", null)
        .containsEntry("type", "CATEGORY")
        .containsEntry("old_order", jsonArray(List.of(silk, cotton, designer)))
        .containsEntry("new_order", jsonArray(List.of(designer, silk, cotton)));
  }

  @Test
  void reorder_whenTheOrderIsTheSame_recordsNothing() throws Exception {
    UUID silk = addTerm(TermType.CATEGORY, "Silk");
    UUID cotton = addTerm(TermType.CATEGORY, "Cotton");

    reorder(asOwner(), TermType.CATEGORY, List.of(silk, cotton)).andExpect(status().isNoContent());

    assertThat(auditCount("TERMS_REORDERED")).isZero();
  }

  @Test
  void reorder_withoutEveryTermExactlyOnce_isInvalidAndChangesNothing() throws Exception {
    UUID silk = addTerm(TermType.CATEGORY, "Silk");
    UUID cotton = addTerm(TermType.CATEGORY, "Cotton");
    turnOff(cotton);
    UUID georgette = addTerm(TermType.FABRIC, "Georgette");

    for (List<UUID> termIds :
        List.of(
            List.<UUID>of(),
            List.of(silk),
            List.of(silk, silk),
            List.of(cotton, silk, silk),
            List.of(cotton, georgette),
            List.of(cotton, silk, georgette))) {
      reorder(asOwner(), TermType.CATEGORY, termIds)
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
          .andExpect(jsonPath("$.errors[*].field", contains("termIds")));
    }
    list("type=CATEGORY").andExpect(jsonPath("$.items[*].name", contains("Silk", "Cotton")));
    assertThat(auditCount("TERMS_REORDERED")).isZero();
  }

  @ParameterizedTest
  @EnumSource(TermType.class)
  void delete_asOwner_removesAnUnusedTermOfEveryType(TermType type) throws Exception {
    UUID id = addTerm(type, "Silk");

    mockMvc.perform(delete(PATH + "/" + id).with(asOwner())).andExpect(status().isNoContent());

    list("").andExpect(jsonPath("$.items", empty()));
    assertThat(auditEntry(id, "TERM_DELETED"))
        .isEqualTo(ownerId + "|TERM|" + snapshot(type, "Silk", "silk", 1, true) + "|null");
  }

  @ParameterizedTest
  @EnumSource(TermType.class)
  void delete_ofATermInUse_isAConflictAndKeepsIt(TermType type) throws Exception {
    UUID id = addTerm(type, "Silk");
    use(type, id);

    mockMvc
        .perform(delete(PATH + "/" + id).with(asOwner()))
        .andExpect(status().isConflict())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.code").value("CONFLICT"));

    list("type=" + type).andExpect(jsonPath("$.items[*].name", contains("Silk")));
    assertThat(auditCount("TERM_DELETED")).isZero();
  }

  @Test
  void delete_ofAnUnknownTerm_isNotFound() throws Exception {
    mockMvc
        .perform(delete(PATH + "/" + UUID.randomUUID()).with(asOwner()))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("NOT_FOUND"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"GET", "POST", "PUT", "PUT_ORDER", "DELETE"})
  void everyEndpoint_withoutAToken_isUnauthenticated(String endpoint) throws Exception {
    mockMvc
        .perform(validRequest(endpoint, addTerm(TermType.CATEGORY, "Silk")))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"GET", "POST", "PUT", "PUT_ORDER", "DELETE"})
  void everyEndpoint_withoutAnAdminRole_isForbidden(String endpoint) throws Exception {
    mockMvc
        .perform(
            validRequest(endpoint, addTerm(TermType.CATEGORY, "Silk")).with(as(staffId, "NONE")))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"PUT", "PUT_ORDER", "DELETE"})
  void ownerOnlyEndpoint_asStaff_isForbiddenAndChangesNothing(String endpoint) throws Exception {
    UUID id = addTerm(TermType.CATEGORY, "Silk");

    mockMvc
        .perform(validRequest(endpoint, id).with(asStaff()))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));

    list("")
        .andExpect(jsonPath("$.items", hasSize(1)))
        .andExpect(jsonPath("$.items[0].name").value("Silk"))
        .andExpect(jsonPath("$.items[0].isActive").value(true));
  }

  private MockHttpServletRequestBuilder validRequest(String endpoint, UUID termId) {
    return switch (endpoint) {
      case "GET" -> get(PATH);
      case "POST" -> json(post(PATH), "{\"type\":\"FABRIC\",\"name\":\"Georgette\"}");
      case "PUT" -> json(put(PATH + "/" + termId), "{\"name\":\"Changed\",\"isActive\":false}");
      case "PUT_ORDER" ->
          json(put(ORDER_PATH), "{\"type\":\"CATEGORY\",\"termIds\":[\"%s\"]}".formatted(termId));
      case "DELETE" -> delete(PATH + "/" + termId);
      default -> throw new IllegalArgumentException(endpoint);
    };
  }

  /** Points a saree at the term, the way its type is used. */
  private void use(TermType type, UUID termId) {
    if (type == TermType.COLOUR) {
      rows.insertVariant(rows.insertProduct("SR-1"), termId);
      return;
    }
    UUID variantId = rows.insertVariant();
    switch (type) {
      case CATEGORY -> jdbcTemplate.update("update product set category_id = ?", termId);
      case FABRIC -> jdbcTemplate.update("update product set fabric_id = ?", termId);
      case CARE -> jdbcTemplate.update("update product set care_id = ?", termId);
      case SALE_LABEL ->
          jdbcTemplate.update(
              "update product_variant set sale_label_id = ? where id = ?", termId, variantId);
      case OCCASION ->
          jdbcTemplate.update(
              "insert into product_term (product_id, term_id) select id, ? from product", termId);
      case COLOUR -> throw new IllegalStateException("handled above");
    }
  }

  private UUID addTerm(TermType type, String name) throws Exception {
    return idIn(
        create(asOwner(), type, name)
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString());
  }

  private void turnOff(UUID id) {
    jdbcTemplate.update("update term set is_active = false where id = ?", id);
  }

  private ResultActions create(RequestPostProcessor admin, TermType type, String name)
      throws Exception {
    return send(
        post(PATH),
        admin,
        "{\"type\":\"%s\",\"name\":\"%s\",\"colourHex\":%s}"
            .formatted(type, name, quoted(hexFor(type))));
  }

  private ResultActions update(
      RequestPostProcessor admin, UUID id, String name, boolean active, String colourHex)
      throws Exception {
    return send(
        put(PATH + "/" + id),
        admin,
        "{\"name\":\"%s\",\"isActive\":%s,\"colourHex\":%s}"
            .formatted(name, active, quoted(colourHex)));
  }

  private ResultActions reorder(RequestPostProcessor admin, TermType type, List<UUID> termIds)
      throws Exception {
    return send(
        put(ORDER_PATH),
        admin,
        "{\"type\":\"%s\",\"termIds\":%s}".formatted(type, jsonArray(termIds)));
  }

  private ResultActions list(String query) throws Exception {
    return mockMvc.perform(get(PATH + "?" + query).with(asOwner()));
  }

  private ResultActions send(
      MockHttpServletRequestBuilder request, RequestPostProcessor admin, String body)
      throws Exception {
    return mockMvc.perform(json(request, body).with(admin));
  }

  private static MockHttpServletRequestBuilder json(
      MockHttpServletRequestBuilder request, String body) {
    return request.contentType(MediaType.APPLICATION_JSON).content(body);
  }

  private RequestPostProcessor asOwner() {
    return as(ownerId, OWNER);
  }

  private RequestPostProcessor asStaff() {
    return as(staffId, STAFF);
  }

  private static RequestPostProcessor as(UUID adminId, String role) {
    return jwt()
        .jwt(token -> token.subject(adminId.toString()))
        .authorities(new SimpleGrantedAuthority("ROLE_" + role));
  }

  /** The one entry for a term and action, as admin, entity type, old values and new values. */
  private String auditEntry(UUID termId, String action) {
    return jdbcTemplate.queryForObject(
        """
        select concat(admin_user_id, '|', entity_type, '|', coalesce(before::text, 'null'), '|',
                      coalesce(after::text, 'null'))
        from audit_log where entity_id = ? and action = ?
        """,
        String.class,
        termId,
        action);
  }

  private long auditCount(String action) {
    Long count =
        jdbcTemplate.queryForObject(
            "select count(*) from audit_log where action = ?", Long.class, action);
    return count == null ? 0 : count;
  }

  /** The logged values, in the form Postgres prints jsonb. */
  private String snapshot(TermType type, String name, String slug, int sortOrder, boolean active) {
    return jdbcTemplate.queryForObject(
        "select jsonb_strip_nulls(?::jsonb)::text",
        String.class,
        "{\"type\":\"%s\",\"name\":\"%s\",\"slug\":\"%s\",\"sortOrder\":%d,\"isActive\":%s,\"colourHex\":%s}"
            .formatted(type, name, slug, sortOrder, active, quoted(hexFor(type))));
  }

  private static String hexFor(TermType type) {
    return type == TermType.COLOUR ? RED : null;
  }

  private static String quoted(String value) {
    return value == null ? "null" : "\"" + value + "\"";
  }

  private static String jsonArray(List<UUID> ids) {
    return ids.stream().map(id -> "\"" + id + "\"").collect(Collectors.joining(", ", "[", "]"));
  }

  private static UUID idIn(String body) {
    return UUID.fromString(JsonPath.read(body, "$.id"));
  }
}
