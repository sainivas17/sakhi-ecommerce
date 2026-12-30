package com.sareestore.product.api;

import com.sareestore.common.pagination.PageResponse;
import com.sareestore.media.domain.ImageDetails;
import com.sareestore.product.domain.ProductVariant;
import com.sareestore.product.domain.ProductWithVariants;
import com.sareestore.product.domain.VariantImageService;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

/** Adds the photos to what admins see, with one query however many sarees there are. */
@Component
class AdminResponses {

  private final VariantImageService variantImageService;

  AdminResponses(VariantImageService variantImageService) {
    this.variantImageService = variantImageService;
  }

  VariantResponse of(ProductVariant variant) {
    return VariantResponse.from(
        variant,
        variantImageService.imagesOf(Set.of(variant.id())).getOrDefault(variant.id(), List.of()));
  }

  ProductResponse of(ProductWithVariants saree) {
    return ProductResponse.from(saree, imagesOf(List.of(saree)));
  }

  PageResponse<ProductResponse> of(Page<ProductWithVariants> sarees) {
    Map<UUID, List<ImageDetails>> images = imagesOf(sarees.getContent());
    return PageResponse.from(sarees, saree -> ProductResponse.from(saree, images));
  }

  private Map<UUID, List<ImageDetails>> imagesOf(List<ProductWithVariants> sarees) {
    Set<UUID> variantIds =
        sarees.stream()
            .flatMap(saree -> saree.variants().stream())
            .map(ProductVariant::id)
            .collect(Collectors.toUnmodifiableSet());
    return variantIds.isEmpty() ? Map.of() : variantImageService.imagesOf(variantIds);
  }
}
