package com.sareestore.common.security;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Who may call the API from a browser, and which proxies are believed (SPEC §11, §13).
 *
 * @param corsAllowedOrigins origins that may call the public API
 * @param adminOrigin the only origin that may call the admin API and send its cookie
 * @param trustedProxies CIDR ranges whose {@code X-Forwarded-*} headers are used. {@code
 *     application.yaml} hands the value to Tomcat, which trusts every proxy if it is blank and
 *     reads a plain address as a regular expression; checking it here stops both at startup
 */
@Validated
@ConfigurationProperties("sareestore.web")
public record WebSecurityProperties(
    @NotEmpty
        List<
                @Pattern(
                    regexp = WebSecurityProperties.ORIGIN,
                    message = WebSecurityProperties.ORIGIN_MESSAGE)
                String>
            corsAllowedOrigins,
    @NotNull
        @Pattern(
            regexp = WebSecurityProperties.ORIGIN,
            message = WebSecurityProperties.ORIGIN_MESSAGE)
        String adminOrigin,
    @NotNull
        @Pattern(
            regexp = WebSecurityProperties.CIDR_LIST,
            message = "must be CIDR ranges separated by commas, such as 10.0.0.0/8")
        String trustedProxies) {

  static final String ORIGIN = "https?://[^/\\s]+";
  static final String ORIGIN_MESSAGE =
      "must be an origin without a trailing slash, such as https://admin.example.com";

  private static final String CIDR = "[0-9A-Fa-f:.]+/\\d{1,3}";
  static final String CIDR_LIST = CIDR + "(\\s*,\\s*" + CIDR + ")*";
}
