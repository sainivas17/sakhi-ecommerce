package com.sareestore.audit.domain;

import com.sareestore.common.entity.BaseEntity;
import jakarta.persistence.Entity;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** A record of one change: who made it, and the state before and after. */
@Entity
public class AuditLog extends BaseEntity {

  private UUID adminUserId;

  private String action;

  private String entityType;

  private UUID entityId;

  @JdbcTypeCode(SqlTypes.JSON)
  private Map<String, Object> before;

  @JdbcTypeCode(SqlTypes.JSON)
  private Map<String, Object> after;

  /** For JPA. */
  protected AuditLog() {}

  /**
   * {@code adminUserId} is null when the system made the change. {@code entityId} is null when the
   * change covers a whole list. {@code before} is null for something new, {@code after} for
   * something removed.
   */
  public AuditLog(
      UUID adminUserId,
      String action,
      String entityType,
      UUID entityId,
      Map<String, Object> before,
      Map<String, Object> after) {
    this.adminUserId = adminUserId;
    this.action = action;
    this.entityType = entityType;
    this.entityId = entityId;
    this.before = before;
    this.after = after;
  }

  public UUID adminUserId() {
    return adminUserId;
  }

  public String action() {
    return action;
  }

  public String entityType() {
    return entityType;
  }

  public UUID entityId() {
    return entityId;
  }

  public Optional<Map<String, Object>> before() {
    return Optional.ofNullable(before);
  }

  public Optional<Map<String, Object>> after() {
    return Optional.ofNullable(after);
  }
}
