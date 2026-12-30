package com.sareestore.product;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Who may call the product endpoints (STANDARDS §2.6). */
class CatalogueAccessIntegrationTest extends AbstractCatalogueApiTest {

  private static final String ID = UUID.randomUUID().toString();

  @Autowired
  CatalogueAccessIntegrationTest(MockMvc mockMvc, JdbcTemplate jdbcTemplate) {
    super(mockMvc, jdbcTemplate);
  }

  @ParameterizedTest
  @CsvSource({
    "GET, /products",
    "POST, /products",
    "GET, /products/{id}",
    "PUT, /products/{id}",
    "POST, /products/{id}/publish",
    "POST, /products/{id}/unpublish",
    "POST, /products/{id}/archive",
    "POST, /products/{id}/variants",
    "PUT, /products/{id}/variants/order",
    "PUT, /products/{id}/pricing",
    "PUT, /variants/{id}",
    "DELETE, /variants/{id}",
    "POST, /variants/{id}/adjust-stock",
    "POST, /variants/{id}/images/upload-url",
    "POST, /variants/{id}/images",
    "PATCH, /variants/{id}/images/{id}",
    "PUT, /variants/{id}/images/order",
    "DELETE, /variants/{id}/images/{id}"
  })
  void everyEndpoint_needsATokenWithAnAdminRole(String method, String path) throws Exception {
    String url = "/api/v1/admin" + path.replace("{id}", ID);

    mockMvc
        .perform(request(HttpMethod.valueOf(method), url))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    send(HttpMethod.valueOf(method), url, "{}", "NONE")
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
  }
}
