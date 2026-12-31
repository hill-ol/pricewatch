package io.github.hillol.pricewatch.service.codes;

import io.github.hillol.pricewatch.model.PromoCode;
import io.github.hillol.pricewatch.model.PromoCodeSource;
import io.github.hillol.pricewatch.model.PromoCodeStatus;
import io.github.hillol.pricewatch.model.WatchedItem;
import io.github.hillol.pricewatch.repository.PromoCodeRepository;
import io.github.hillol.pricewatch.repository.WatchedItemRepository;
import io.github.hillol.pricewatch.service.ItemNotFoundException;
import io.github.hillol.pricewatch.service.PriceCheckService;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Discount codes for watched items. Store calls are slow, so nothing here holds a transaction
 * open across one: each repository call commits on its own, as in {@link PriceCheckService}.
 */
@Service
public class PromoCodeService {

  private static final Logger log = LoggerFactory.getLogger(PromoCodeService.class);

  private final WatchedItemRepository items;
  private final PromoCodeRepository codes;
  private final CodeVerifier verifier;

  public PromoCodeService(WatchedItemRepository items, PromoCodeRepository codes, CodeVerifier verifier) {
    this.items = items;
    this.codes = codes;
    this.verifier = verifier;
  }

  public record Change(PromoCode code, WatchedItem item) {}

  public List<PromoCode> list(long userId, long itemId) {
    return codes.findByWatchedItemOrderByAddedAtAsc(findOwned(userId, itemId));
  }

  /** Checks the code with the store right away. Adding a code that's already there checks it again. */
  public Change add(long userId, long itemId, String rawCode) {
    String code = normalize(rawCode);
    WatchedItem item = findOwned(userId, itemId);
    CodeCheck check = check(item, code);

    PromoCode promo = codes.findByWatchedItemAndCode(item, code)
        .orElseGet(() -> new PromoCode(item, code, PromoCodeSource.MANUAL, Instant.now()));
    record(promo, check);
    promo = codes.save(promo);
    return new Change(promo, refreshBestCode(itemId));
  }

  /** Saves a code only if it discounts the item. Not owner-checked, since a store email's code goes to every watcher. */
  public boolean offer(long itemId, String rawCode, PromoCodeSource source) {
    String code = normalize(rawCode);
    WatchedItem item = find(itemId);
    if (!item.getPlatform().supportsCodes() || codes.findByWatchedItemAndCode(item, code).isPresent()) {
      return false;
    }
    CodeCheck check = check(item, code);
    if (check.status() != PromoCodeStatus.VALID) {
      return false;
    }
    PromoCode promo = new PromoCode(item, code, source, Instant.now());
    record(promo, check);
    codes.save(promo);
    refreshBestCode(itemId);
    return true;
  }

  /** Returns the item with its best code updated. */
  public WatchedItem remove(long userId, long itemId, long codeId) {
    WatchedItem item = findOwned(userId, itemId);
    PromoCode promo = codes.findByIdAndWatchedItem(codeId, item)
        .orElseThrow(() -> new ItemNotFoundException("No code " + codeId + " on item " + itemId));
    codes.delete(promo);
    return refreshBestCode(itemId);
  }

  /**
   * Re-checks every code that worked last time, so a code that ends stops counting. A store that
   * can't be reached leaves the code as it was. Call before reloading the item, like the price fetch.
   */
  public void recheckWorkingCodes(WatchedItem item) {
    for (PromoCode promo : codes.findByWatchedItemAndStatus(item, PromoCodeStatus.VALID)) {
      try {
        record(promo, check(item, promo.getCode()));
        codes.save(promo);
      } catch (RuntimeException e) {
        log.warn("Code check failed for {} on {}: {}", promo.getCode(), item.getName(), e.getMessage());
      }
    }
  }

  /** Sets the item's best code to its cheapest working one, or clears it. Doesn't save the item. */
  public void applyBestCode(WatchedItem item) {
    codes.findByWatchedItemAndStatus(item, PromoCodeStatus.VALID).stream()
        .min(Comparator.comparing(PromoCode::getDiscountedPrice))
        .ifPresentOrElse(
            best -> item.setBestCode(best.getCode(), best.getDiscountedPrice()),
            () -> item.setBestCode(null, null));
  }

  /** Shopify ignores case in codes, so storing them upper-case keeps one row per code. */
  private static String normalize(String rawCode) {
    return rawCode.trim().toUpperCase(Locale.ROOT);
  }

  private CodeCheck check(WatchedItem item, String code) {
    if (!item.getPlatform().supportsCodes()) {
      throw new CodesUnsupportedException();
    }
    return verifier.check(item.getStoreDomain(), item.getProductRef(), code);
  }

  private static void record(PromoCode promo, CodeCheck check) {
    promo.applyCheck(check.status(), check.discountedPrice(), Instant.now());
  }

  private WatchedItem refreshBestCode(long itemId) {
    WatchedItem item = find(itemId);
    applyBestCode(item);
    return items.save(item);
  }

  private WatchedItem find(long id) {
    return items.findById(id).orElseThrow(() -> new ItemNotFoundException(id));
  }

  private WatchedItem findOwned(long userId, long id) {
    return items.findByIdAndOwnerId(id, userId).orElseThrow(() -> new ItemNotFoundException(id));
  }
}