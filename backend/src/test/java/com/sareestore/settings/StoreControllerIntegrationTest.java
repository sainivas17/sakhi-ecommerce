package com.sareestore.settings;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sareestore.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** The shop's public details, without signing in (SPEC §7.2). */
@Transactional
class StoreControllerIntegrationTest extends AbstractIntegrationTest {

  private final MockMvc mockMvc;
  private final JdbcTemplate jdbcTemplate;

  @Autowired
  StoreControllerIntegrationTest(MockMvc mockMvc, JdbcTemplate jdbcTemplate) {
    this.mockMvc = mockMvc;
    this.jdbcTemplate = jdbcTemplate;
  }

  /** The strict comparison also proves that the other reservation rules are left out. */
  @Test
  void store_returnsOnlyWhatShoppersMayKnow() throws Exception {
    jdbcTemplate.update(
        "update store_settings set whatsapp_number = '+910000000000', address = '1 Main Road', opening_hours = 'Every day, 10 to 8'");

    mockMvc
        .perform(get("/api/v1/store"))
        .andExpect(status().isOk())
        .andExpect(
            content()
                .json(
                    """
                    {"storeName": "Saree Store", "whatsappNumber": "+910000000000",
                     "contactPhone": null, "address": "1 Main Road",
                     "openingHours": "Every day, 10 to 8", "holdHours": 48}
                    """,
                    JsonCompareMode.STRICT));
  }

  @Test
  void store_whenTheHoldTimeChanges_returnsTheNewOne() throws Exception {
    jdbcTemplate.update("update store_settings set hold_hours = 24");

    mockMvc.perform(get("/api/v1/store")).andExpect(jsonPath("$.holdHours").value(24));
  }
}
