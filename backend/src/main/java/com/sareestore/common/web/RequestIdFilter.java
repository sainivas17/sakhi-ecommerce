package com.sareestore.common.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Gives every request an id, puts it in the logging context and echoes it in the response.
 *
 * <p>A caller-supplied {@value #HEADER} is reused only if it is short and safe to log; otherwise a
 * new one is generated, so clients cannot inject text into the logs.
 *
 * <p>The filter also runs on the container's error dispatch (errors raised outside Spring MVC) and
 * reuses the id stored on the request, so error logs and the response keep the original id.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestIdFilter extends OncePerRequestFilter {

  public static final String HEADER = "X-Request-Id";
  public static final String MDC_KEY = "requestId";
  static final String REQUEST_ATTRIBUTE = RequestIdFilter.class.getName() + ".requestId";

  private static final Pattern SAFE_REQUEST_ID = Pattern.compile("[A-Za-z0-9-]{1,64}");

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    String requestId = resolveRequestId(request);
    request.setAttribute(REQUEST_ATTRIBUTE, requestId);
    String previous = MDC.get(MDC_KEY);
    MDC.put(MDC_KEY, requestId);
    response.setHeader(HEADER, requestId);
    try {
      filterChain.doFilter(request, response);
    } finally {
      restore(previous);
    }
  }

  /** Puts back what a nested error dispatch found, so the outer request keeps its id. */
  private static void restore(String previous) {
    if (previous == null) {
      MDC.remove(MDC_KEY);
    } else {
      MDC.put(MDC_KEY, previous);
    }
  }

  @Override
  protected boolean shouldNotFilterErrorDispatch() {
    return false;
  }

  @Override
  protected void doFilterNestedErrorDispatch(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    doFilterInternal(request, response, filterChain);
  }

  private static String resolveRequestId(HttpServletRequest request) {
    if (request.getAttribute(REQUEST_ATTRIBUTE) instanceof String existing) {
      return existing;
    }
    String supplied = request.getHeader(HEADER);
    if (supplied != null && SAFE_REQUEST_ID.matcher(supplied).matches()) {
      return supplied;
    }
    return UUID.randomUUID().toString();
  }
}
