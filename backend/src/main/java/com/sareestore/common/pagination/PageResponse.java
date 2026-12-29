package com.sareestore.common.pagination;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Page;

/** One page of a list, in the shape every list endpoint returns (SPEC §7.1). */
public record PageResponse<T>(
    @Schema(requiredMode = RequiredMode.REQUIRED) List<T> items,
    @Schema(requiredMode = RequiredMode.REQUIRED) int page,
    @Schema(requiredMode = RequiredMode.REQUIRED) int size,
    @Schema(requiredMode = RequiredMode.REQUIRED) long totalItems,
    @Schema(requiredMode = RequiredMode.REQUIRED) int totalPages) {

  public static final String FIRST_PAGE = "0";
  public static final String DEFAULT_SIZE = "24";
  public static final int MAX_SIZE = 60;

  /** Beyond it, the position of a page's last row does not fit in an int. */
  public static final int MAX_PAGE = Integer.MAX_VALUE / MAX_SIZE - 1;

  public PageResponse {
    items = List.copyOf(items);
  }

  public static <S, T> PageResponse<T> from(Page<S> page, Function<S, T> toItem) {
    return new PageResponse<>(
        page.getContent().stream().map(toItem).toList(),
        page.getNumber(),
        page.getSize(),
        page.getTotalElements(),
        page.getTotalPages());
  }
}
