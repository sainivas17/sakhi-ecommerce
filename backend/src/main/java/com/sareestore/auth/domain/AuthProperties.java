package com.sareestore.auth.domain;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * How long admin sign-ins last (SPEC §7.3).
 *
 * @param accessTokenLifetime how long an access token is valid
 * @param refreshTokenLifetime how long a refresh token is valid; renewed on each rotation
 * @param maxSessionLength how long after login a session ends, whatever the activity
 * @param reuseGrace how long the most recently rotated refresh token may be presented again
 * @param refreshCookieSecure whether the refresh cookie needs HTTPS; false only in {@code local}
 */
@Validated
@ConfigurationProperties("sareestore.auth")
public record AuthProperties(
    @NotNull @DurationMin(seconds = 1) Duration accessTokenLifetime,
    @NotNull @DurationMin(seconds = 1) Duration refreshTokenLifetime,
    @NotNull @DurationMin(seconds = 1) Duration maxSessionLength,
    @NotNull @DurationMin Duration reuseGrace,
    @NotNull Boolean refreshCookieSecure) {}
