package com.sareestore.media.domain;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * How photo uploads work (SPEC §7.3, Images).
 *
 * @param urlLifetime how long an upload URL can be used
 * @param pendingLifetime how long an uploaded file waits to be confirmed before it is deleted
 * @param cleanupCron when files that waited too long are deleted
 * @param maxConcurrentChecks how many photos are decoded at once, because each needs much memory
 */
@Validated
@ConfigurationProperties("sareestore.uploads")
public record UploadProperties(
    @NotNull Duration urlLifetime,
    @NotNull Duration pendingLifetime,
    @NotBlank String cleanupCron,
    @Positive int maxConcurrentChecks) {}
