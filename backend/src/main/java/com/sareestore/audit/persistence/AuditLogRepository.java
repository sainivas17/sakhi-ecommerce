package com.sareestore.audit.persistence;

import com.sareestore.audit.domain.AuditLog;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;

public interface AuditLogRepository extends Repository<AuditLog, UUID> {

  AuditLog save(AuditLog entity);

  Optional<AuditLog> findById(UUID id);
}
