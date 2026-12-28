package com.sareestore.auth.domain;

/** What an admin may do. Only an owner can open settings and users (SPEC §9). */
public enum AdminRole {
  OWNER,
  STAFF
}
