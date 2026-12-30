package com.sareestore.media.domain;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sareestore.support.AbstractIntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Storage is slow, so a transaction must never wait for it (STANDARDS §2.4). */
class UploadServiceTransactionTest extends AbstractIntegrationTest {

  private final UploadService uploadService;
  private final TransactionTemplate transaction;

  @Autowired
  UploadServiceTransactionTest(
      UploadService uploadService, PlatformTransactionManager transactionManager) {
    this.uploadService = uploadService;
    this.transaction = new TransactionTemplate(transactionManager);
  }

  @Test
  void storageCalls_insideATransaction_areRefused() {
    PendingUploadKey key = PendingUploadKey.createFor(UUID.randomUUID());

    assertRefused(() -> uploadService.prepare(key.variantId(), "image/png", 1));
    assertRefused(() -> uploadService.accept(key));
    assertRefused(() -> uploadService.forget(key));
  }

  private void assertRefused(Runnable storageCall) {
    assertThatThrownBy(() -> transaction.executeWithoutResult(status -> storageCall.run()))
        .isInstanceOf(IllegalTransactionStateException.class);
  }
}
