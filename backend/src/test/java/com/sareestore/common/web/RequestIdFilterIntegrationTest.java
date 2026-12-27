package com.sareestore.common.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;

import com.sareestore.support.AbstractIntegrationTest;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

class RequestIdFilterIntegrationTest extends AbstractIntegrationTest {

  private static final String ANY_PATH = "/actuator/health";
  private static final String UUID_PATTERN =
      "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";

  private final MockMvc mockMvc;

  @Autowired
  RequestIdFilterIntegrationTest(MockMvc mockMvc) {
    this.mockMvc = mockMvc;
  }

  @Test
  void request_withoutRequestId_getsAGeneratedOne() throws Exception {
    mockMvc
        .perform(get(ANY_PATH))
        .andExpect(header().string(RequestIdFilter.HEADER, Matchers.matchesPattern(UUID_PATTERN)));
  }

  @Test
  void request_withSafeRequestId_echoesIt() throws Exception {
    mockMvc
        .perform(get(ANY_PATH).header(RequestIdFilter.HEADER, "client-123"))
        .andExpect(header().string(RequestIdFilter.HEADER, "client-123"));
  }

  @Test
  void request_withUnsafeRequestId_replacesIt() throws Exception {
    mockMvc
        .perform(get(ANY_PATH).header(RequestIdFilter.HEADER, "bad id\nforged log line"))
        .andExpect(header().string(RequestIdFilter.HEADER, Matchers.matchesPattern(UUID_PATTERN)));
  }
}
