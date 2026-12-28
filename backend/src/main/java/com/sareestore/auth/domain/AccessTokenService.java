package com.sareestore.auth.domain;

import com.sareestore.common.security.JwtConfiguration;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

/** Issues the short-lived JWT the admin app sends with each request (SPEC §7.3). */
@Service
public class AccessTokenService {

  /** JWT times are whole seconds, so a shorter token would expire as it is issued. */
  private static final Duration SHORTEST_LIFETIME = Duration.ofSeconds(1);

  private final JwtEncoder jwtEncoder;
  private final AuthProperties properties;
  private final Clock clock;

  public AccessTokenService(JwtEncoder jwtEncoder, AuthProperties properties, Clock clock) {
    this.jwtEncoder = jwtEncoder;
    this.properties = properties;
    this.clock = clock;
  }

  /** The token does not outlive the session it belongs to. */
  public AccessToken issue(AdminUser admin, Instant sessionEndsAt) {
    Instant now = clock.instant();
    Duration validFor = lifetimeWithin(Duration.between(now, sessionEndsAt));
    JwtClaimsSet claims =
        JwtClaimsSet.builder()
            .issuer(JwtConfiguration.ISSUER)
            .subject(admin.id().toString())
            .claim(JwtConfiguration.ROLE_CLAIM, admin.role().name())
            .issuedAt(now)
            .expiresAt(now.plus(validFor))
            .build();
    JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
    String value = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    return new AccessToken(value, validFor);
  }

  private Duration lifetimeWithin(Duration sessionRemaining) {
    Duration lifetime = properties.accessTokenLifetime();
    Duration capped = sessionRemaining.compareTo(lifetime) < 0 ? sessionRemaining : lifetime;
    return capped.compareTo(SHORTEST_LIFETIME) < 0 ? SHORTEST_LIFETIME : capped;
  }
}
