package com.sareestore.settings.domain;

import com.sareestore.common.entity.BaseEntity;
import jakarta.persistence.Entity;

/** Store-wide settings. The migration creates the only row; the database refuses a second. */
@Entity
public class StoreSettings extends BaseEntity {

  private String storeName;

  private String whatsappNumber;

  private String contactPhone;

  private String address;

  private String openingHours;

  private int holdHours;

  private int pendingExpiryHours;

  private int soldVisibleDays;

  private int maxActiveReservationsPerPhone;

  /** For JPA. */
  protected StoreSettings() {}

  public String storeName() {
    return storeName;
  }

  public String whatsappNumber() {
    return whatsappNumber;
  }

  public String contactPhone() {
    return contactPhone;
  }

  public String address() {
    return address;
  }

  public String openingHours() {
    return openingHours;
  }

  public int holdHours() {
    return holdHours;
  }

  public int pendingExpiryHours() {
    return pendingExpiryHours;
  }

  public int soldVisibleDays() {
    return soldVisibleDays;
  }

  public int maxActiveReservationsPerPhone() {
    return maxActiveReservationsPerPhone;
  }
}
