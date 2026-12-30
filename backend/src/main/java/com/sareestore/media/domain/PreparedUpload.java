package com.sareestore.media.domain;

import java.net.URI;
import java.time.Instant;

/** Permission to upload one file straight to storage. */
public record PreparedUpload(URI uploadUrl, String storageKey, Instant expiresAt) {}
