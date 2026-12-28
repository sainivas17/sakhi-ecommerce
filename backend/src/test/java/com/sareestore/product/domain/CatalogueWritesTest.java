package com.sareestore.product.domain;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;

import com.sareestore.product.persistence.ProductRepository;
import java.sql.SQLException;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DataIntegrityViolationException;

/** What happens when another request takes a code between the check and the write. */
class CatalogueWritesTest {

  private final ProductRepository productRepository = mock(ProductRepository.class);
  private final CatalogueWrites catalogueWrites = new CatalogueWrites(productRepository);

  @ParameterizedTest
  @ValueSource(strings = {"product_code_key", "product_variant_code_key", "product_slug_key"})
  void flush_whenACodeIsTakenMeanwhile_isAConflict(String constraint) {
    givenTheWriteBreaks(constraint);

    assertThatThrownBy(catalogueWrites::flush).isInstanceOf(CodeInUseException.class);
  }

  @Test
  void flush_whenAnotherDatabaseRuleIsBroken_isNotReportedAsACodeInUse() {
    givenTheWriteBreaks("product_variant_mrp_positive");

    assertThatThrownBy(catalogueWrites::flush).isInstanceOf(DataIntegrityViolationException.class);
  }

  private void givenTheWriteBreaks(String constraint) {
    willThrow(
            new DataIntegrityViolationException(
                "write failed",
                new ConstraintViolationException("write failed", new SQLException(), constraint)))
        .given(productRepository)
        .flush();
  }
}
