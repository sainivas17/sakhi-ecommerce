package com.sareestore.product;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The error bodies with extra fields hold nothing the OpenAPI document leaves out (SPEC §7.1). */
class ProblemSchemaIntegrationTest extends AbstractCatalogueApiTest {

  private final JsonMapper jsonMapper;

  @Autowired
  ProblemSchemaIntegrationTest(MockMvc mockMvc, JdbcTemplate jdbcTemplate, JsonMapper jsonMapper) {
    super(mockMvc, jdbcTemplate);
    this.jsonMapper = jsonMapper;
  }

  @Test
  void stockConflict_isDocumented() throws Exception {
    UUID variantId = addVariant(addProduct("Temple"), 5, colour("red"));

    JsonNode problem =
        body(adjustStock(variantId, adjustment(1, 4)).andExpect(status().isConflict()));

    assertThat(problem.propertyNames()).contains("stockOnHand");
    expectDocumented(problem);
  }

  @Test
  void failedPublish_isDocumented() throws Exception {
    UUID productId = addProduct("Temple");

    JsonNode problem =
        body(
            post(PRODUCTS + "/" + productId + "/publish", Map.of())
                .andExpect(status().isConflict()));

    assertThat(problem.propertyNames()).contains("errors");
    expectDocumented(problem);
  }

  private void expectDocumented(JsonNode problem) throws Exception {
    JsonNode schema =
        body(mockMvc.perform(get("/v3/api-docs"))).at("/components/schemas/ProblemDetail");

    assertThat(schema.get("properties").propertyNames()).containsAll(problem.propertyNames());
    schema
        .get("required")
        .forEach(name -> assertThat(problem.propertyNames()).contains(name.asString()));
  }

  private JsonNode body(ResultActions result) throws Exception {
    return jsonMapper.readTree(result.andReturn().getResponse().getContentAsString(UTF_8));
  }
}
