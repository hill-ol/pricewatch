package io.github.hillol.pricewatch.service;

import io.github.hillol.pricewatch.model.AppUser;
import io.github.hillol.pricewatch.model.PriceCheck;
import io.github.hillol.pricewatch.model.WatchedItem;
import io.github.hillol.pricewatch.repository.AppUserRepository;
import io.github.hillol.pricewatch.repository.PriceCheckRepository;
import io.github.hillol.pricewatch.repository.PromoCodeRepository;
import io.github.hillol.pricewatch.repository.WatchedItemRepository;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Everything the app can do to watched items, always for one user: another person's item is
 * treated as missing. Knows nothing about HTTP: it throws {@link ItemNotFoundException} rather
 * than picking a status code, and the controller decides how that looks to a client.
 */
@Service
public class WatchedItemService {

  public static final int MAX_ITEMS_PER_USER = 25;
  public static final int MAX_ITEMS_PER_DEMO = 8;

  private final WatchedItemRepository items;
  private final PriceCheckRepository priceChecks;
  private final PromoCodeRepository codes;
  private final AppUserRepository users;

  public WatchedItemService(
      WatchedItemRepository items, PriceCheckRepository priceChecks, PromoCodeRepository codes,
      AppUserRepository users) {
    this.items = items;
    this.priceChecks = priceChecks;
    this.codes = codes;
    this.users = users;
  }

  /** Oldest first, so the dashboard order is stable between reloads. */
  @Transactional(readOnly = true)
  public List<WatchedItem> findAll(long userId) {
    return items.findByOwnerId(userId, Sort.by("id"));
  }

  @Transactional
  public WatchedItem create(
      long userId, String storeDomain, String variantId, String name, BigDecimal targetPrice, String productUrl) {
    AppUser owner = users.getReferenceById(userId);
    int limit = owner.isDemo() ? MAX_ITEMS_PER_DEMO : MAX_ITEMS_PER_USER;
    if (items.countByOwnerId(userId) >= limit) {
      throw new ItemLimitException(limit);
    }
    WatchedItem item = new WatchedItem(storeDomain, variantId, name, targetPrice, productUrl);
    item.setOwner(owner);
    return items.save(item);
  }

  /** See {@link WatchedItem#updateTargetPrice} for how this re-arms the alert. */
  @Transactional
  public WatchedItem updateTargetPrice(long userId, long id, BigDecimal newTarget) {
    WatchedItem item = find(userId, id);
    item.updateTargetPrice(newTarget);
    return items.save(item);
  }

  /** Price checks and codes first, because each one references the item. */
  @Transactional
  public void delete(long userId, long id) {
    WatchedItem item = find(userId, id);
    priceChecks.deleteByWatchedItem(item);
    codes.deleteByWatchedItem(item);
    items.delete(item);
  }

  @Transactional(readOnly = true)
  public List<PriceCheck> history(long userId, long id) {
    return priceChecks.findByWatchedItemOrderByCheckedAtAsc(find(userId, id));
  }

  private WatchedItem find(long userId, long id) {
    return items.findByIdAndOwnerId(id, userId).orElseThrow(() -> new ItemNotFoundException(id));
  }
}
