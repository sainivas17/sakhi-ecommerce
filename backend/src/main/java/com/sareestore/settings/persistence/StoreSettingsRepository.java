package com.sareestore.settings.persistence;

import com.sareestore.settings.domain.StoreSettings;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface StoreSettingsRepository extends Repository<StoreSettings, UUID> {

  /** The only row, created by the first migration. */
  @Query("select settings from StoreSettings settings")
  StoreSettings load();
}
