package com.sareestore.taxonomy.domain;

import com.sareestore.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/** One filter value, such as the category "Silk" or the colour "Red". */
@Entity
public class Term extends BaseEntity {

  @Enumerated(EnumType.STRING)
  private TermType type;

  private String name;

  private String slug;

  private int sortOrder;

  @Column(name = "is_active")
  private boolean active;

  private String colourHex;

  /** For JPA. */
  protected Term() {}

  private Term(TermType type, String name, String slug, int sortOrder, String colourHex) {
    this.type = type;
    this.name = name;
    this.slug = slug;
    this.sortOrder = sortOrder;
    this.active = true;
    this.colourHex = colourHex;
  }

  public static Term of(TermType type, String name, String slug, int sortOrder) {
    return new Term(type, name, slug, sortOrder, null);
  }

  /** Colours also carry the hex value their swatch is drawn with. */
  public static Term colour(String name, String slug, int sortOrder, String colourHex) {
    return new Term(TermType.COLOUR, name, slug, sortOrder, colourHex);
  }

  public TermType type() {
    return type;
  }

  public String name() {
    return name;
  }

  public String slug() {
    return slug;
  }

  public int sortOrder() {
    return sortOrder;
  }

  public boolean isActive() {
    return active;
  }

  public String colourHex() {
    return colourHex;
  }
}
