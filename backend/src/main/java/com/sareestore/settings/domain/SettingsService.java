package com.sareestore.settings.domain;

import com.sareestore.settings.persistence.StoreSettingsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The store-wide settings, also for other features. */
@Service
public class SettingsService {

  private final StoreSettingsRepository storeSettingsRepository;

  public SettingsService(StoreSettingsRepository storeSettingsRepository) {
    this.storeSettingsRepository = storeSettingsRepository;
  }

  @Transactional(readOnly = true)
  public StoreSettings current() {
    return storeSettingsRepository.load();
  }

  /** How many days a sold-out saree stays in the storefront's lists. */
  @Transactional(readOnly = true)
  public int soldVisibleDays() {
    return storeSettingsRepository.load().soldVisibleDays();
  }
}
