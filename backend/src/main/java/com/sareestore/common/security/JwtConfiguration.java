package com.sareestore.common.security;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;

/** Signing and checking of access tokens: HS256 with one shared key (SPEC §7.3). */
@Configuration(proxyBeanMethods = false)
public class JwtConfiguration {

  public static final String ISSUER = "saree-store";
  public static final String ROLE_CLAIM = "role";

  /** HS256 needs a key at least as long as its 256-bit hash. */
  static final int MIN_SECRET_BYTES = 32;

  private static final String KEY_ALGORITHM = "HmacSHA256";
  private static final String ROLE_PREFIX = "ROLE_";

  @Bean
  JwtEncoder jwtEncoder(JwtProperties properties) {
    return NimbusJwtEncoder.withSecretKey(signingKey(properties))
        .algorithm(MacAlgorithm.HS256)
        .build();
  }

  /** No clock skew is allowed: this application issues the tokens it checks. */
  @Bean
  JwtDecoder jwtDecoder(JwtProperties properties, Clock clock) {
    JwtTimestampValidator timestampValidator = new JwtTimestampValidator(Duration.ZERO);
    timestampValidator.setClock(clock);
    timestampValidator.setAllowEmptyExpiryClaim(false);
    NimbusJwtDecoder decoder =
        NimbusJwtDecoder.withSecretKey(signingKey(properties))
            .macAlgorithm(MacAlgorithm.HS256)
            .build();
    decoder.setJwtValidator(
        new DelegatingOAuth2TokenValidator<>(timestampValidator, new JwtIssuerValidator(ISSUER)));
    return decoder;
  }

  @Bean
  JwtAuthenticationConverter jwtAuthenticationConverter() {
    JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
    authorities.setAuthoritiesClaimName(ROLE_CLAIM);
    authorities.setAuthorityPrefix(ROLE_PREFIX);
    JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
    converter.setJwtGrantedAuthoritiesConverter(authorities);
    return converter;
  }

  private static SecretKey signingKey(JwtProperties properties) {
    String secret = properties.secret() == null ? "" : properties.secret();
    byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
    if (bytes.length < MIN_SECRET_BYTES) {
      throw new IllegalStateException(
          "JWT_SECRET must have at least %d bytes".formatted(MIN_SECRET_BYTES));
    }
    return new SecretKeySpec(bytes, KEY_ALGORITHM);
  }
}
