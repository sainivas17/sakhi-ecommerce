package com.sareestore.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.sareestore.support.AbstractIntegrationTest;
import com.sareestore.support.AdminAccounts;
import com.sareestore.support.MutableClock;
import jakarta.servlet.http.Cookie;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Admin sign-in over HTTP (SPEC §7.3, §11). */
@Import(AuthControllerIntegrationTest.OwnerOnlyController.class)
class AuthControllerIntegrationTest extends AbstractIntegrationTest {

  private static final String AUTH_PATH = "/api/v1/admin/auth";
  private static final String OWNER_ONLY_PATH = "/api/v1/admin/test/owner-only";
  private static final String COOKIE_NAME = "admin_refresh_token";
  private static final String ADMIN_ORIGIN = "https://admin.example.com";
  private static final String STORE_ORIGIN = "https://store.example.com";
  private static final String EMAIL = "owner@example.com";
  private static final String STAFF_EMAIL = "staff@example.com";
  private static final String WRONG_PASSWORD = "wrong-password";
  private static final long ACCESS_TOKEN_SECONDS = 900;
  private static final int REFRESH_TOKEN_SECONDS = 259_200;

  /** Rate limits outlive a test, so each test calls from an address of its own. */
  private static final AtomicInteger NEXT_IP = new AtomicInteger(1);

  private final MockMvc mockMvc;
  private final MutableClock clock;
  private final AdminAccounts accounts;
  private final String clientIp = "10.0.0." + NEXT_IP.getAndIncrement();

  private UUID ownerId;

  @Autowired
  AuthControllerIntegrationTest(
      MockMvc mockMvc,
      MutableClock clock,
      JdbcTemplate jdbcTemplate,
      PasswordEncoder passwordEncoder) {
    this.mockMvc = mockMvc;
    this.clock = clock;
    this.accounts = new AdminAccounts(jdbcTemplate, passwordEncoder);
  }

  @BeforeEach
  void addAdmins() {
    ownerId = accounts.add(EMAIL, "OWNER");
    accounts.add(STAFF_EMAIL, "STAFF");
  }

  @AfterEach
  void deleteAdmins() {
    accounts.deleteAll();
  }

  @Test
  void login_withCorrectPassword_returnsAnAccessTokenAndTheAdmin() throws Exception {
    login(EMAIL, AdminAccounts.PASSWORD)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.accessToken").isNotEmpty())
        .andExpect(jsonPath("$.expiresIn").value(ACCESS_TOKEN_SECONDS))
        .andExpect(jsonPath("$.user.id").value(ownerId.toString()))
        .andExpect(jsonPath("$.user.email").value(EMAIL))
        .andExpect(jsonPath("$.user.role").value("OWNER"))
        .andExpect(content().string(not(Matchers.containsStringIgnoringCase("hash"))));
  }

  @Test
  void login_setsAProtectedRefreshCookieThatLastsAsLongAsTheToken() throws Exception {
    login(EMAIL, AdminAccounts.PASSWORD)
        .andExpect(cookie().httpOnly(COOKIE_NAME, true))
        .andExpect(cookie().secure(COOKIE_NAME, true))
        .andExpect(cookie().sameSite(COOKIE_NAME, "Strict"))
        .andExpect(cookie().path(COOKIE_NAME, AUTH_PATH))
        .andExpect(cookie().maxAge(COOKIE_NAME, REFRESH_TOKEN_SECONDS));
  }

  @Test
  void login_ignoresTheCaseOfTheEmail() throws Exception {
    login("Owner@Example.com", AdminAccounts.PASSWORD).andExpect(status().isOk());
  }

  @Test
  void login_withWrongPassword_returnsUnauthenticated() throws Exception {
    login(EMAIL, WRONG_PASSWORD)
        .andExpect(status().isUnauthorized())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
        .andExpect(cookie().doesNotExist(COOKIE_NAME));
  }

  @Test
  void login_withUnknownEmailOrInactiveAdmin_givesTheSameAnswerAsAWrongPassword() throws Exception {
    String wrongPassword = bodyOf(login(EMAIL, WRONG_PASSWORD));
    String unknownEmail = bodyOf(login("nobody@example.com", AdminAccounts.PASSWORD));
    accounts.deactivate(ownerId);
    String inactive = bodyOf(login(EMAIL, AdminAccounts.PASSWORD));

    assertThat(unknownEmail).isEqualTo(wrongPassword);
    assertThat(inactive).isEqualTo(wrongPassword);
  }

  @Test
  void login_withAPasswordOver72Bytes_returnsValidationFailed() throws Exception {
    login(EMAIL, "é".repeat(37))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.errors[0].field").value("password"));
  }

  @Test
  void login_withoutAnEmail_returnsValidationFailed() throws Exception {
    login("", AdminAccounts.PASSWORD)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors[0].field").value("email"));
  }

  @Test
  void login_afterFiveFailures_isRateLimitedEvenWithTheCorrectPassword() throws Exception {
    failLogins(5, EMAIL);

    login(EMAIL, AdminAccounts.PASSWORD)
        .andExpect(status().isTooManyRequests())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.code").value("RATE_LIMITED"))
        .andExpect(header().string(HttpHeaders.RETRY_AFTER, "180"));
  }

  @Test
  void login_withForgedForwardedFor_isStillRateLimited() throws Exception {
    failLogins(5, EMAIL);

    mockMvc
        .perform(
            post(AUTH_PATH + "/login")
                .with(request -> {
                  request.setRemoteAddr(clientIp);
                  return request;
                })
                .header("X-Forwarded-For", "203.0.113.9")
                .contentType(MediaType.APPLICATION_JSON)
                .content(credentials(EMAIL, AdminAccounts.PASSWORD)))
        .andExpect(status().isTooManyRequests());
  }

  @Test
  void refresh_withTheCookie_returnsAnAccessTokenAndReplacesTheCookie() throws Exception {
    Cookie first = signIn(EMAIL);

    MockHttpServletResponse response =
        refresh(first)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessToken").isNotEmpty())
            .andExpect(jsonPath("$.expiresIn").value(ACCESS_TOKEN_SECONDS))
            .andExpect(cookie().maxAge(COOKIE_NAME, REFRESH_TOKEN_SECONDS))
            .andReturn()
            .getResponse();

    assertThat(refreshCookie(response).getValue()).isNotEqualTo(first.getValue());
  }

  @Test
  void refresh_withARotatedTokenAfterTheGrace_returnsUnauthenticatedAndEndsTheSession()
      throws Exception {
    Cookie first = signIn(EMAIL);
    Cookie second = refreshCookie(refresh(first).andReturn().getResponse());
    clock.advance(Duration.ofSeconds(11));

    refresh(first)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

    refresh(second).andExpect(status().isUnauthorized());
  }

  @Test
  void refresh_withoutACookie_returnsUnauthenticated() throws Exception {
    mockMvc
        .perform(post(AUTH_PATH + "/refresh").header(HttpHeaders.ORIGIN, ADMIN_ORIGIN))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
  }

  @Test
  void refresh_withoutAnOrigin_returnsForbidden() throws Exception {
    mockMvc
        .perform(post(AUTH_PATH + "/refresh").cookie(signIn(EMAIL)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
  }

  @Test
  void refresh_fromTheStorefrontOrigin_isForbiddenAndLeavesTheTokenUsable() throws Exception {
    Cookie token = signIn(EMAIL);

    mockMvc
        .perform(
            post(AUTH_PATH + "/refresh").cookie(token).header(HttpHeaders.ORIGIN, STORE_ORIGIN))
        .andExpect(status().isForbidden())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));

    refresh(token).andExpect(status().isOk());
  }

  @Test
  void refresh_withAnExpiredAccessTokenAttached_stillWorks() throws Exception {
    MockHttpServletResponse signedIn = signInResponse(EMAIL);
    clock.advance(Duration.ofHours(1));

    mockMvc
        .perform(
            post(AUTH_PATH + "/refresh")
                .cookie(refreshCookie(signedIn))
                .header(HttpHeaders.ORIGIN, ADMIN_ORIGIN)
                .header(HttpHeaders.AUTHORIZATION, bearer(signedIn)))
        .andExpect(status().isOk());
  }

  @Test
  void refresh_nearTheSessionLimit_shortensTheCookieAndTheAccessToken() throws Exception {
    Cookie token = signIn(EMAIL);
    for (int day = 1; day < 90; day++) {
      clock.advance(Duration.ofDays(1));
      token = refreshCookie(refresh(token).andReturn().getResponse());
    }
    clock.advance(Duration.ofDays(1).minusMinutes(5));

    refresh(token)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.expiresIn").value(300))
        .andExpect(cookie().maxAge(COOKIE_NAME, 300));
  }

  @Test
  void logout_endsTheSessionAndClearsTheCookie() throws Exception {
    Cookie token = signIn(EMAIL);

    mockMvc
        .perform(post(AUTH_PATH + "/logout").cookie(token))
        .andExpect(status().isNoContent())
        .andExpect(cookie().maxAge(COOKIE_NAME, 0))
        .andExpect(cookie().path(COOKIE_NAME, AUTH_PATH));

    refresh(token).andExpect(status().isUnauthorized());
  }

  @Test
  void logout_whenAlreadySignedOut_succeeds() throws Exception {
    mockMvc.perform(post(AUTH_PATH + "/logout")).andExpect(status().isNoContent());
  }

  @Test
  void me_withAnAccessToken_returnsTheAdmin() throws Exception {
    getWithToken(AUTH_PATH + "/me", signInResponse(STAFF_EMAIL))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.email").value(STAFF_EMAIL))
        .andExpect(jsonPath("$.name").value("Admin"))
        .andExpect(jsonPath("$.role").value("STAFF"));
  }

  @Test
  void me_withoutAToken_returnsUnauthenticated() throws Exception {
    mockMvc
        .perform(get(AUTH_PATH + "/me"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
  }

  @Test
  void me_withAnExpiredToken_returnsUnauthenticated() throws Exception {
    MockHttpServletResponse signedIn = signInResponse(EMAIL);
    clock.advance(Duration.ofSeconds(ACCESS_TOKEN_SECONDS + 1));

    getWithToken(AUTH_PATH + "/me", signedIn)
        .andExpect(status().isUnauthorized())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
  }

  @Test
  void me_withATamperedToken_returnsUnauthenticated() throws Exception {
    String[] parts = bearer(signInResponse(EMAIL)).split("\\.", -1);
    String forged = parts[0] + "." + parts[1] + "." + "A".repeat(parts[2].length());

    mockMvc
        .perform(get(AUTH_PATH + "/me").header(HttpHeaders.AUTHORIZATION, forged))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void me_afterTheAdminWasDeactivated_returnsUnauthenticated() throws Exception {
    MockHttpServletResponse signedIn = signInResponse(EMAIL);
    accounts.deactivate(ownerId);

    getWithToken(AUTH_PATH + "/me", signedIn).andExpect(status().isUnauthorized());
  }

  @Test
  void ownerOnlyEndpoint_asStaff_returnsForbidden() throws Exception {
    getWithToken(OWNER_ONLY_PATH, signInResponse(STAFF_EMAIL))
        .andExpect(status().isForbidden())
        .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
  }

  @Test
  void ownerOnlyEndpoint_asOwner_isAllowed() throws Exception {
    getWithToken(OWNER_ONLY_PATH, signInResponse(EMAIL)).andExpect(status().isOk());
  }

  @Test
  void preflight_fromTheAdminOrigin_allowsCredentials() throws Exception {
    preflight(AUTH_PATH + "/refresh", ADMIN_ORIGIN)
        .andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ADMIN_ORIGIN))
        .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true"));
  }

  @Test
  void preflight_fromTheStorefrontToTheAdminApi_isRefused() throws Exception {
    preflight(AUTH_PATH + "/refresh", STORE_ORIGIN)
        .andExpect(status().isForbidden())
        .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
  }

  @Test
  void preflight_fromTheStorefrontToThePublicApi_isAllowedWithoutCredentials() throws Exception {
    preflight("/api/v1/products", STORE_ORIGIN)
        .andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, STORE_ORIGIN))
        .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS));
  }

  private void failLogins(int times, String email) throws Exception {
    for (int attempt = 0; attempt < times; attempt++) {
      login(email, WRONG_PASSWORD).andExpect(status().isUnauthorized());
    }
  }

  private ResultActions login(String email, String password) throws Exception {
    return mockMvc.perform(
        post(AUTH_PATH + "/login")
            .with(request -> {
              request.setRemoteAddr(clientIp);
              return request;
            })
            .contentType(MediaType.APPLICATION_JSON)
            .content(credentials(email, password)));
  }

  private static String credentials(String email, String password) {
    return "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password);
  }

  private MockHttpServletResponse signInResponse(String email) throws Exception {
    return login(email, AdminAccounts.PASSWORD)
        .andExpect(status().isOk())
        .andReturn()
        .getResponse();
  }

  private Cookie signIn(String email) throws Exception {
    return refreshCookie(signInResponse(email));
  }

  private ResultActions refresh(Cookie token) throws Exception {
    return mockMvc.perform(
        post(AUTH_PATH + "/refresh").cookie(token).header(HttpHeaders.ORIGIN, ADMIN_ORIGIN));
  }

  private ResultActions getWithToken(String path, MockHttpServletResponse signedIn)
      throws Exception {
    return mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, bearer(signedIn)));
  }

  private ResultActions preflight(String path, String origin) throws Exception {
    return mockMvc.perform(
        options(path)
            .header(HttpHeaders.ORIGIN, origin)
            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"));
  }

  private static Cookie refreshCookie(MockHttpServletResponse response) {
    Cookie cookie = response.getCookie(COOKIE_NAME);
    assertThat(cookie).isNotNull();
    return cookie;
  }

  private static String bearer(MockHttpServletResponse signedIn) throws Exception {
    String accessToken = JsonPath.read(signedIn.getContentAsString(), "$.accessToken");
    return "Bearer " + accessToken;
  }

  private static String bodyOf(ResultActions result) throws Exception {
    return result.andReturn().getResponse().getContentAsString();
  }

  /** Stands in for the owner-only endpoints of later slices. */
  @RestController
  static class OwnerOnlyController {

    @PreAuthorize("hasRole('OWNER')")
    @GetMapping(OWNER_ONLY_PATH)
    String ownerOnly() {
      return "ok";
    }
  }
}
