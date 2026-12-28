package com.sareestore.product.domain;

import com.sareestore.common.error.FieldViolation;
import com.sareestore.media.domain.ImageService;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * What a product needs before shoppers may see it (SPEC §5.1). The name, code, colours and MRP are
 * not checked here, because no product or variant can be stored without them.
 */
@Component
class PublishRules {

  private final ImageService imageService;

  PublishRules(ImageService imageService) {
    this.imageService = imageService;
  }

  /**
   * Checks a product that is about to be published.
   *
   * @throws ProductNotPublishableException listing everything that is missing
   */
  void requireComplete(ProductWithVariants saree) {
    List<FieldViolation> missing = missingFrom(saree);
    if (!missing.isEmpty()) {
      throw ProductNotPublishableException.onPublish(missing);
    }
  }

  /**
   * Checks an edit, which must leave a published product complete. Drafts may be incomplete.
   *
   * @throws ProductNotPublishableException listing what the edit would leave missing
   */
  void requireStillComplete(ProductWithVariants saree) {
    if (!saree.product().isPublished()) {
      return;
    }
    List<FieldViolation> missing = missingFrom(saree);
    if (!missing.isEmpty()) {
      throw ProductNotPublishableException.onEdit(missing);
    }
  }

  private List<FieldViolation> missingFrom(ProductWithVariants saree) {
    List<FieldViolation> missing = new ArrayList<>();
    if (saree.product().categoryId() == null) {
      missing.add(new FieldViolation("categoryId", "is required"));
    }
    List<ProductVariant> active =
        saree.variants().stream().filter(ProductVariant::isActive).toList();
    if (active.isEmpty()) {
      missing.add(new FieldViolation("variants", "needs at least one colour that is turned on"));
      return missing;
    }
    Set<UUID> withImage =
        imageService.variantsWithDescribedImage(
            active.stream().map(ProductVariant::id).collect(Collectors.toUnmodifiableSet()));
    active.stream()
        .filter(variant -> !withImage.contains(variant.id()))
        .map(variant ->
            new FieldViolation("variants", variant.code() + " needs a photo with a description"))
        .forEach(missing::add);
    return missing;
  }
}
