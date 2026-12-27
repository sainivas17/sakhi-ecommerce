package com.sareestore.common.error;

import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sareestore.support.AbstractIntegrationTest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Import(GlobalExceptionHandlerIntegrationTest.ErrorTestController.class)
class GlobalExceptionHandlerIntegrationTest extends AbstractIntegrationTest {

  private static final String BASE_PATH = "/test/errors";
  private static final String CONFLICT_DETAIL = "The sample resource is in use.";
  private static final String LEAKY_MESSAGE = "SELECT * FROM secret_table";

  private final MockMvc mockMvc;

  @Autowired
  GlobalExceptionHandlerIntegrationTest(MockMvc mockMvc) {
    this.mockMvc = mockMvc;
  }

  @Test
  void requestBody_whenFieldIsInvalid_returnsValidationFailedWithFieldErrors() throws Exception {
    mockMvc
        .perform(
            post(BASE_PATH + "/body")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.status").value(400))
        .andExpect(jsonPath("$.errors[0].field").value("name"))
        .andExpect(jsonPath("$.errors[0].message").isNotEmpty());
  }

  @Test
  void requestBody_whenJsonIsMalformed_returnsValidationFailedWithoutParserDetails()
      throws Exception {
    mockMvc
        .perform(
            post(BASE_PATH + "/body").contentType(MediaType.APPLICATION_JSON).content("{not json"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.detail").value(ErrorCode.VALIDATION_FAILED.defaultDetail()))
        .andExpect(jsonPath("$.errors").isArray())
        .andExpect(jsonPath("$.errors").isEmpty())
        .andExpect(content().string(not(Matchers.containsStringIgnoringCase("jackson"))));
  }

  @Test
  void requestParameter_whenMissing_returnsValidationFailedNamingTheParameter() throws Exception {
    mockMvc
        .perform(get(BASE_PATH + "/parameter"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.errors[0].field").value("size"))
        .andExpect(jsonPath("$.errors[0].message").value(GlobalExceptionHandler.REQUIRED_MESSAGE));
  }

  @Test
  void requestParameter_whenWrongType_returnsValidationFailedWithoutEchoingTheValue()
      throws Exception {
    mockMvc
        .perform(get(BASE_PATH + "/parameter").param("size", "echo-me"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.errors[0].field").value("size"))
        .andExpect(jsonPath("$.errors[0].message").value(GlobalExceptionHandler.WRONG_TYPE_MESSAGE))
        .andExpect(content().string(not(Matchers.containsString("echo-me"))));
  }

  @Test
  void requestBody_withUnsupportedMediaType_returnsRequestNotSupported() throws Exception {
    mockMvc
        .perform(post(BASE_PATH + "/body").contentType(MediaType.TEXT_PLAIN).content("name"))
        .andExpect(status().isUnsupportedMediaType())
        .andExpect(jsonPath("$.code").value("REQUEST_NOT_SUPPORTED"));
  }

  @Test
  void requestParameter_whenConstraintIsBroken_returnsValidationFailedWithParameterName()
      throws Exception {
    mockMvc
        .perform(get(BASE_PATH + "/parameter").param("size", "0"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.errors[0].field").value("size"));
  }

  @Test
  void applicationException_returnsItsCodeStatusAndMessage() throws Exception {
    mockMvc
        .perform(get(BASE_PATH + "/conflict"))
        .andExpect(status().isConflict())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.code").value("CONFLICT"))
        .andExpect(jsonPath("$.detail").value(CONFLICT_DETAIL));
  }

  @Test
  void unexpectedException_returnsInternalErrorWithoutLeakingTheMessage() throws Exception {
    mockMvc
        .perform(get(BASE_PATH + "/unexpected"))
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
        .andExpect(jsonPath("$.detail").value(ErrorCode.INTERNAL_ERROR.defaultDetail()))
        .andExpect(content().string(not(Matchers.containsString("SELECT"))))
        .andExpect(content().string(not(Matchers.containsString("Exception"))));
  }

  @Test
  void accessDeniedInController_returnsForbidden() throws Exception {
    mockMvc
        .perform(get(BASE_PATH + "/forbidden"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
  }

  @Test
  void unknownRoute_returnsNotFoundWithFixedDetail() throws Exception {
    mockMvc
        .perform(get(BASE_PATH + "/does-not-exist"))
        .andExpect(status().isNotFound())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.code").value("NOT_FOUND"))
        .andExpect(jsonPath("$.detail").value(ErrorCode.NOT_FOUND.defaultDetail()));
  }

  @Test
  void unsupportedMethod_returnsRequestNotSupported() throws Exception {
    mockMvc
        .perform(delete(BASE_PATH + "/conflict"))
        .andExpect(status().isMethodNotAllowed())
        .andExpect(jsonPath("$.code").value("REQUEST_NOT_SUPPORTED"));
  }

  record SampleRequest(@NotBlank String name) {}

  static final class SampleConflictException extends ApplicationException {

    private static final long serialVersionUID = 1L;

    SampleConflictException() {
      super(ErrorCode.CONFLICT, CONFLICT_DETAIL);
    }
  }

  /** Test-only endpoints that trigger each kind of error. */
  @RestController
  @RequestMapping(BASE_PATH)
  static class ErrorTestController {

    @PostMapping("/body")
    String body(@Valid @RequestBody SampleRequest request) {
      return request.name();
    }

    @GetMapping("/parameter")
    int parameter(@RequestParam @Min(1) int size) {
      return size;
    }

    @GetMapping("/conflict")
    void conflict() {
      throw new SampleConflictException();
    }

    @GetMapping("/unexpected")
    void unexpected() {
      throw new IllegalStateException(LEAKY_MESSAGE);
    }

    @GetMapping("/forbidden")
    void forbidden() {
      throw new AccessDeniedException("denied");
    }
  }

  /** Opens the test-only endpoints; the application chain denies everything else. */
  @TestConfiguration(proxyBeanMethods = false)
  static class ErrorTestSecurity {

    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE)
    SecurityFilterChain errorTestSecurityFilterChain(HttpSecurity http) {
      return http.securityMatcher(BASE_PATH + "/**")
          .csrf(AbstractHttpConfigurer::disable)
          .authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
          .build();
    }
  }
}
