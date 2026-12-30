package com.sareestore.common.openapi;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sareestore.support.AbstractIntegrationTest;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Keeps the committed OpenAPI document, from which packages/api-client is generated, equal to the
 * API. {@code pnpm gen:api} runs this test with {@code -Dopenapi.write=true} to update the file.
 */
class OpenApiDocumentTest extends AbstractIntegrationTest {

  private static final Path COMMITTED = Path.of("../packages/api-client/openapi.json");

  private final MockMvc mockMvc;
  private final JsonMapper jsonMapper;

  @Autowired
  OpenApiDocumentTest(MockMvc mockMvc, JsonMapper jsonMapper) {
    this.mockMvc = mockMvc;
    this.jsonMapper = jsonMapper;
  }

  @Test
  void committedDocument_matchesTheApi() throws Exception {
    String current = jsonMapper.writerWithDefaultPrettyPrinter().writeValueAsString(document());
    current = current.replace("\r\n", "\n") + "\n";
    if (Boolean.getBoolean("openapi.write")) {
      Files.writeString(COMMITTED, current);
    }

    assertThat(committed())
        .as("packages/api-client/openapi.json is stale: run `pnpm gen:api` and commit the result")
        .isEqualTo(current);
  }

  @Test
  void enumsThatCanBeNull_listNullAsAValue() throws Exception {
    JsonNode schemas = document().path("components").path("schemas");

    for (String schema :
        List.of("VariantColourRequest", "VariantColourResponse", "StorefrontColour")) {
      assertThat(schemas.path(schema).path("properties").path("part").path("enum"))
          .as(schema)
          .anyMatch(JsonNode::isNull);
    }
  }

  private static String committed() throws IOException {
    return Files.exists(COMMITTED) ? Files.readString(COMMITTED) : "";
  }

  /** Without the server address, which differs per machine. */
  private JsonNode document() throws Exception {
    String body =
        mockMvc
            .perform(get("/v3/api-docs"))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString(UTF_8);
    ObjectNode document = (ObjectNode) jsonMapper.readTree(body);
    document.remove("servers");
    return document;
  }
}
