package com.sareestore.common.error;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Handles errors raised outside Spring MVC (rejected URLs, exceptions in servlet filters, container
 * {@code sendError} calls), which the servlet container forwards to {@value #PATH}. Replaces Spring
 * Boot's default error JSON so these responses are Problem Details with a {@code code} too, and
 * never echo the request path.
 *
 * <p>Hidden from the OpenAPI document: it is not part of the API, and the document is the source of
 * the generated client. A direct request (no error to report) gets 404, not a false 500.
 */
@Hidden
@RestController
public class ProblemErrorController implements ErrorController {

  public static final String PATH = "/error";

  private static final Logger LOG = LoggerFactory.getLogger(ProblemErrorController.class);

  @RequestMapping(PATH)
  ResponseEntity<ProblemDetail> error(HttpServletRequest request) {
    HttpStatusCode status = statusOf(request);
    if (status.is5xxServerError()
        && request.getAttribute(RequestDispatcher.ERROR_EXCEPTION) instanceof Throwable failure) {
      LOG.error("Unhandled exception outside Spring MVC", failure);
    }
    return ResponseEntity.status(status)
        .contentType(MediaType.APPLICATION_PROBLEM_JSON)
        .body(Problems.forFrameworkStatus(status));
  }

  private static HttpStatusCode statusOf(HttpServletRequest request) {
    if (request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE) instanceof Integer code) {
      return HttpStatusCode.valueOf(code);
    }
    return HttpStatus.NOT_FOUND;
  }
}
