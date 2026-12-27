package com.sareestore.common.web;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.FilterChain;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RequestIdFilterTest {

  private static final String REQUEST_ID = "abc-123";
  private static final String OUTER_REQUEST_ID = "outer-456";

  private final RequestIdFilter filter = new RequestIdFilter();

  @Test
  void doFilter_putsRequestIdInLoggingContextWhileHandling() throws Exception {
    AtomicReference<String> seenDuringRequest = new AtomicReference<>();
    FilterChain chain =
        (request, response) -> seenDuringRequest.set(MDC.get(RequestIdFilter.MDC_KEY));

    filter.doFilter(requestWithId(), new MockHttpServletResponse(), chain);

    assertThat(seenDuringRequest.get()).isEqualTo(REQUEST_ID);
  }

  @Test
  void doFilter_clearsLoggingContextAfterHandling() throws Exception {
    FilterChain chain = (request, response) -> {};

    filter.doFilter(requestWithId(), new MockHttpServletResponse(), chain);

    assertThat(MDC.get(RequestIdFilter.MDC_KEY)).isNull();
  }

  @Test
  void doFilter_whenNestedInAnotherRequest_restoresTheOuterRequestId() throws Exception {
    MDC.put(RequestIdFilter.MDC_KEY, OUTER_REQUEST_ID);
    FilterChain chain = (request, response) -> {};

    try {
      filter.doFilter(requestWithId(), new MockHttpServletResponse(), chain);

      assertThat(MDC.get(RequestIdFilter.MDC_KEY)).isEqualTo(OUTER_REQUEST_ID);
    } finally {
      MDC.remove(RequestIdFilter.MDC_KEY);
    }
  }

  @Test
  void doFilter_onErrorDispatch_reusesTheOriginalRequestId() throws Exception {
    MockHttpServletRequest errorDispatch = new MockHttpServletRequest();
    errorDispatch.setDispatcherType(DispatcherType.ERROR);
    errorDispatch.setAttribute(RequestIdFilter.REQUEST_ATTRIBUTE, REQUEST_ID);
    AtomicReference<String> seenDuringDispatch = new AtomicReference<>();
    FilterChain chain =
        (request, response) -> seenDuringDispatch.set(MDC.get(RequestIdFilter.MDC_KEY));

    filter.doFilter(errorDispatch, new MockHttpServletResponse(), chain);

    assertThat(seenDuringDispatch.get()).isEqualTo(REQUEST_ID);
  }

  private static MockHttpServletRequest requestWithId() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader(RequestIdFilter.HEADER, REQUEST_ID);
    return request;
  }
}
