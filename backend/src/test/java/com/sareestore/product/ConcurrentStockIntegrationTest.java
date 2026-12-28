package com.sareestore.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import com.sareestore.product.domain.InventoryService;
import com.sareestore.product.domain.StockAdjustment;
import com.sareestore.product.domain.StockCountChangedException;
import com.sareestore.product.domain.StockReason;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Two stock changes at the same moment. The first is held open until the database shows the second
 * waiting for its lock, so the overlap happens every time.
 */
class ConcurrentStockIntegrationTest extends AbstractCatalogueApiTest {

  private static final Duration TIMEOUT = Duration.ofSeconds(10);

  private final InventoryService inventoryService;
  private final TransactionTemplate transaction;

  @Autowired
  ConcurrentStockIntegrationTest(
      MockMvc mockMvc,
      JdbcTemplate jdbcTemplate,
      InventoryService inventoryService,
      PlatformTransactionManager transactionManager) {
    super(mockMvc, jdbcTemplate);
    this.inventoryService = inventoryService;
    this.transaction = new TransactionTemplate(transactionManager);
  }

  @Test
  void lastPiecesOfTwoColoursRemovedAtOnce_leaveTheProductSoldOut() throws Exception {
    UUID productId = addProduct("Temple");
    UUID red = addVariant(productId, 1, colour("red"));
    UUID blue = addVariant(productId, 1, colour("blue"));

    try (ExecutorService executor = Executors.newSingleThreadExecutor()) {
      Future<?> second = removeLastPieceWhileAnotherIsRemoved(executor, red, blue);
      second.get(TIMEOUT.toSeconds(), TimeUnit.SECONDS);
    }

    assertThat(soldOutAt(productId)).isNotNull();
  }

  @Test
  void samePieceRemovedTwiceAtOnce_isRemovedOnce() throws Exception {
    UUID productId = addProduct("Temple");
    UUID red = addVariant(productId, 1, colour("red"));

    try (ExecutorService executor = Executors.newSingleThreadExecutor()) {
      Future<?> second = removeLastPieceWhileAnotherIsRemoved(executor, red, red);

      assertThatThrownBy(() -> second.get(TIMEOUT.toSeconds(), TimeUnit.SECONDS))
          .hasCauseInstanceOf(StockCountChangedException.class);
    }

    assertThat(auditCount("STOCK_ADJUSTED")).isEqualTo(1);
  }

  /** Commits the first removal once the second one is waiting for it. */
  private Future<?> removeLastPieceWhileAnotherIsRemoved(
      ExecutorService executor, UUID firstVariantId, UUID secondVariantId) {
    return transaction.execute(status -> {
      removeLastPiece(firstVariantId);
      Future<?> second = executor.submit(() -> removeLastPiece(secondVariantId));
      await().atMost(TIMEOUT).until(this::aSessionWaitsForALock);
      return second;
    });
  }

  private void removeLastPiece(UUID variantId) {
    inventoryService.adjustStock(
        staffId, variantId, new StockAdjustment(-1, StockReason.DAMAGED, null, 1));
  }

  private boolean aSessionWaitsForALock() {
    return Boolean.TRUE.equals(
        jdbcTemplate.queryForObject(
            """
            select exists (select 1 from pg_stat_activity
                           where datname = current_database() and wait_event_type = 'Lock')
            """,
            Boolean.class));
  }
}
