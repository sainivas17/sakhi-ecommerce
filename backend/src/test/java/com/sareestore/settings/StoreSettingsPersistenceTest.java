package com.sareestore.settings;

import static org.assertj.core.api.Assertions.assertThat;

import com.sareestore.settings.domain.StoreSettings;
import com.sareestore.settings.persistence.StoreSettingsRepository;
import com.sareestore.support.AbstractPersistenceTest;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class StoreSettingsPersistenceTest extends AbstractPersistenceTest {

  private final StoreSettingsRepository storeSettingsRepository;

  @Autowired
  StoreSettingsPersistenceTest(
      EntityManager entityManager, StoreSettingsRepository storeSettingsRepository) {
    super(entityManager);
    this.storeSettingsRepository = storeSettingsRepository;
  }

  @Test
  void load_afterMigration_returnsTheDefaults() {
    StoreSettings settings = storeSettingsRepository.load();

    assertThat(settings.storeName()).isEqualTo("Saree Store");
    assertThat(settings.whatsappNumber()).isNull();
    assertThat(settings.contactPhone()).isNull();
    assertThat(settings.address()).isNull();
    assertThat(settings.holdHours()).isEqualTo(48);
    assertThat(settings.pendingExpiryHours()).isEqualTo(72);
    assertThat(settings.soldVisibleDays()).isEqualTo(7);
    assertThat(settings.maxActiveReservationsPerPhone()).isEqualTo(3);
  }
}
