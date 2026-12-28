package com.sareestore.auth.persistence;

import com.sareestore.auth.domain.AdminUser;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

public interface AdminUserRepository extends Repository<AdminUser, UUID> {

  AdminUser save(AdminUser entity);

  Optional<AdminUser> findById(UUID id);

  Optional<AdminUser> findByEmail(String email);

  /** Holds the row until the transaction ends, so one admin's token changes happen in turn. */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select admin from AdminUser admin where admin.id = :id")
  Optional<AdminUser> findByIdForUpdate(@Param("id") UUID id);

  @Query("select count(admin) > 0 from AdminUser admin")
  boolean anyExist();
}
