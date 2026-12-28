package com.sareestore.audit;

import static org.assertj.core.api.Assertions.assertThat;

import com.sareestore.audit.domain.AuditLog;
import com.sareestore.audit.persistence.AuditLogRepository;
import com.sareestore.support.AbstractPersistenceTest;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class AuditLogPersistenceTest extends AbstractPersistenceTest {

  private final AuditLogRepository auditLogRepository;

  @Autowired
  AuditLogPersistenceTest(EntityManager entityManager, AuditLogRepository auditLogRepository) {
    super(entityManager);
    this.auditLogRepository = auditLogRepository;
  }

  @Test
  void systemChange_whenSaved_isReloadedWithItsBeforeAndAfterState() {
    UUID entityId = UUID.randomUUID();
    AuditLog saved =
        auditLogRepository.save(
            new AuditLog(
                null,
                "PRODUCT_PUBLISHED",
                "PRODUCT",
                entityId,
                Map.of("visibility", "DRAFT"),
                Map.of("visibility", "PUBLISHED", "tags", List.of("silk", "red"))));
    flushAndClear();

    AuditLog reloaded = auditLogRepository.findById(saved.id()).orElseThrow();

    assertThat(reloaded.adminUserId()).isNull();
    assertThat(reloaded.action()).isEqualTo("PRODUCT_PUBLISHED");
    assertThat(reloaded.entityType()).isEqualTo("PRODUCT");
    assertThat(reloaded.entityId()).isEqualTo(entityId);
    assertThat(reloaded.before()).contains(Map.of("visibility", "DRAFT"));
    assertThat(reloaded.after())
        .contains(Map.of("visibility", "PUBLISHED", "tags", List.of("silk", "red")));
  }

  @Test
  void creation_whenSaved_hasNoBeforeState() {
    AuditLog saved =
        auditLogRepository.save(
            new AuditLog(
                null, "TERM_CREATED", "TERM", UUID.randomUUID(), null, Map.of("name", "Silk")));
    flushAndClear();

    assertThat(auditLogRepository.findById(saved.id()).orElseThrow().before()).isEmpty();
  }
}
