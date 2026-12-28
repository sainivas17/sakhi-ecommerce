package com.sareestore.common.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sareestore.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

class SecurityIntegrationTest extends AbstractIntegrationTest {

  private static final String UNOPENED_PATH = "/api/v1/admin/products";

  private final MockMvc mockMvc;

  @Autowired
  SecurityIntegrationTest(MockMvc mockMvc) {
    this.mockMvc = mockMvc;
  }

  @Test
  void unopenedPath_withoutToken_returnsUnauthenticatedProblem() throws Exception {
    mockMvc
        .perform(get(UNOPENED_PATH))
        .andExpect(status().isUnauthorized())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
  }

  @Test
  @WithMockUser
  void unopenedPath_whenAuthenticated_isDeniedByDefault() throws Exception {
    mockMvc
        .perform(get(UNOPENED_PATH))
        .andExpect(status().isForbidden())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
  }

  @Test
  void openApiDocument_isPublic() throws Exception {
    mockMvc
        .perform(get("/v3/api-docs"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.openapi").isNotEmpty());
  }

  @Test
  void everyResponse_overHttps_carriesTheSecurityHeaders() throws Exception {
    mockMvc
        .perform(get(UNOPENED_PATH).secure(true))
        .andExpect(header().string("X-Content-Type-Options", "nosniff"))
        .andExpect(header().string("Referrer-Policy", "no-referrer"))
        .andExpect(header().exists("Strict-Transport-Security"))
        .andExpect(
            header()
                .string("Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'"));
  }

  @Test
  void swaggerUi_isNotBlockedByTheContentSecurityPolicy() throws Exception {
    mockMvc
        .perform(get("/swagger-ui/index.html"))
        .andExpect(status().isOk())
        .andExpect(header().doesNotExist("Content-Security-Policy"));
  }
}
