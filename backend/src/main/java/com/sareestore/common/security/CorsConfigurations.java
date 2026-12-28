package com.sareestore.common.security;

import com.sareestore.common.web.RequestIdFilter;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/** The CORS allow-list (SPEC §11): cookies are accepted from the admin origin only. */
final class CorsConfigurations {

  private static final String ALL_API_PATHS = "/api/**";

  private static final List<String> METHODS =
      List.of(
          HttpMethod.GET.name(),
          HttpMethod.POST.name(),
          HttpMethod.PUT.name(),
          HttpMethod.PATCH.name(),
          HttpMethod.DELETE.name());

  private CorsConfigurations() {}

  static CorsConfigurationSource from(WebSecurityProperties properties) {
    CorsConfiguration admin = allowing(List.of(properties.adminOrigin()));
    admin.setAllowCredentials(true);
    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration(AdminAccess.PATH_PREFIX + "/**", admin);
    source.registerCorsConfiguration(ALL_API_PATHS, allowing(properties.corsAllowedOrigins()));
    return source;
  }

  private static CorsConfiguration allowing(List<String> origins) {
    CorsConfiguration configuration = new CorsConfiguration();
    configuration.setAllowedOrigins(origins);
    configuration.setAllowedMethods(METHODS);
    configuration.setAllowedHeaders(
        List.of(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE, RequestIdFilter.HEADER));
    configuration.setExposedHeaders(
        List.of(HttpHeaders.LOCATION, HttpHeaders.RETRY_AFTER, RequestIdFilter.HEADER));
    return configuration;
  }
}
