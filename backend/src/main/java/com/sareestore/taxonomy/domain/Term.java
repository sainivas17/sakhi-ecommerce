package com.sareestore.taxonomy.domain;

import com.sareestore.common.entity.BaseEntity;
import com.sareestore.common.error.InvalidFieldException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/**
 * One entry of an admin-managed list, such as the category "Silk", the colour "Red" or the sale
 * label "Festive offer". The type and slug never change, so shared filter links keep working.
 */
@Entity
public class Term extends BaseEntity {

  public static final int MAX_NAME_LENGTH = 200;

  private static final String COLOUR_HEX_FIELD = "colourHex";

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

  /**
   * A new term is active.
   *
   * @param colourHex what the swatch is drawn with: needed for a colour, null for other types
   * @throws InvalidFieldException if {@code colourHex} does not fit the type
   */
  public Term(TermType type, String name, String slug, int sortOrder, String colourHex) {
    requireHexOnlyForColours(type, colourHex);
    this.type = type;
    this.name = name;
    this.slug = slug;
    this.sortOrder = sortOrder;
    this.active = true;
    this.colourHex = colourHex;
  }

  /**
   * Changes what an owner may edit.
   *
   * @throws InvalidFieldException if {@code newColourHex} does not fit the type
   */
  public void edit(String newName, boolean newActive, String newColourHex) {
    requireHexOnlyForColours(type, newColourHex);
    name = newName;
    active = newActive;
    colourHex = newColourHex;
  }

  /** Terms are listed from the lowest position up. */
  public void moveTo(int position) {
    sortOrder = position;
  }

  private static void requireHexOnlyForColours(TermType type, String colourHex) {
    if (type == TermType.COLOUR && colourHex == null) {
      throw new InvalidFieldException(COLOUR_HEX_FIELD, "is required for a colour");
    }
    if (type != TermType.COLOUR && colourHex != null) {
      throw new InvalidFieldException(COLOUR_HEX_FIELD, "is only allowed for a colour");
    }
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
