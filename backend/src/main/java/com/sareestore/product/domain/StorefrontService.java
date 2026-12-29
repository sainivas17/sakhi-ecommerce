package com.sareestore.product.domain;

import com.sareestore.product.persistence.ProductRepository;
import com.sareestore.product.persistence.ProductVariantRepository;
import com.sareestore.settings.domain.SettingsService;
import com.sareestore.taxonomy.domain.TermSearchService;
import com.sareestore.taxonomy.domain.TermType;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sarees as shoppers see them (SPEC §5.1, §7.2): published products and their active variants.
 *
 * <p>Each request takes several queries. Repeatable read lets them all see the same data, so a sale
 * or an edit in between cannot make them disagree.
 */
@Service
public class StorefrontService {

  private static final int MAX_SIMILAR = 8;

  private final ProductRepository productRepository;
  private final ProductVariantRepository productVariantRepository;
  private final StorefrontSarees storefrontSarees;
  private final TermSearchService termSearchService;
  private final SettingsService settingsService;
  private final Clock clock;

  StorefrontService(
      ProductRepository productRepository,
      ProductVariantRepository productVariantRepository,
      StorefrontSarees storefrontSarees,
      TermSearchService termSearchService,
      SettingsService settingsService,
      Clock clock) {
    this.productRepository = productRepository;
    this.productVariantRepository = productVariantRepository;
    this.storefrontSarees = storefrontSarees;
    this.termSearchService = termSearchService;
    this.settingsService = settingsService;
    this.clock = clock;
  }

  /** Each product at most once. A filter with only unknown slugs matches nothing. */
  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public Page<StorefrontSaree> list(StorefrontFilter filter, ProductSort sort, int page, int size) {
    Pageable pageable = PageRequest.of(page, size);
    Map<TermType, Set<UUID>> termIds = termSearchService.idsBySlug(filter.slugs());
    boolean onlyUnknownSlugs =
        filter.slugs().entrySet().stream()
            .anyMatch(
                asked -> !asked.getValue().isEmpty() && termIds.get(asked.getKey()).isEmpty());
    if (onlyUnknownSlugs) {
      return Page.empty(pageable);
    }
    StorefrontCriteria criteria = criteria(filter, termIds, Instant.now(clock));
    Page<Product> products = productRepository.findAll(criteria.sortedBy(sort), pageable);
    return new PageImpl<>(
        storefrontSarees.summaries(
            products.getContent(), criteria.variantFilter(), criteria.words().keySet()),
        pageable,
        products.getTotalElements());
  }

  /**
   * One saree, also when it sold out too long ago to be listed.
   *
   * @throws ProductNotFoundException if there is no such saree or it is not published
   */
  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public StorefrontSaree get(String slug) {
    return storefrontSarees.detail(published(slug), Instant.now(clock));
  }

  /**
   * Listed sarees of the same category: available ones first, then those nearest in price.
   *
   * @throws ProductNotFoundException if there is no such saree or it is not published
   */
  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public List<StorefrontSaree> similarTo(String slug) {
    Product product = published(slug);
    Instant now = Instant.now(clock);
    long price =
        StorefrontSaree.minPricePaise(
            productVariantRepository.findActiveWithColours(Set.of(product.id())), now);
    StorefrontCriteria sameCategory =
        StorefrontCriteria.ofCategory(product.categoryId(), now, soldOutAfter(now));
    List<Product> similar =
        productRepository.findBy(
            sameCategory.nearestTo(product.id(), price), query -> query.limit(MAX_SIMILAR).all());
    return storefrontSarees.summaries(similar, sameCategory.variantFilter(), Set.of());
  }

  /**
   * One entry per variant, in the order asked for and showing that variant. Those that shoppers
   * cannot see are skipped.
   */
  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public List<StorefrontSaree> lookup(List<UUID> variantIds) {
    if (variantIds.isEmpty()) {
      return List.of();
    }
    Map<UUID, ProductVariant> visible =
        productVariantRepository.findVisible(variantIds).stream()
            .collect(Collectors.toMap(ProductVariant::id, Function.identity()));
    List<ProductVariant> shown =
        variantIds.stream().distinct().map(visible::get).filter(Objects::nonNull).toList();
    return storefrontSarees.summariesShowing(shown, Instant.now(clock));
  }

  /** Every published saree, because its page works even when it is no longer listed. */
  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public Page<SitemapEntry> sitemap(int page, int size) {
    return productRepository.findSitemapEntries(PageRequest.of(page, size));
  }

  private StorefrontCriteria criteria(
      StorefrontFilter filter, Map<TermType, Set<UUID>> termIds, Instant now) {
    return new StorefrontCriteria(
        termIds.getOrDefault(TermType.CATEGORY, Set.of()),
        termIds.getOrDefault(TermType.FABRIC, Set.of()),
        termIds.getOrDefault(TermType.OCCASION, Set.of()),
        filter.featured(),
        termSearchService.filterTermIdsByNamePart(SearchWords.in(filter.search())),
        new VariantFilter(
            termIds.getOrDefault(TermType.COLOUR, Set.of()),
            filter.minPricePaise(),
            filter.maxPricePaise(),
            filter.onSale(),
            now),
        soldOutAfter(now));
  }

  private Instant soldOutAfter(Instant now) {
    return now.minus(Duration.ofDays(settingsService.soldVisibleDays()));
  }

  private Product published(String slug) {
    return productRepository.findPublishedBySlug(slug).orElseThrow(ProductNotFoundException::new);
  }
}
