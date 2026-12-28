package com.sareestore.common.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.OptimisticLock;
import org.hibernate.annotations.UuidGenerator;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * The id and timestamps every table has (SPEC §6). All three are filled in on save.
 *
 * <p>Ids are UUID version 7: they start with the time they were made, so new rows go at the end of
 * the primary key index. That also makes them unsuitable as secrets (STANDARDS §2.5).
 */
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class BaseEntity {

  @Id
  @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
  private UUID id;

  @CreatedDate
  @Column(updatable = false)
  private Instant createdAt;

  /** Never the reason a version rises, so fields that leave the version alone can work. */
  @LastModifiedDate
  @OptimisticLock(excluded = true)
  private Instant updatedAt;

  public UUID id() {
    return id;
  }

  public Instant createdAt() {
    return createdAt;
  }

  public Instant updatedAt() {
    return updatedAt;
  }
}
