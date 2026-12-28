package com.sareestore.audit.domain;

import com.sareestore.audit.persistence.AuditLogRepository;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Records changes for the audit log. Called inside the transaction that makes the change. */
@Service
public class AuditService {

  private final AuditLogRepository auditLogRepository;

  public AuditService(AuditLogRepository auditLogRepository) {
    this.auditLogRepository = auditLogRepository;
  }

  /** Something the system created, rather than an admin. */
  @Transactional(propagation = Propagation.MANDATORY)
  public void recordSystemCreation(
      String action, String entityType, UUID entityId, Map<String, Object> after) {
    auditLogRepository.save(new AuditLog(null, action, entityType, entityId, null, after));
  }
}
