package io.github.hillol.pricewatch.service;

import io.github.hillol.pricewatch.model.PromoCode;
import io.github.hillol.pricewatch.model.PromoCodeStatus;
import io.github.hillol.pricewatch.model.WatchedItem;
import io.github.hillol.pricewatch.repository.PromoCodeRepository;
import io.github.hillol.pricewatch.repository.WatchedItemRepository;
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

  public List<PromoCode> list(long itemId) {
    return codes.findByWatchedItemOrderByAddedAtAsc(find(itemId));
  }

  /** Checks the code with the store right away. Adding a code that's already there checks it again. */
  public Change add(long itemId, String rawCode) {
    String code = rawCode.trim().toUpperCase(Locale.ROOT);
    WatchedItem item = find(itemId);
    CodeCheck check = verifier.check(item.getStoreDomain(), item.getVariantId(), code);

    PromoCode promo = codes.findByWatchedItemAndCode(item, code)
        .orElseGet(() -> new PromoCode(item, code, Instant.now()));
    promo.applyCheck(check.status(), check.discountedPrice(), Instant.now());
    promo = codes.save(promo);
    return new Change(promo, refreshBestCode(itemId));
  }

  /** Returns the item with its best code updated. */
  public WatchedItem remove(long itemId, long codeId) {
    WatchedItem item = find(itemId);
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
        CodeCheck check = verifier.check(item.getStoreDomain(), item.getVariantId(), promo.getCode());
        promo.applyCheck(check.status(), check.discountedPrice(), Instant.now());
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

  private WatchedItem refreshBestCode(long itemId) {
    WatchedItem item = find(itemId);
    applyBestCode(item);
    return items.save(item);
  }

  private WatchedItem find(long id) {
    return items.findById(id).orElseThrow(() -> new ItemNotFoundException(id));
  }
}