package com.sareestore.taxonomy;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.sareestore.audit.domain.AuditService;
import com.sareestore.taxonomy.domain.TermAlreadyExistsException;
import com.sareestore.taxonomy.domain.TermService;
import com.sareestore.taxonomy.domain.TermType;
import com.sareestore.taxonomy.persistence.TermRepository;
import java.sql.SQLException;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/** What happens when another request adds the same term between the check and the insert. */
class TermServiceTest {

  private static final UUID ADMIN_ID = UUID.randomUUID();

  private final TermRepository termRepository = mock(TermRepository.class);
  private final AuditService auditService = mock(AuditService.class);
  private final TermService termService = new TermService(termRepository, auditService);

  @Test
  void create_whenTheSameTermIsAddedMeanwhile_isAConflict() {
    givenTheInsertBreaks("term_type_slug_key");

    assertThatThrownBy(() -> termService.create(ADMIN_ID, TermType.CATEGORY, "Silk", null))
        .isInstanceOf(TermAlreadyExistsException.class);
    verifyNoInteractions(auditService);
  }

  @Test
  void create_whenAnotherDatabaseRuleIsBroken_isNotReportedAsADuplicate() {
    givenTheInsertBreaks("term_type_known");

    assertThatThrownBy(() -> termService.create(ADMIN_ID, TermType.CATEGORY, "Silk", null))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  private void givenTheInsertBreaks(String constraint) {
    given(termRepository.findByTypeAndSlug(any(), any())).willReturn(Optional.empty());
    willThrow(
            new DataIntegrityViolationException(
                "insert failed",
                new ConstraintViolationException("insert failed", new SQLException(), constraint)))
        .given(termRepository)
        .flush();
  }
}
