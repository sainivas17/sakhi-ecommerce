package com.sareestore.auth.api;

import com.sareestore.auth.domain.AuthenticationService;
import com.sareestore.auth.domain.SessionEndedException;
import com.sareestore.auth.domain.SignIn;
import com.sareestore.common.openapi.OpenApiConfiguration;
import com.sareestore.common.security.AdminAccess;
import com.sareestore.common.security.AdminTokens;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Admin sign-in (SPEC §7.3, Auth). */
@Tag(name = "Admin auth")
@RestController
@RequestMapping(path = AuthController.PATH, produces = MediaType.APPLICATION_JSON_VALUE)
public class AuthController {

  static final String PATH = AdminAccess.PATH_PREFIX + "/auth";

  private final AuthenticationService authenticationService;
  private final RefreshCookies refreshCookies;
  private final AdminOriginCheck adminOriginCheck;

  public AuthController(
      AuthenticationService authenticationService,
      RefreshCookies refreshCookies,
      AdminOriginCheck adminOriginCheck) {
    this.authenticationService = authenticationService;
    this.refreshCookies = refreshCookies;
    this.adminOriginCheck = adminOriginCheck;
  }

  @Operation(
      operationId = "login",
      summary = "Sign in",
      description = "Returns an access token and sets the refresh token cookie.")
  @ApiResponse(responseCode = "200", description = "Signed in")
  @ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(
      responseCode = "401",
      description = "UNAUTHENTICATED: wrong email or password, or inactive admin",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(
      responseCode = "429",
      description = "RATE_LIMITED: wait for the seconds in Retry-After",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @PreAuthorize(AdminAccess.PUBLIC)
  @PostMapping("/login")
  public ResponseEntity<LoginResponse> login(
      @Valid @RequestBody LoginRequest login,
      @Parameter(hidden = true) @RequestHeader(name = HttpHeaders.USER_AGENT, required = false)
          String userAgent,
      HttpServletRequest request) {
    SignIn signIn =
        authenticationService.login(
            login.email(), login.password(), request.getRemoteAddr(), userAgent);
    return withRefreshCookie(signIn).body(LoginResponse.from(signIn));
  }

  @Operation(
      operationId = "refresh",
      summary = "Get a new access token",
      description =
          "Uses the refresh token cookie and replaces it. Only the admin app's origin may call it.")
  @ApiResponse(responseCode = "200", description = "Refreshed")
  @ApiResponse(
      responseCode = "401",
      description = "UNAUTHENTICATED: the session has ended",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(
      responseCode = "403",
      description = "FORBIDDEN: wrong or missing Origin",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @PreAuthorize(AdminAccess.PUBLIC)
  @PostMapping("/refresh")
  public ResponseEntity<RefreshResponse> refresh(
      @Parameter(hidden = true) @CookieValue(name = RefreshCookies.NAME, required = false)
          String refreshToken,
      @Parameter(hidden = true) @RequestHeader(name = HttpHeaders.ORIGIN, required = false)
          String origin,
      @Parameter(hidden = true) @RequestHeader(name = HttpHeaders.USER_AGENT, required = false)
          String userAgent) {
    adminOriginCheck.verify(origin);
    String presented = Optional.ofNullable(refreshToken).orElseThrow(SessionEndedException::new);
    SignIn signIn = authenticationService.refresh(presented, userAgent);
    return withRefreshCookie(signIn).body(RefreshResponse.from(signIn.accessToken()));
  }

  @Operation(
      operationId = "logout",
      summary = "Sign out",
      description = "Ends this session and clears its cookie. Safe to call when signed out.")
  @ApiResponse(responseCode = "204", description = "Signed out")
  @PreAuthorize(AdminAccess.PUBLIC)
  @PostMapping("/logout")
  public ResponseEntity<Void> logout(
      @Parameter(hidden = true) @CookieValue(name = RefreshCookies.NAME, required = false)
          String refreshToken) {
    Optional.ofNullable(refreshToken).ifPresent(authenticationService::logout);
    return ResponseEntity.noContent()
        .header(HttpHeaders.SET_COOKIE, refreshCookies.cleared().toString())
        .build();
  }

  @Operation(operationId = "me", summary = "The signed-in admin")
  @ApiResponse(responseCode = "200", description = "The signed-in admin")
  @ApiResponse(
      responseCode = "401",
      description = "UNAUTHENTICATED",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(
      responseCode = "403",
      description = "FORBIDDEN",
      content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
  @SecurityRequirement(name = OpenApiConfiguration.ACCESS_TOKEN)
  @PreAuthorize(AdminAccess.ANY_ADMIN)
  @GetMapping("/me")
  public AdminUserResponse me(@Parameter(hidden = true) @AuthenticationPrincipal Jwt accessToken) {
    UUID adminUserId = AdminTokens.adminUserId(accessToken);
    return AdminUserResponse.from(authenticationService.currentAdmin(adminUserId));
  }

  private ResponseEntity.BodyBuilder withRefreshCookie(SignIn signIn) {
    return ResponseEntity.ok()
        .header(HttpHeaders.SET_COOKIE, refreshCookies.carrying(signIn.refreshToken()).toString());
  }
}
