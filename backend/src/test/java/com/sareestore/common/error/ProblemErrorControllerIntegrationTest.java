package com.sareestore.common.error;

import static org.assertj.core.api.Assertions.assertThat;

import com.sareestore.common.web.RequestIdFilter;
import com.sareestore.support.AbstractIntegrationTest;
import jakarta.servlet.Filter;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

/**
 * Errors raised outside Spring MVC go through the container's error dispatch, which MockMvc does
 * not perform, so these tests call the real server.
 */
class ProblemErrorControllerIntegrationTest extends AbstractIntegrationTest {

  /** A double slash is rejected by Spring Security's firewall before any controller runs. */
  private static final String FIREWALL_REJECTED_PATH = "/api/v1//rejected-marker";

  private static final String FAILING_FILTER_PATH = "/test/failing-filter";
  private static final String FILTER_FAILURE_MESSAGE = "SELECT * FROM secret_table";
  private static final String REQUEST_ID = "error-dispatch-1";

  private final HttpClient httpClient = HttpClient.newHttpClient();
  private final int port;

  @Autowired
  ProblemErrorControllerIntegrationTest(@LocalServerPort int port) {
    this.port = port;
  }

  @Test
  void requestRejectedOutsideMvc_returnsProblemDetailsWithCode() throws Exception {
    HttpResponse<String> response = get(FIREWALL_REJECTED_PATH);

    assertThat(response.statusCode()).isEqualTo(400);
    assertThat(response.headers().firstValue(HttpHeaders.CONTENT_TYPE))
        .hasValueSatisfying(
            type -> assertThat(type).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE));
    assertThat(response.body()).contains("\"code\":\"VALIDATION_FAILED\"");
  }

  @Test
  void requestRejectedOutsideMvc_doesNotEchoThePath() throws Exception {
    HttpResponse<String> response = get(FIREWALL_REJECTED_PATH);

    assertThat(response.body()).doesNotContain("rejected-marker");
  }

  @Test
  void exceptionInServletFilter_returnsInternalErrorWithoutLeakingTheMessage() throws Exception {
    HttpResponse<String> response = get(FAILING_FILTER_PATH);

    assertThat(response.statusCode()).isEqualTo(500);
    assertThat(response.body())
        .contains("\"code\":\"INTERNAL_ERROR\"")
        .doesNotContain("SELECT")
        .doesNotContain("Exception");
  }

  @Test
  @ExtendWith(OutputCaptureExtension.class)
  void exceptionInServletFilter_logsTheErrorWithTheOriginalRequestId(CapturedOutput output)
      throws Exception {
    HttpResponse<String> response = get(FAILING_FILTER_PATH);

    assertThat(response.headers().firstValue(RequestIdFilter.HEADER)).hasValue(REQUEST_ID);
    assertThat(output.getOut())
        .containsPattern("ERROR \\[" + REQUEST_ID + "\\].*ProblemErrorController");
  }

  @Test
  void directRequestToErrorPath_returnsNotFound() throws Exception {
    HttpResponse<String> response = get(ProblemErrorController.PATH);

    assertThat(response.statusCode()).isEqualTo(404);
    assertThat(response.body()).contains("\"code\":\"NOT_FOUND\"");
  }

  @Test
  void errorPath_isNotInTheOpenApiDocument() throws Exception {
    HttpResponse<String> response = get("/v3/api-docs");

    assertThat(response.statusCode()).isEqualTo(200);
    assertThat(response.body()).doesNotContain("\"" + ProblemErrorController.PATH + "\"");
  }

  private HttpResponse<String> get(String path) throws IOException, InterruptedException {
    HttpRequest request =
        HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
            .header(RequestIdFilter.HEADER, REQUEST_ID)
            .GET()
            .build();
    return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
  }

  /** A servlet filter that fails before Spring MVC is reached. */
  @TestConfiguration(proxyBeanMethods = false)
  static class FailingFilterConfiguration {

    @Bean
    FilterRegistrationBean<Filter> failingFilter() {
      Filter filter =
          (request, response, chain) -> {
            if (request instanceof HttpServletRequest http
                && FAILING_FILTER_PATH.equals(http.getRequestURI())) {
              throw new IllegalStateException(FILTER_FAILURE_MESSAGE);
            }
            chain.doFilter(request, response);
          };
      FilterRegistrationBean<Filter> registration = new FilterRegistrationBean<>(filter);
      registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 1);
      return registration;
    }
  }
}
