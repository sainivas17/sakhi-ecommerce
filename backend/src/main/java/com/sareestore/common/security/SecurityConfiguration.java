package com.sareestore.common.security;

import com.sareestore.common.error.ProblemErrorController;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Arrays;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.header.writers.ContentSecurityPolicyHeaderWriter;
import org.springframework.security.web.header.writers.DelegatingRequestMatcherHeaderWriter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.NegatedRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.CorsFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Stateless, deny-by-default security (STANDARDS §2.6). Each feature opens its own public paths
 * here, and admin endpoints declare their role with {@link AdminAccess}.
 *
 * <p>Any path not explicitly opened is refused: 401 without credentials, 403 with them, even when
 * no endpoint exists there (so unopened paths never reveal whether they exist). 401 and 403 from
 * the filter chain are handed to the MVC exception resolver, so they come out of the same global
 * handler as every other error.
 *
 * <p>CSRF tokens are not needed: requests are authorised by a header, and the one call that relies
 * on a cookie alone (refresh) checks {@code Origin} on top of {@code SameSite=Strict}.
 */
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
public class SecurityConfiguration {

  private static final String[] PUBLIC_GET_PATHS = {
    "/actuator/health",
    "/v3/api-docs",
    "/v3/api-docs/**",
    "/swagger-ui.html",
    "/swagger-ui/**",
    "/api/v1/taxonomy",
    "/api/v1/store",
    "/api/v1/products",
    "/api/v1/products/*",
    "/api/v1/products/*/similar"
  };

  /** Only reads, but the ids need a body. */
  private static final String PUBLIC_LOOKUP_PATH = "/api/v1/products/lookup";

  private static final String SWAGGER_UI_PATHS = "/swagger-ui/**";

  /** Used without an access token (SPEC §7.3). */
  private static final String[] PUBLIC_AUTH_PATHS = {
    AdminAccess.PATH_PREFIX + "/auth/login",
    AdminAccess.PATH_PREFIX + "/auth/refresh",
    AdminAccess.PATH_PREFIX + "/auth/logout"
  };

  /** The API returns data, never pages, so a browser should load nothing on its behalf. */
  private static final String CONTENT_SECURITY_POLICY =
      "default-src 'none'; frame-ancestors 'none'";

  @Bean
  SecurityFilterChain apiSecurityFilterChain(
      HttpSecurity http,
      WebSecurityProperties properties,
      JwtAuthenticationConverter jwtAuthenticationConverter,
      @Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver) {
    AuthenticationEntryPoint entryPoint =
        (request, response, exception) ->
            exceptionResolver.resolveException(request, response, null, exception);
    AccessDeniedHandler accessDeniedHandler =
        (request, response, exception) ->
            exceptionResolver.resolveException(request, response, null, exception);
    return http.csrf(AbstractHttpConfigurer::disable)
        .httpBasic(AbstractHttpConfigurer::disable)
        .formLogin(AbstractHttpConfigurer::disable)
        .logout(AbstractHttpConfigurer::disable)
        .addFilter(corsFilter(properties, exceptionResolver))
        .headers(SecurityConfiguration::addHeaders)
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(requests ->
            requests
                .requestMatchers(HttpMethod.GET, PUBLIC_GET_PATHS)
                .permitAll()
                .requestMatchers(ProblemErrorController.PATH)
                .permitAll()
                .requestMatchers(HttpMethod.POST, PUBLIC_LOOKUP_PATH)
                .permitAll()
                .requestMatchers(HttpMethod.POST, PUBLIC_AUTH_PATHS)
                .permitAll()
                .requestMatchers(AdminAccess.PATH_PREFIX + "/**")
                .hasAnyRole(AdminAccess.ROLES)
                .anyRequest()
                .denyAll())
        .oauth2ResourceServer(server ->
            server
                .bearerTokenResolver(ignoringTokensOnPublicAuthPaths())
                .authenticationEntryPoint(entryPoint)
                .accessDeniedHandler(accessDeniedHandler)
                .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)))
        .exceptionHandling(handling ->
            handling.authenticationEntryPoint(entryPoint).accessDeniedHandler(accessDeniedHandler))
        .build();
  }

  private static CorsFilter corsFilter(
      WebSecurityProperties properties, HandlerExceptionResolver exceptionResolver) {
    CorsFilter filter = new CorsFilter(CorsConfigurations.from(properties));
    filter.setCorsProcessor(new ProblemCorsProcessor(exceptionResolver));
    return filter;
  }

  /** HSTS and {@code X-Content-Type-Options} are on by default. Swagger UI is a page, for dev. */
  private static void addHeaders(HeadersConfigurer<HttpSecurity> headers) {
    RequestMatcher notSwaggerUi =
        new NegatedRequestMatcher(PathPatternRequestMatcher.pathPattern(SWAGGER_UI_PATHS));
    headers
        .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.NO_REFERRER))
        .addHeaderWriter(
            new DelegatingRequestMatcherHeaderWriter(
                notSwaggerUi, new ContentSecurityPolicyHeaderWriter(CONTENT_SECURITY_POLICY)));
  }

  /** So an expired access token sent along with a refresh does not make the refresh fail. */
  private static BearerTokenResolver ignoringTokensOnPublicAuthPaths() {
    BearerTokenResolver delegate = new DefaultBearerTokenResolver();
    RequestMatcher publicAuthPath =
        new OrRequestMatcher(
            Arrays.stream(PUBLIC_AUTH_PATHS)
                .<RequestMatcher>map(PathPatternRequestMatcher::pathPattern)
                .toList());
    return (HttpServletRequest request) ->
        publicAuthPath.matches(request) ? null : delegate.resolve(request);
  }
}
