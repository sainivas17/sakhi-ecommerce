package com.sareestore.common.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.DefaultCorsProcessor;
import org.springframework.web.servlet.HandlerExceptionResolver;

/** Refuses a disallowed origin through the global error handler instead of with plain text. */
final class ProblemCorsProcessor extends DefaultCorsProcessor {

  private final HandlerExceptionResolver exceptionResolver;

  ProblemCorsProcessor(HandlerExceptionResolver exceptionResolver) {
    this.exceptionResolver = exceptionResolver;
  }

  @Override
  public boolean processRequest(
      CorsConfiguration configuration, HttpServletRequest request, HttpServletResponse response)
      throws IOException {
    boolean allowed = super.processRequest(configuration, request, response);
    if (!allowed) {
      exceptionResolver.resolveException(
          request, response, null, new AccessDeniedException("Origin not allowed"));
    }
    return allowed;
  }

  /** Writes nothing: {@link #processRequest} sends the response. */
  @Override
  protected void rejectRequest(ServerHttpResponse response) {}
}
